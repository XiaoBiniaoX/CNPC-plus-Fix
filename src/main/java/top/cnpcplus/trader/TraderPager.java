package top.cnpcplus.trader;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import noppes.npcs.NpcMiscInventory;
import noppes.npcs.roles.RoleTrader;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

public class TraderPager {
    private static final Map<RoleTrader, List<NpcMiscInventory>> CURRENCY = new WeakHashMap<>();
    private static final Map<RoleTrader, List<NpcMiscInventory>> SOLD = new WeakHashMap<>();
    private static final Map<RoleTrader, Integer> PAGE = new WeakHashMap<>();
    private static final Map<RoleTrader, List<String>> TITLES = new WeakHashMap<>();
    private static final Map<RoleTrader, List<int[]>> GRIDS = new WeakHashMap<>();
    private static final Object LOCK = new Object();

    private static void ensure(RoleTrader role) {
        synchronized (LOCK) {
            if (CURRENCY.get(role) != null) return;
            List<NpcMiscInventory> c = new ArrayList<>();
            List<NpcMiscInventory> s = new ArrayList<>();
            NpcMiscInventory c0 = new NpcMiscInventory(TraderGrid.CURRENCY_SIZE);
            NpcMiscInventory s0 = new NpcMiscInventory(TraderGrid.SOLD_SIZE);
            copyTo(role.inventoryCurrency, c0);
            copyTo(role.inventorySold, s0);
            c.add(c0);
            s.add(s0);
            CURRENCY.put(role, c);
            SOLD.put(role, s);
            PAGE.put(role, 0);
            List<String> titles = new ArrayList<>();
            titles.add("");
            TITLES.put(role, titles);
            List<int[]> grids = new ArrayList<>();
            grids.add(new int[]{TraderGrid.BASE_ROWS, TraderGrid.BASE_COLUMNS});
            GRIDS.put(role, grids);
        }
    }

    public static String getPageTitle(RoleTrader role) {
        List<String> titles = TITLES.get(role);
        if (titles == null) return "";
        int p = Math.min(getPage(role), titles.size() - 1);
        if (p < 0) return "";
        return titles.get(p);
    }

    public static void setPageTitle(RoleTrader role, int page, String title) {
        ensure(role);
        synchronized (LOCK) {
            List<String> titles = TITLES.get(role);
            if (page < 0 || page >= titles.size()) return;
            titles.set(page, title == null ? "" : title);
        }
    }

    private static void copyTo(NpcMiscInventory from, NpcMiscInventory to) {
        for (int i = 0; i < to.getContainerSize(); i++) {
            to.setItem(i, i < from.getContainerSize() ? from.getItem(i) : ItemStack.EMPTY);
        }
    }

    public static int getRows(RoleTrader role) {
        List<int[]> grids = GRIDS.get(role);
        return grids == null ? TraderGrid.BASE_ROWS : grids.get(getPage(role))[0];
    }

    public static int getColumns(RoleTrader role) {
        List<int[]> grids = GRIDS.get(role);
        return grids == null ? TraderGrid.BASE_COLUMNS : grids.get(getPage(role))[1];
    }

    public static boolean resize(RoleTrader role, boolean row, int delta) {
        ensure(role);
        int[] grid = GRIDS.get(role).get(getPage(role));
        int axis = row ? 0 : 1, value = grid[axis] + delta;
        int min = row ? TraderGrid.BASE_ROWS : TraderGrid.BASE_COLUMNS;
        int max = row ? TraderGrid.MAX_ROWS : TraderGrid.MAX_COLUMNS;
        if ((delta != -1 && delta != 1) || value < min || value > max) return false;
        if (delta < 0 && !TraderGrid.edgeEmpty(role, row)) return false;
        grid[axis] = value;
        return true;
    }

    private static int[] readGrid(CompoundTag page) {
        return new int[]{Math.max(TraderGrid.BASE_ROWS, Math.min(TraderGrid.MAX_ROWS, page.getInt("Rows"))),
                Math.max(TraderGrid.BASE_COLUMNS, Math.min(TraderGrid.MAX_COLUMNS, page.getInt("Columns")))};
    }

    public static int getPageCount(RoleTrader role) {
        List<NpcMiscInventory> list = CURRENCY.get(role);
        return list == null ? 1 : list.size();
    }

    public static int getPage(RoleTrader role) {
        Integer p = PAGE.get(role);
        return p == null ? 0 : p;
    }

