package bin.cnpcplus.trader.network;

import bin.cnpcplus.trader.TraderPager;
import bin.cnpcplus.trader.TraderGrid;
import bin.cnpcplus.trader.client.TraderGridClient;
import io.netty.buffer.ByteBuf;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.inventory.Container;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import noppes.npcs.client.gui.util.GuiContainerNPCInterface;
import noppes.npcs.roles.RoleTrader;

/** Send page contents and layout before vanilla container slot synchronization. */
public class PacketTraderPageSync implements IMessage {
    private int window;
    private NBTTagCompound data;

    public PacketTraderPageSync() {}

    public PacketTraderPageSync(Container menu) {
        window = menu.windowId;
        data = TraderGrid.role(menu).writeNBT(new NBTTagCompound());
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        window = buf.readInt();
        data = ByteBufUtils.readTag(buf);
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(window);
        ByteBufUtils.writeTag(buf, data);
    }

    public static class Handler implements IMessageHandler<PacketTraderPageSync, IMessage> {
        @Override
        @SideOnly(Side.CLIENT)
        public IMessage onMessage(final PacketTraderPageSync msg, final MessageContext ctx) {
            Minecraft.getMinecraft().addScheduledTask(new Runnable() {
                @Override
                public void run() {
                    TraderGridClient.receive(msg.window, msg.data);
                }
            });
            return null;
        }
    }
}
