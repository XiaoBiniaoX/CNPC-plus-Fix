package top.cnpcplus.clone;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;
import noppes.npcs.CustomItems;
import noppes.npcs.CustomNpcs;
import noppes.npcs.CustomNpcsPermissions;
import noppes.npcs.controllers.ServerCloneController;
import noppes.npcs.controllers.data.PlayerData;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.constants.EnumGuiType;
import noppes.npcs.packets.PacketServerBasic;
import top.cnpcplus.persist.NpcDataExternalStore;

/** A detached NPC backs the native editor. It is never spawned, ticked or found by world entity ID. */
@Mod.EventBusSubscriber(modid = "cnpcplus")
public record CloneEditorPacket(long request, boolean serverSide, boolean captured, int tab, String name, CompoundTag local) {
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation("cnpcplus", "clone_editor"), () -> "1", "1"::equals, "1"::equals);
    private static final Map<UUID, Session> SESSIONS = new HashMap<>();
    private record Session(long request, boolean serverSide, int tab, String name,
            CompoundTag saved, CompoundTag member, EntityNPCInterface npc) {}

    public static void init() {
        CHANNEL.registerMessage(0, CloneEditorPacket.class, CloneEditorPacket::encode, CloneEditorPacket::decode,
                CloneEditorPacket::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1, Reply.class, Reply::encode, Reply::decode, Reply::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(2, Close.class, Close::encode, Close::decode, Close::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(3, Page.class, Page::encode, Page::decode, Page::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    public static void send(long request, boolean serverSide, boolean captured, int tab, String name, CompoundTag local) {
        CHANNEL.sendToServer(new CloneEditorPacket(request, serverSide, captured, tab, name, local));
    }
    public static void close(long request) { CHANNEL.sendToServer(new Close(request)); }
    private void encode(FriendlyByteBuf buf) {
        buf.writeLong(request); buf.writeBoolean(serverSide); buf.writeBoolean(captured);
        buf.writeInt(tab); buf.writeUtf(name, 256); buf.writeNbt(local);
    }
    private static CloneEditorPacket decode(FriendlyByteBuf buf) {
        return new CloneEditorPacket(buf.readLong(), buf.readBoolean(), buf.readBoolean(), buf.readInt(), buf.readUtf(256), buf.readNbt());
    }
    private static boolean allowed(ServerPlayer player) {
        return player.getMainHandItem().getItem() == CustomItems.cloner
                && CustomNpcsPermissions.hasPermission(player, CustomNpcsPermissions.NPC_GUI)
                && CustomNpcsPermissions.hasPermission(player, CustomNpcsPermissions.NPC_CLONE)
                && (!CustomNpcs.OpsOnly || player.server.getPlayerList().isOp(player.getGameProfile()));
    }
    /** Keep every native packet's own permission check; substitute the tool only for this detached NPC. */
    public static boolean toolAllowed(PacketServerBasic packet, ItemStack tool) {
        Session session = packet.player == null ? null : SESSIONS.get(packet.player.getUUID());
        return session != null && packet.npc == session.npc ? allowed(packet.player) : packet.toolAllowed(tool);
    }
    public static boolean openPage(Player player, EntityNPCInterface npc, EnumGuiType type, BlockPos pos) {
        Session session = SESSIONS.get(player.getUUID());
        if (session == null || session.npc != npc) return false;
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> (ServerPlayer)player), new Page(session.request, type, pos));
        return true;
    }
    public static boolean retainEditing(Player player, EntityNPCInterface npc) {
        Session session = SESSIONS.get(player.getUUID());
        if (session == null) return false;
        if (npc != session.npc) { finish((ServerPlayer)player); return false; }
        PlayerData.get(player).editingNpc = npc;
        return true; // Native page changes must not send an entity-ID lookup for an unspawned NPC.
    }
    public static String uniqueName(ServerCloneController controller, int tab, String original) throws IOException {
        String candidate = original + "+";
        while (ClonePreviewData.validSelection(tab, candidate)) {
            if (!new File(new File(controller.getDir(), Integer.toString(tab)), candidate + ".json").exists()) return candidate;
            candidate += "+";
        }
        throw new IOException("invalid or exhausted clone backup name");
    }
    private void handle(Supplier<NetworkEvent.Context> supplier) {
        var context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null) return;
            try {
                if (!allowed(player) || !ClonePreviewData.validSelection(tab, name)) throw new IOException("clone editor denied");
                finish(player);
                var controller = ServerCloneController.Instance;
                CompoundTag source = serverSide ? captured ? PlayerData.get(player).cloned
                        : controller.getCloneData(player.createCommandSourceStack(), name, tab) : local;
                if (source == null) throw new IOException("missing clone");
                CompoundTag saved = source.copy();
                var members = CloneMounts.members(saved);
                if (!NpcDataExternalStore.makeAllPortable(saved)) throw new IOException("unavailable clone data");
                controller.cleanTags(saved);
                saved.remove(CloneMounts.SOURCE);
                CompoundTag member = null;
                for (CompoundTag tag : members) {
                    if (tag.getString("id").startsWith("customnpcs:")) { member = tag; break; }
                }
                if (member == null) throw new IOException("clone has no editable NPC");
                CompoundTag npcData = member.copy(); npcData.remove("Passengers");
                var entity = EntityType.create(npcData, player.serverLevel()).orElse(null);
                if (!(entity instanceof EntityNPCInterface npc)) throw new IOException("missing NPC type");
                String backup = serverSide ? uniqueName(controller, tab, name) : name;
                if (serverSide) {
                    long before = controller.lastLoaded;
                    controller.addClone(saved.copy(), backup, tab);
                    if (controller.lastLoaded == before) throw new IOException("clone backup save failed");
                }
                CompoundTag spawn = npc.writeSpawnData();
                spawn.putString("CNPCPlusPreviewType", BuiltInRegistries.ENTITY_TYPE.getKey(npc.getType()).toString());
                SESSIONS.put(player.getUUID(), new Session(request, serverSide, tab, backup, saved, member, npc));
                PlayerData.get(player).editingNpc = npc;
                reply(player, new Reply(request, true, serverSide, tab, backup, spawn));
            } catch (IOException | RuntimeException error) {
                org.slf4j.LoggerFactory.getLogger("cnpcplus").warn("[clone] Cannot open backup editor: {}", error.toString());
                reply(player, new Reply(request, true, serverSide, tab, name, null));
            }
        });
        context.setPacketHandled(true);
    }
    /** Cleanup is independent of tool, permissions and world lookup, and never reopens a client screen. */
    public static boolean finish(ServerPlayer player) {
        Session session = SESSIONS.remove(player.getUUID());
        if (session == null) return false;
        if (PlayerData.get(player).editingNpc == session.npc) PlayerData.get(player).editingNpc = null;
        CompoundTag saved = null;
        try {
            CompoundTag updated = session.npc.saveWithoutId(new CompoundTag());
            updated.putString("id", BuiltInRegistries.ENTITY_TYPE.getKey(session.npc.getType()).toString());
            if (!NpcDataExternalStore.makeAllPortable(updated)) throw new IOException("unavailable edited clone data");
            var passengers = session.member.get("Passengers");
            for (String key : new ArrayList<>(session.member.getAllKeys())) session.member.remove(key);
            session.member.merge(updated);
            if (passengers != null) session.member.put("Passengers", passengers);
            ServerCloneController.Instance.cleanTags(session.saved);
            CloneMounts.members(session.saved);
            if (session.serverSide) {
                var controller = ServerCloneController.Instance;
                long before = controller.lastLoaded;
                controller.addClone(session.saved.copy(), session.name, session.tab);
                if (before == controller.lastLoaded) throw new IOException("edited clone save failed");
            }
            saved = session.saved;
        } catch (IOException | RuntimeException error) {
            org.slf4j.LoggerFactory.getLogger("cnpcplus").error("[clone] Backup editor save failed; initial backup retained", error);
        }
        reply(player, new Reply(session.request, false, session.serverSide, session.tab, session.name, saved));
        return true;
    }
    private static void reply(ServerPlayer player, Reply reply) { CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), reply); }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) finish(player);
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { SESSIONS.clear(); }

    private record Close(long request) {
        private void encode(FriendlyByteBuf buf) { buf.writeLong(request); }
        private static Close decode(FriendlyByteBuf buf) { return new Close(buf.readLong()); }
        private void handle(Supplier<NetworkEvent.Context> supplier) {
            var context = supplier.get();
            context.enqueueWork(() -> {
                var player = context.getSender();
                Session session = player == null ? null : SESSIONS.get(player.getUUID());
                if (session != null && session.request == request) finish(player);
            });
            context.setPacketHandled(true);
        }
    }
    public record Page(long request, EnumGuiType type, BlockPos pos) {
        private void encode(FriendlyByteBuf buf) { buf.writeLong(request); buf.writeEnum(type); buf.writeBlockPos(pos); }
        private static Page decode(FriendlyByteBuf buf) { return new Page(buf.readLong(), buf.readEnum(EnumGuiType.class), buf.readBlockPos()); }
        private void handle(Supplier<NetworkEvent.Context> supplier) {
            var context = supplier.get();
            context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> top.cnpcplus.clone.client.CloneEditorClient.page(this)));
            context.setPacketHandled(true);
        }
    }
    public record Reply(long request, boolean opening, boolean serverSide, int tab, String name, CompoundTag data) {
        private void encode(FriendlyByteBuf buf) {
            buf.writeLong(request); buf.writeBoolean(opening); buf.writeBoolean(serverSide);
            buf.writeInt(tab); buf.writeUtf(name, 256); buf.writeNbt(data);
        }
        private static Reply decode(FriendlyByteBuf buf) {
            return new Reply(buf.readLong(), buf.readBoolean(), buf.readBoolean(), buf.readInt(), buf.readUtf(256), buf.readNbt());
        }
        private void handle(Supplier<NetworkEvent.Context> supplier) {
            var context = supplier.get();
            context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> top.cnpcplus.clone.client.CloneEditorClient.accept(this)));
            context.setPacketHandled(true);
        }
    }
}