    public static void switchPage(RoleTrader role, int page) {
        ensure(role);
        synchronized (LOCK) {
            int max = getPageCount(role) - 1;
            if (page < 0) page = 0;
            if (page > max) page = max;
            int cur = getPage(role);
            if (cur == page) return;
            List<NpcMiscInventory> c = CURRENCY.get(role);
            List<NpcMiscInventory> s = SOLD.get(role);
            copyTo(role.inventoryCurrency, c.get(cur));
            copyTo(role.inventorySold, s.get(cur));
            copyTo(c.get(page), role.inventoryCurrency);
            copyTo(s.get(page), role.inventorySold);
            PAGE.put(role, page);
        }
    }

    public static void flushCurrent(RoleTrader role) {
        List<NpcMiscInventory> c = CURRENCY.get(role);
        if (c == null) return;
        int page = getPage(role);
        if (page < 0 || page >= c.size()) return;
        copyTo(role.inventoryCurrency, c.get(page));
        copyTo(role.inventorySold, SOLD.get(role).get(page));
    }

    public static void addPage(RoleTrader role) {
        ensure(role);
        synchronized (LOCK) {
            CURRENCY.get(role).add(new NpcMiscInventory(TraderGrid.CURRENCY_SIZE));
            SOLD.get(role).add(new NpcMiscInventory(TraderGrid.SOLD_SIZE));
            TITLES.get(role).add("");
            GRIDS.get(role).add(new int[]{TraderGrid.BASE_ROWS, TraderGrid.BASE_COLUMNS});
        }
    }

    public static boolean removePage(RoleTrader role, int page) {
        ensure(role);
        synchronized (LOCK) {
            if (page <= 0) return false;
            List<NpcMiscInventory> c = CURRENCY.get(role);
            if (page >= c.size()) return false;
            if (getPage(role) == page) {
                switchPage(role, page - 1);
            }
            c.remove(page);
            SOLD.get(role).remove(page);
            TITLES.get(role).remove(page);
            GRIDS.get(role).remove(page);
            if (getPage(role) > page) {
                PAGE.put(role, getPage(role) - 1);
            }
            return true;
        }
    }

    public static CompoundTag toNBT(RoleTrader role) {
        List<NpcMiscInventory> c = CURRENCY.get(role);
        if (c == null) return null;
        List<String> titles = TITLES.get(role);
        boolean anyTitle = false;
        if (titles != null) {
            for (String t : titles) {
                if (!t.isEmpty()) {
                    anyTitle = true;
                    break;
                }
            }
        }
        if (c.size() <= 1 && !anyTitle && getRows(role) == TraderGrid.BASE_ROWS
                && getColumns(role) == TraderGrid.BASE_COLUMNS) return null;
        ListTag pages = new ListTag();
        for (int i = 0; i < c.size(); i++) {
            CompoundTag p = new CompoundTag();
            p.put("Tc", c.get(i).getToNBT());
            p.put("Ts", SOLD.get(role).get(i).getToNBT());
            p.putInt("Rows", GRIDS.get(role).get(i)[0]);
            p.putInt("Columns", GRIDS.get(role).get(i)[1]);
            pages.add(p);
        }
        CompoundTag tag = new CompoundTag();
        tag.put("TraderPages", pages);
        tag.putBoolean("FullPages", true);
        if (titles != null) {
            ListTag titleList = new ListTag();
            for (String t : titles) {
                titleList.add(StringTag.valueOf(t));
            }
            tag.put("PageTitles", titleList);
        }
        return tag;
    }

