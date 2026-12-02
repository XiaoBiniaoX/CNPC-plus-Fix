package top.cnpcplus.wand.network;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import noppes.npcs.CustomItems;
import noppes.npcs.CustomNpcs;
import noppes.npcs.CustomNpcsPermissions;
import noppes.npcs.controllers.ServerCloneController;
import noppes.npcs.controllers.data.PlayerData;
import noppes.npcs.entity.EntityNPCInterface;
import top.cnpcplus.clone.CloneMounts;

/** Server captures an authorized, loaded NPC. No client NBT, entity creation or file path accepted. */
public record WandNpcPacket(int entityId, long request, boolean copying, boolean toggleFreeze) implements CustomPacketPayload {
    public static final Type<WandNpcPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("cnpcplus", "wand"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WandNpcPacket> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> { buf.writeInt(p.entityId); buf.writeLong(p.request); buf.writeBoolean(p.copying); buf.writeBoolean(p.toggleFreeze); },
            buf -> new WandNpcPacket(buf.readInt(), buf.readLong(), buf.readBoolean(), buf.readBoolean()));
    @Override public Type<WandNpcPacket> type() { return TYPE; }
    public static void send(int id, long nonce, boolean copying) { PacketDistributor.sendToServer(new WandNpcPacket(id, nonce, copying, false)); }
    public static void toggleFreeze(int id, long nonce) { PacketDistributor.sendToServer(new WandNpcPacket(id, nonce, false, true)); }
    public static void handle(WandNpcPacket p, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            CompoundTag snapshot = null;
            try {
                if (!CustomNpcsPermissions.hasPermission(player, CustomNpcsPermissions.NPC_GUI)
                        || CustomNpcs.OpsOnly && !player.server.getPlayerList().isOp(player.getGameProfile())) return;
                var tool = player.getMainHandItem().getItem();
                if (tool != CustomItems.wand && tool != CustomItems.cloner) return;
                if (!(player.level().getEntity(p.entityId) instanceof EntityNPCInterface npc) || npc.isRemoved()) return;
                if (p.copying) {
                    if (tool != CustomItems.cloner || !CustomNpcsPermissions.hasPermission(player, CustomNpcsPermissions.NPC_CLONE)) return;
                    CompoundTag captured = CloneMounts.captureForEditor(npc, CloneMounts.copyRiders(player.getMainHandItem()));
                    ServerCloneController.Instance.cleanTags(captured);
                    PlayerData.get(player).cloned = captured.copy(); snapshot = captured;
                } else {
                    if (p.toggleFreeze) {
                        if (CustomNpcs.FreezeNPCs || tool != CustomItems.wand
                                || !CustomNpcsPermissions.hasPermission(player, CustomNpcsPermissions.NPC_FREEZE)) return;
                        var control = (top.cnpcplus.ai.NpcControlAccess)npc;
                        control.cnpcplus$setFrozen(!control.cnpcplus$isFrozen());
                        player.serverLevel().players().forEach(WandNpcPacket::sendFreezeState);
                    }
                    snapshot = npc.writeSpawnData().copy();
                    snapshot.putBoolean("CNPCPlusHasRiders", !npc.getPassengers().isEmpty() || npc.getVehicle() != null);
                    snapshot.putString("CNPCPlusPreviewType", net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(npc.getType()).toString());
                    if (top.cnpcplus.api.preview.ClonePreviewApi.hasProviders()) {
                        CompoundTag saved = npc.saveWithoutId(new CompoundTag());
                        saved.remove("Passengers");
                        saved.putString("id", snapshot.getString("CNPCPlusPreviewType"));
                        snapshot.put("CNPCPlusPreviewExtensions", top.cnpcplus.api.preview.ClonePreviewApi.snapshot(saved, CustomNpcs.getLevelSaveDirectory()));
                    }
                }
            } catch (Exception e) { org.slf4j.LoggerFactory.getLogger("cnpcplus").error("[wand] NPC snapshot failed", e); }
            finally {
                if (NetworkRegistry.hasChannel(player.connection, Snapshot.TYPE.id()))
                    PacketDistributor.sendToPlayer(player, new Snapshot(p.entityId, p.request, p.copying, snapshot));
            }
        });
    }
    public static void setCopyRiders(boolean enabled) { setCopyRiders(enabled, 0); }
    public static void setCopyRiders(boolean enabled, long request) {
        PacketDistributor.sendToServer(new CopyRiders(enabled, request));
    }
    public record CopyRiders(boolean enabled, long request) implements CustomPacketPayload {
        public static final Type<CopyRiders> TYPE = new Type<>(ResourceLocation.parse("cnpcplus:clone_riders"));
        public static final StreamCodec<RegistryFriendlyByteBuf, CopyRiders> STREAM_CODEC = StreamCodec.of(
                (buf, p) -> { buf.writeBoolean(p.enabled); buf.writeLong(p.request); },
                buf -> new CopyRiders(buf.readBoolean(), buf.readLong()));
        @Override public Type<CopyRiders> type() { return TYPE; }
        public static void handle(CopyRiders p, IPayloadContext context) {
            context.enqueueWork(() -> {
                if (!(context.player() instanceof ServerPlayer player)) return;
                CompoundTag captured = null;
                try {
                    if (player.getMainHandItem().getItem() != CustomItems.cloner
                            || !CustomNpcsPermissions.hasPermission(player, CustomNpcsPermissions.NPC_GUI)
                            || !CustomNpcsPermissions.hasPermission(player, CustomNpcsPermissions.NPC_CLONE)
                            || CustomNpcs.OpsOnly && !player.server.getPlayerList().isOp(player.getGameProfile())) return;
                    CloneMounts.setCopyRiders(player.getMainHandItem(), p.enabled);
                    player.inventoryMenu.broadcastChanges();
                    if (p.request == 0) return;
                    var previous = PlayerData.get(player).cloned;
                    var source = previous == null ? new CompoundTag() : previous.getCompound(CloneMounts.SOURCE);
                    var entity = player.level().getEntity(source.getInt("Id"));
                    if (entity != null && !entity.isRemoved() && source.hasUUID("UUID") && source.getUUID("UUID").equals(entity.getUUID())) {
                        captured = CloneMounts.captureForEditor(entity, p.enabled);
                        ServerCloneController.Instance.cleanTags(captured);
                        PlayerData.get(player).cloned = captured.copy();
                    }
                } catch (java.io.IOException | RuntimeException error) {
                    org.slf4j.LoggerFactory.getLogger("cnpcplus").error("[clone] recapture failed", error);
                } finally {
                    if (p.request != 0 && NetworkRegistry.hasChannel(player.connection, Snapshot.TYPE.id()))
                        PacketDistributor.sendToPlayer(player, new Snapshot(-1, p.request, true, captured));
                }
            });
        }
    }
    public static void sendFreezeState(ServerPlayer player) {
        if (player.getMainHandItem().getItem() != CustomItems.wand
                || !CustomNpcsPermissions.hasPermission(player, CustomNpcsPermissions.NPC_GUI)
                || !NetworkRegistry.hasChannel(player.connection, FreezeState.TYPE.id())) return;
        var ids = new it.unimi.dsi.fastutil.ints.IntArrayList();
        for (var entity : player.serverLevel().getAllEntities()) {
            if (entity instanceof EntityNPCInterface npc && !npc.isRemoved()
                    && ((top.cnpcplus.ai.NpcControlAccess)npc).cnpcplus$isFrozen()) ids.add(npc.getId());
        }
        PacketDistributor.sendToPlayer(player, new FreezeState(CustomNpcs.FreezeNPCs,
                CustomNpcsPermissions.hasPermission(player, CustomNpcsPermissions.NPC_FREEZE), ids.toIntArray()));
    }
    public record FreezeState(boolean global, boolean allowed, int[] ids) implements CustomPacketPayload {
        public static final Type<FreezeState> TYPE = new Type<>(ResourceLocation.parse("cnpcplus:wand_freeze"));
        public static final StreamCodec<RegistryFriendlyByteBuf, FreezeState> STREAM_CODEC = StreamCodec.of(
                (buf, p) -> { buf.writeBoolean(p.global); buf.writeBoolean(p.allowed); buf.writeVarIntArray(p.ids); },
                buf -> new FreezeState(buf.readBoolean(), buf.readBoolean(), buf.readVarIntArray()));
        @Override public Type<FreezeState> type() { return TYPE; }
        public static void handle(FreezeState p, IPayloadContext context) {
            context.enqueueWork(() -> top.cnpcplus.wand.client.WandPreviewReceiver.freezeState(p.global, p.allowed, p.ids));
        }
    }
    public record Snapshot(int entityId, long request, boolean copying, CompoundTag data) implements CustomPacketPayload {
        public static final Type<Snapshot> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("cnpcplus", "wand_snapshot"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Snapshot> STREAM_CODEC = StreamCodec.of(
                (buf, p) -> { buf.writeInt(p.entityId); buf.writeLong(p.request); buf.writeBoolean(p.copying); buf.writeNbt(p.data); },
                buf -> new Snapshot(buf.readInt(), buf.readLong(), buf.readBoolean(), buf.readNbt()));
        @Override public Type<Snapshot> type() { return TYPE; }
        public static void handle(Snapshot p, IPayloadContext context) { context.enqueueWork(() -> top.cnpcplus.wand.client.WandPreviewReceiver.accept(p)); }
    }
}
