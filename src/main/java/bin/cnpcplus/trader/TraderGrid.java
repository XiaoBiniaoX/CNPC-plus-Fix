package bin.cnpcplus.trader;

import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import noppes.npcs.containers.ContainerNPCTrader;
import noppes.npcs.containers.ContainerNPCTraderSetup;
import noppes.npcs.roles.RoleTrader;

/** Fixed indices preserve all eighteen legacy offers and their two prices. */
public final class TraderGrid {
    public static final int BASE_ROWS = 6, BASE_COLUMNS = 3, MAX_ROWS = 10, MAX_COLUMNS = 5;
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
    public static RoleTrader role(Container menu) {
        if (menu instanceof ContainerNPCTraderSetup) return ((ContainerNPCTraderSetup) menu).role;
        return menu instanceof ContainerNPCTrader ? ((ContainerNPCTrader) menu).role : null;
    }
    public static boolean edgeEmpty(RoleTrader role, boolean row) {
        int rows = TraderPager.getRows(role), columns = TraderPager.getColumns(role);
        for (int i = 0; i < (row ? columns : rows); i++) {
            int trade = row ? trade(rows - 1, i) : trade(i, columns - 1);
            if (!role.inventorySold.func_70301_a(trade).isEmpty()
                    || !role.inventoryCurrency.func_70301_a(firstCurrency(trade)).isEmpty()
                    || !role.inventoryCurrency.func_70301_a(secondCurrency(trade)).isEmpty()) return false;
        }
        return true;
    }

    public static void layout(Container menu, InventoryPlayer inventory) {
        RoleTrader role = role(menu);
        boolean setup = menu instanceof ContainerNPCTraderSetup;
        int rows = TraderPager.getRows(role), columns = TraderPager.getColumns(role);
        menu.inventorySlots.clear();
        menu.inventoryItemStacks.clear();
        for (int row = 0; row < rows; row++) {
            for (int column = 0; column < columns; column++) {
                int trade = trade(row, column);
                if (setup) {
                    int x = 7 + column * 94, y = 15 + row * 22;
                    menu.inventorySlots.add(new Slot(role.inventoryCurrency, secondCurrency(trade), x, y));
                    menu.inventorySlots.add(new Slot(role.inventoryCurrency, firstCurrency(trade), x + 18, y));
                    menu.inventorySlots.add(new Slot(role.inventorySold, trade, x + 43, y));
                } else {
                    menu.inventorySlots.add(new SlotNpcTraderDisplay(role.inventorySold, trade,
                            53 + column * 72, 7 + row * 21));
                }
            }
        }
        int x = setup ? 48 : 32 + (columns - BASE_COLUMNS) * 36;
        int y = (setup ? 147 : 140) + (rows - BASE_ROWS) * (setup ? 22 : 21);
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                menu.inventorySlots.add(new Slot(inventory, column + row * 9 + 9, x + column * 18, y + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            menu.inventorySlots.add(new Slot(inventory, column, x + column * 18, y + 58));
        }
        for (int i = 0; i < menu.inventorySlots.size(); i++) {
            menu.inventorySlots.get(i).slotNumber = i;
            menu.inventoryItemStacks.add(ItemStack.EMPTY);
        }
    }
}
