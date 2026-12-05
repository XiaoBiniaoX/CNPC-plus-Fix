package top.cnpcplus.trader;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import noppes.npcs.containers.ContainerNPCTrader;
import noppes.npcs.containers.ContainerNPCTraderSetup;
import noppes.npcs.roles.RoleTrader;
import top.cnpcplus.mixin.AbstractContainerMenuInvoker;
import top.cnpcplus.mixin.AbstractContainerMenuSlotsAccess;

/** Fixed inventory indices keep every legacy trade in its original slot as the grid grows. */
public final class TraderGrid {
    public static final int BASE_ROWS = 6, BASE_COLUMNS = 3;
    public static final int MAX_ROWS = 10, MAX_COLUMNS = 5;
    public static final int SOLD_SIZE = 98, CURRENCY_SIZE = 196;

    private TraderGrid() {}

    public static int trade(int row, int column) {
        return row < BASE_ROWS && column < BASE_COLUMNS ? row * 3 + column : 18 + row * 8 + column;
    }

    public static int trade(RoleTrader role, int visibleSlot) {
        int columns = TraderPager.getColumns(role);
        return trade(visibleSlot / columns, visibleSlot % columns);
    }

    public static int firstCurrency(int trade) { return trade < 18 ? trade : 36 + (trade - 18) * 2; }
    public static int secondCurrency(int trade) { return trade < 18 ? trade + 18 : 37 + (trade - 18) * 2; }
    public static int count(RoleTrader role) { return TraderPager.getRows(role) * TraderPager.getColumns(role); }

    public static RoleTrader role(AbstractContainerMenu menu) {
        if (menu instanceof ContainerNPCTraderSetup setup) return setup.role;
        return menu instanceof ContainerNPCTrader trader ? trader.role : null;
    }

    public static boolean edgeEmpty(RoleTrader role, boolean row) {
        int rows = TraderPager.getRows(role), columns = TraderPager.getColumns(role);
        for (int i = 0; i < (row ? columns : rows); i++) {
            int trade = row ? trade(rows - 1, i) : trade(i, columns - 1);
            if (!role.inventorySold.getItem(trade).isEmpty()
                    || !role.inventoryCurrency.getItem(firstCurrency(trade)).isEmpty()
                    || !role.inventoryCurrency.getItem(secondCurrency(trade)).isEmpty()) return false;
        }
        return true;
    }

    public static void layout(AbstractContainerMenu menu, Inventory inventory) {
        RoleTrader role = role(menu);
        boolean setup = menu instanceof ContainerNPCTraderSetup;
        int rows = TraderPager.getRows(role), columns = TraderPager.getColumns(role);
        menu.slots.clear();
        ((AbstractContainerMenuSlotsAccess) menu).cnpcplus$getLastSlots().clear();
        ((AbstractContainerMenuSlotsAccess) menu).cnpcplus$getRemoteSlots().clear();
        AbstractContainerMenuInvoker slots = (AbstractContainerMenuInvoker) menu;
        for (int row = 0; row < rows; row++) {
            for (int column = 0; column < columns; column++) {
                int trade = trade(row, column);
                if (setup) {
                    int x = 7 + column * 94, y = 15 + row * 22;
                    slots.cnpcplus$addSlot(new Slot(role.inventoryCurrency, secondCurrency(trade), x, y));
                    slots.cnpcplus$addSlot(new Slot(role.inventoryCurrency, firstCurrency(trade), x + 18, y));
                    slots.cnpcplus$addSlot(new Slot(role.inventorySold, trade, x + 43, y));
                } else {
                    slots.cnpcplus$addSlot(new Slot(role.inventorySold, trade, 53 + column * 72, 7 + row * 21) {
                        @Override public boolean mayPlace(ItemStack stack) { return false; }
                        @Override public boolean mayPickup(Player player) { return false; }
                    });
                }
            }
        }
        int x = setup ? 48 : 32 + (columns - BASE_COLUMNS) * 36;
        int y = (setup ? 147 : 140) + (rows - BASE_ROWS) * (setup ? 22 : 21);
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                slots.cnpcplus$addSlot(new Slot(inventory, column + row * 9 + 9, x + column * 18, y + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            slots.cnpcplus$addSlot(new Slot(inventory, column, x + column * 18, y + 58));
        }
    }
}
