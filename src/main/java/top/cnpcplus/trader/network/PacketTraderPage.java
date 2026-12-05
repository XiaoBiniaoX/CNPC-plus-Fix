package top.cnpcplus.trader.network;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import noppes.npcs.CustomNpcsPermissions;
import noppes.npcs.containers.ContainerNPCTraderSetup;
import noppes.npcs.roles.RoleTrader;
import top.cnpcplus.trader.TraderGrid;
import top.cnpcplus.trader.TraderPager;

public record PacketTraderPage(int containerId, int sourcePage, int action, int page, String title, int flags) {
    public static final int SWITCH = 0, ADD = 1, DELETE = 2, ROW_ADD = 3, ROW_REMOVE = 4,
            COLUMN_ADD = 5, COLUMN_REMOVE = 6, SAVE = 7;

    public void encode(FriendlyByteBuf buf) {
        buf.writeInt(containerId);
        buf.writeInt(sourcePage);
        buf.writeByte(action);
        buf.writeInt(page);
        buf.writeUtf(title, 256);
        buf.writeByte(flags);
    }

    public static PacketTraderPage decode(FriendlyByteBuf buf) {
        return new PacketTraderPage(buf.readInt(), buf.readInt(), buf.readUnsignedByte(), buf.readInt(), buf.readUtf(256), buf.readUnsignedByte());
    }

    public static void handle(PacketTraderPage msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null || player.containerMenu.containerId != msg.containerId) return;
            var menu = player.containerMenu;
            RoleTrader role = TraderGrid.role(menu);
            if (role == null || msg.sourcePage != TraderPager.getPage(role)) return;
            boolean setup = menu instanceof ContainerNPCTraderSetup;
            if (setup) {
                if (!CustomNpcsPermissions.hasPermission(player, CustomNpcsPermissions.NPC_ADVANCED)) return;
                TraderPager.setPageTitle(role, msg.sourcePage, msg.title);
                role.ignoreDamage = (msg.flags & 1) != 0;
                role.ignoreNBT = (msg.flags & 2) != 0;
                role.fuzzyMatch = (msg.flags & 4) != 0;
                role.nameCheck = (msg.flags & 8) != 0;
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
            }
            if (msg.action == SWITCH && msg.page >= 0 && msg.page < TraderPager.getPageCount(role)) {
                TraderPager.switchPage(role, msg.page);
            }
            if (msg.action == SAVE) {
                if (setup) role.save(new net.minecraft.nbt.CompoundTag());
                return;
            }
            TraderGrid.layout(menu, player.getInventory());
            PacketTraderState.send(player, menu);
            menu.broadcastFullState();
        });
        ctx.get().setPacketHandled(true);
    }
}