    public static void fromNBT(RoleTrader role, CompoundTag compound) {
        List<int[]> localGrids = MerchantExternalStore.isMarketIO() ? GRIDS.get(role) : null;
        synchronized (LOCK) {
            CURRENCY.remove(role);
            SOLD.remove(role);
            PAGE.remove(role);
            TITLES.remove(role);
            GRIDS.remove(role);
        }
        ListTag pages = compound.getList("TraderPages", 10);
        boolean full = compound.getBoolean("FullPages");
        List<NpcMiscInventory> c = new ArrayList<>();
        List<NpcMiscInventory> s = new ArrayList<>();
        List<int[]> grids = new ArrayList<>();
        if (full && !pages.isEmpty()) {
            for (Tag tag : pages) {
                CompoundTag p = (CompoundTag) tag;
                NpcMiscInventory ci = new NpcMiscInventory(TraderGrid.CURRENCY_SIZE);
                NpcMiscInventory si = new NpcMiscInventory(TraderGrid.SOLD_SIZE);
                ci.setFromNBT(p.getCompound("Tc"));
                si.setFromNBT(p.getCompound("Ts"));
                c.add(ci);
                s.add(si);
                grids.add(readGrid(p));
            }
            copyTo(c.get(0), role.inventoryCurrency);
            copyTo(s.get(0), role.inventorySold);
        } else {
            NpcMiscInventory c0 = new NpcMiscInventory(TraderGrid.CURRENCY_SIZE);
            NpcMiscInventory s0 = new NpcMiscInventory(TraderGrid.SOLD_SIZE);
            copyTo(role.inventoryCurrency, c0);
            copyTo(role.inventorySold, s0);
            c.add(c0);
            s.add(s0);
            grids.add(readGrid(compound));
            for (Tag tag : pages) {
                CompoundTag p = (CompoundTag) tag;
                NpcMiscInventory ci = new NpcMiscInventory(TraderGrid.CURRENCY_SIZE);
                NpcMiscInventory si = new NpcMiscInventory(TraderGrid.SOLD_SIZE);
                ci.setFromNBT(p.getCompound("Tc"));
                si.setFromNBT(p.getCompound("Ts"));
                c.add(ci);
                s.add(si);
                grids.add(readGrid(p));
            }
        }

        List<String> titles = new ArrayList<>();
        synchronized (LOCK) {
            CURRENCY.put(role, c);
            SOLD.put(role, s);
            PAGE.put(role, 0);
            ListTag titleList = compound.getList("PageTitles", 8);
            for (Tag tag : titleList) {
                titles.add(tag.getAsString());
            }
            while (titles.size() < c.size()) {
                titles.add("");
            }
            TITLES.put(role, titles);
            if (MerchantExternalStore.isMarketIO()) {
                for (int i = 0; i < grids.size(); i++) {
                    grids.set(i, localGrids != null && i < localGrids.size() ? localGrids.get(i)
                            : new int[]{TraderGrid.BASE_ROWS, TraderGrid.BASE_COLUMNS});
                }
            }
            GRIDS.put(role, grids);
        }
    }

    /** Restore page navigation metadata after its inventories have been moved to external storage. */
    public static void initializeExternal(RoleTrader role, int pages, List<String> titles) {
        ensure(role);
        synchronized (LOCK) {
            List<NpcMiscInventory> currency = CURRENCY.get(role);
            List<NpcMiscInventory> sold = SOLD.get(role);
            while (currency.size() < Math.max(1, pages)) {
                currency.add(new NpcMiscInventory(TraderGrid.CURRENCY_SIZE));
                sold.add(new NpcMiscInventory(TraderGrid.SOLD_SIZE));
                GRIDS.get(role).add(new int[]{TraderGrid.BASE_ROWS, TraderGrid.BASE_COLUMNS});
            }
            while (currency.size() > Math.max(1, pages)) {
                currency.remove(currency.size() - 1);
                sold.remove(sold.size() - 1);
                GRIDS.get(role).remove(GRIDS.get(role).size() - 1);
            }
            PAGE.put(role, 0);
            List<String> restoredTitles = new ArrayList<>(titles);
            while (restoredTitles.size() < currency.size()) restoredTitles.add("");
            TITLES.put(role, restoredTitles);
        }
    }

    public static void initializeExternal(RoleTrader role, List<CompoundTag> pages, List<String> titles) {
        synchronized (LOCK) {
            CURRENCY.remove(role);
            SOLD.remove(role);
            PAGE.remove(role);
            TITLES.remove(role);
            GRIDS.remove(role);
            List<NpcMiscInventory> currency = new ArrayList<>();
            List<NpcMiscInventory> sold = new ArrayList<>();
            List<int[]> grids = new ArrayList<>();
            for (CompoundTag page : pages) {
                NpcMiscInventory c = new NpcMiscInventory(TraderGrid.CURRENCY_SIZE);
                NpcMiscInventory s = new NpcMiscInventory(TraderGrid.SOLD_SIZE);
                c.setFromNBT(page.getCompound("Currency"));
                s.setFromNBT(page.getCompound("Sold"));
                currency.add(c);
                sold.add(s);
                grids.add(readGrid(page));
            }
            if (currency.isEmpty()) {
                currency.add(new NpcMiscInventory(TraderGrid.CURRENCY_SIZE));
                sold.add(new NpcMiscInventory(TraderGrid.SOLD_SIZE));
                grids.add(new int[]{TraderGrid.BASE_ROWS, TraderGrid.BASE_COLUMNS});
            }
            CURRENCY.put(role, currency);
            SOLD.put(role, sold);
            PAGE.put(role, 0);
            List<String> restored = new ArrayList<>(titles);
            while (restored.size() < currency.size()) restored.add("");
            TITLES.put(role, restored);
            GRIDS.put(role, grids);
            copyTo(currency.get(0), role.inventoryCurrency);
            copyTo(sold.get(0), role.inventorySold);
        }
    }
}
