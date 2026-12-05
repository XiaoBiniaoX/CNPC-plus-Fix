package top.cnpcplus.trader.client;

import net.minecraft.client.Minecraft;
import noppes.npcs.client.gui.roles.GuiNpcTraderSetup;
import noppes.npcs.shared.client.gui.components.GuiBasicContainer;
import top.cnpcplus.trader.TraderGrid;
import top.cnpcplus.trader.TraderPager;
import top.cnpcplus.trader.network.PacketTraderPage;
import top.cnpcplus.trader.network.PacketTraderState;
import top.cnpcplus.trader.network.TraderPagePacketHandler;

public final class TraderGridClient {
    private static Object waitingScreen;
    private TraderGridClient() {}

    public static boolean waiting(Object screen) { return waitingScreen == screen; }

    public static void send(GuiBasicContainer<?> screen, int action, int target) {
        var menu = screen.getMenu();
        var role = TraderGrid.role(menu);
        String title = "";
        if (screen instanceof GuiNpcTraderSetup && screen.getTextField(11) != null) title = screen.getTextField(11).getValue();
        int flags = (role.ignoreDamage ? 1 : 0) | (role.ignoreNBT ? 2 : 0) | (role.fuzzyMatch ? 4 : 0) | (role.nameCheck ? 8 : 0);
        if (action != PacketTraderPage.SAVE) waitingScreen = screen;
        TraderPagePacketHandler.CHANNEL.sendToServer(new PacketTraderPage(menu.containerId,
                TraderPager.getPage(role), action, target, title, flags));
    }

    public static void receive(PacketTraderState msg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.containerMenu.containerId != msg.containerId() || msg.data() == null) return;
        var menu = mc.player.containerMenu;
        var role = TraderGrid.role(menu);
        if (role == null) return;
        role.readNBT(msg.data());
        TraderGrid.layout(menu, mc.player.getInventory());
        waitingScreen = null;
        if (mc.screen instanceof GuiBasicContainer<?> screen && screen.getMenu() == menu) screen.initGui();
    }
}
