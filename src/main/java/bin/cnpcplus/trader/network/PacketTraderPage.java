package bin.cnpcplus.trader.network;

import bin.cnpcplus.CnpcPlus;
import bin.cnpcplus.trader.TraderPager;
import bin.cnpcplus.trader.TraderGrid;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import noppes.npcs.containers.ContainerNPCTrader;
import noppes.npcs.containers.ContainerNPCTraderSetup;
import noppes.npcs.CustomNpcsPermissions;

public record PacketTraderPage(int containerId, int sourcePage, int action, int page, String title, int flags) implements CustomPacketPayload {
    public static final int SWITCH = 0, ADD = 1, DELETE = 2, ROW_ADD = 3, ROW_REMOVE = 4,
            COLUMN_ADD = 5, COLUMN_REMOVE = 6, SAVE = 7;
    public static final Type<PacketTraderPage> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(CnpcPlus.MODID, "trader_page_v2"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PacketTraderPage> STREAM_CODEC =
            StreamCodec.of((buf, msg) -> {
                buf.writeVarInt(msg.containerId); buf.writeVarInt(msg.sourcePage); buf.writeByte(msg.action);
                buf.writeVarInt(msg.page); buf.writeUtf(msg.title, 256); buf.writeByte(msg.flags);
            }, buf -> new PacketTraderPage(buf.readVarInt(), buf.readVarInt(), buf.readUnsignedByte(),
                    buf.readVarInt(), buf.readUtf(256), buf.readUnsignedByte()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(PacketTraderPage msg, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player) || player.containerMenu.containerId != msg.containerId
                    || msg.action < SWITCH || msg.action > SAVE) return;
            var menu = player.containerMenu;
            var role = TraderGrid.role(menu);
            if (role == null || msg.sourcePage != TraderPager.getPage(role)) return;
            boolean setup = menu instanceof ContainerNPCTraderSetup;
            if (setup) {
                if (!CustomNpcsPermissions.hasPermission(player, CustomNpcsPermissions.NPC_ADVANCED)) return;
                TraderPager.setPageTitle(role, msg.sourcePage, msg.title);
                role.ignoreDamage = (msg.flags & 1) != 0;
                role.ignoreNBT = (msg.flags & 2) != 0;
                switch (msg.action) {
                    case ADD -> { TraderPager.addPage(role); TraderPager.switchPage(role, TraderPager.getPageCount(role) - 1); }
                    case DELETE -> TraderPager.removePage(role, msg.sourcePage);
                    case ROW_ADD -> TraderPager.resize(role, true, 1);
                    case ROW_REMOVE -> TraderPager.resize(role, true, -1);
                    case COLUMN_ADD -> TraderPager.resize(role, false, 1);
                    case COLUMN_REMOVE -> TraderPager.resize(role, false, -1);
                    default -> { }
                }
                role.toSave = true;
                role.npc.updateClient = true;
            } else if (msg.action != SWITCH) return;
            if (msg.action == SWITCH && msg.page >= 0 && msg.page < TraderPager.getPageCount(role)) {
                TraderPager.switchPage(role, msg.page);
            }
            if (msg.action == SAVE) { role.save(new net.minecraft.nbt.CompoundTag()); return; }
            TraderGrid.layout(menu, player.getInventory());
            PacketTraderPageSync.send(player, menu);
            menu.broadcastFullState();
        });
    }
}
