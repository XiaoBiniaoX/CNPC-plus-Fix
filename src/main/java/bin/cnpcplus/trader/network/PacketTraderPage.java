package bin.cnpcplus.trader.network;

import bin.cnpcplus.trader.TraderPager;
import bin.cnpcplus.trader.TraderGrid;
import bin.cnpcplus.craftingview.network.CraftingViewNetwork;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.Container;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import noppes.npcs.containers.ContainerNPCTrader;
import noppes.npcs.containers.ContainerNPCTraderSetup;
import noppes.npcs.CustomNpcsPermissions;
import noppes.npcs.NoppesUtilServer;
import noppes.npcs.roles.RoleTrader;

public class PacketTraderPage implements IMessage {
    public static final int SWITCH = 0, ADD = 1, DELETE = 2, ROW_ADD = 3, ROW_REMOVE = 4,
            COLUMN_ADD = 5, COLUMN_REMOVE = 6, SAVE = 7;
    private int window, sourcePage, action, page, flags;
    private String title;

    public PacketTraderPage() {}

    public PacketTraderPage(int window, int sourcePage, int action, int page, String title, int flags) {
        this.window = window;
        this.sourcePage = sourcePage;
        this.action = action;
        this.page = page;
        this.title = title;
        this.flags = flags;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        window = buf.readInt();
        sourcePage = buf.readInt();
        action = buf.readUnsignedByte();
        page = buf.readInt();
        title = ByteBufUtils.readUTF8String(buf);
        flags = buf.readUnsignedByte();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(window);
        buf.writeInt(sourcePage);
        buf.writeByte(action);
        buf.writeInt(page);
        ByteBufUtils.writeUTF8String(buf, title);
        buf.writeByte(flags);
    }

    public static class Handler implements IMessageHandler<PacketTraderPage, IMessage> {
        @Override
        public IMessage onMessage(final PacketTraderPage msg, final MessageContext ctx) {
            final EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(new Runnable() {
                @Override
                public void run() {
                    Container menu = player.openContainer;
                    RoleTrader role = TraderGrid.role(menu);
                    if (role == null || menu.windowId != msg.window || !menu.canInteractWith(player)) return;
                    boolean setup = menu instanceof ContainerNPCTraderSetup;
                    if (msg.sourcePage != TraderPager.getPage(role) || msg.action < SWITCH || msg.action > SAVE
                            || msg.title.length() > 256 || setup && (NoppesUtilServer.getEditingNpc(player) != role.npc
                            || !CustomNpcsPermissions.hasPermission(player, CustomNpcsPermissions.NPC_ADVANCED))
                            || !setup && msg.action != SWITCH) {
                        CraftingViewNetwork.CHANNEL.sendTo(new PacketTraderPageSync(menu), player);
                        return;
                    }
                    if (setup) {
                        TraderPager.setPageTitle(role, msg.sourcePage, msg.title);
                        role.ignoreDamage = (msg.flags & 1) != 0;
                        role.ignoreNBT = (msg.flags & 2) != 0;
                        switch (msg.action) {
                            case ADD:
                                TraderPager.addPage(role);
                                TraderPager.switchPage(role, TraderPager.getPageCount(role) - 1);
                                break;
                            case DELETE: TraderPager.removePage(role, msg.sourcePage); break;
                            case ROW_ADD: TraderPager.resize(role, true, 1); break;
                            case ROW_REMOVE: TraderPager.resize(role, true, -1); break;
                            case COLUMN_ADD: TraderPager.resize(role, false, 1); break;
                            case COLUMN_REMOVE: TraderPager.resize(role, false, -1); break;
                            default: break;
                        }
                        role.toSave = true;
                        role.npc.updateClient = true;
                    }
                    if (msg.action == SWITCH && msg.page >= 0 && msg.page < TraderPager.getPageCount(role)) {
                        TraderPager.switchPage(role, msg.page);
                    }
                    if (msg.action == SAVE) {
                        role.writeToNBT(new NBTTagCompound());
                        return;
                    }
                    TraderGrid.layout(menu, player.inventory);
                    CraftingViewNetwork.CHANNEL.sendTo(new PacketTraderPageSync(menu), player);
                    player.sendContainerToPlayer(menu);
                }
            });
            return null;
        }
    }
}
