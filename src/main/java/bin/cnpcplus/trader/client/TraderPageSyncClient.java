package bin.cnpcplus.trader.client;

import bin.cnpcplus.trader.TraderPager;
import bin.cnpcplus.trader.TraderGrid;
import bin.cnpcplus.trader.network.PacketTraderPage;
import bin.cnpcplus.trader.network.PacketTraderPageSync;
import noppes.npcs.client.gui.roles.GuiNpcTraderSetup;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import noppes.npcs.containers.ContainerNPCTrader;
import noppes.npcs.containers.ContainerNPCTraderSetup;
import noppes.npcs.roles.RoleTrader;
import noppes.npcs.shared.client.gui.components.GuiBasicContainer;

/**
 * 商人分页同步包的客户端侧处理。
 *
 * <p>为什么单独一个类：`PacketTraderPageSync` 虽然是 S2C 包，但它位于公共包，
 * 服务端在 `MixinContainerNPCTraderSync` 与 `PacketTraderPage` 里会 `new` 它来下发。
 * 如果把 `Minecraft`、`GuiBasicContainer` 直接写在包类里，专用服务端加载该类时
 * 会解析到客户端专有类型并抛 NoClassDefFoundError —— 这正是约法第 7 条第②项要防的情况。
 * 所以客户端引用全部收进本类，只在客户端实际处理包时才被加载。
 */
public final class TraderPageSyncClient {
    private static Object waitingScreen;

    private TraderPageSyncClient() {
    }

    public static boolean waiting(Object screen) { return waitingScreen == screen; }

    public static void send(GuiBasicContainer<?> screen, int action, int target) {
        var menu = screen.getMenu();
        var role = TraderGrid.role(menu);
        String title = screen instanceof GuiNpcTraderSetup && screen.getTextField(11) != null
                ? screen.getTextField(11).getValue() : "";
        int flags = (role.ignoreDamage ? 1 : 0) | (role.ignoreNBT ? 2 : 0);
        if (action != PacketTraderPage.SAVE) waitingScreen = screen;
        PacketDistributor.sendToServer(new PacketTraderPage(menu.containerId, TraderPager.getPage(role), action, target, title, flags));
    }

    public static void apply(Player player, PacketTraderPageSync msg) {
        if (player == null || player.containerMenu.containerId != msg.containerId()) return;
        RoleTrader role = roleOf(player.containerMenu);
        if (role == null) return;
        role.readNBT(msg.data());
        TraderGrid.layout(player.containerMenu, player.getInventory());
        waitingScreen = null;
        if (Minecraft.getInstance().screen instanceof GuiBasicContainer gui
                && gui.getMenu() == player.containerMenu) {
            gui.init();
        }
    }

    private static RoleTrader roleOf(Object menu) {
        if (menu instanceof ContainerNPCTrader c) return c.role;
        if (menu instanceof ContainerNPCTraderSetup s) return s.role;
        return null;
    }
}
