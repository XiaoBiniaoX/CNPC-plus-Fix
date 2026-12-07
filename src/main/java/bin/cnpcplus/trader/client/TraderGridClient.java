package bin.cnpcplus.trader.client;

import bin.cnpcplus.craftingview.network.CraftingViewNetwork;
import bin.cnpcplus.trader.TraderGrid;
import bin.cnpcplus.trader.TraderPager;
import bin.cnpcplus.trader.network.PacketTraderPage;
import net.minecraft.client.Minecraft;
import net.minecraft.inventory.Container;
import net.minecraft.nbt.NBTTagCompound;
import noppes.npcs.client.gui.roles.GuiNpcTraderSetup;
import noppes.npcs.client.gui.util.GuiContainerNPCInterface;
import noppes.npcs.roles.RoleTrader;

public final class TraderGridClient {
    private static Object waitingScreen;
    private TraderGridClient() {}
    public static boolean waiting(Object screen) { return waitingScreen == screen; }

    public static void send(GuiContainerNPCInterface screen, int action, int target) {
        Container menu = screen.inventorySlots;
        RoleTrader role = TraderGrid.role(menu);
        String title = screen instanceof GuiNpcTraderSetup && screen.getTextField(11) != null
                ? screen.getTextField(11).getText() : "";
        if (action != PacketTraderPage.SAVE) waitingScreen = screen;
        CraftingViewNetwork.CHANNEL.sendToServer(new PacketTraderPage(menu.windowId, TraderPager.getPage(role),
                action, target, title, (role.ignoreDamage ? 1 : 0) | (role.ignoreNBT ? 2 : 0)));
    }

    public static void receive(int window, NBTTagCompound data) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player == null || mc.player.openContainer.windowId != window || data == null) return;
        Container menu = mc.player.openContainer;
        RoleTrader role = TraderGrid.role(menu);
        if (role == null) return;
        role.readNBT(data);
        TraderGrid.layout(menu, mc.player.inventory);
        waitingScreen = null;
        if (mc.currentScreen instanceof GuiContainerNPCInterface
                && ((GuiContainerNPCInterface) mc.currentScreen).inventorySlots == menu) mc.currentScreen.initGui();
    }
}
