package bin.cnpcplus.trader;

import net.minecraft.core.HolderLookup;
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
    /** 分页上限。防止客户端页号或存档 NBT 驱动页表无限扩张（每页 36+18 个槽位）。 */
    public static final int MAX_PAGES = 64;

    private static final Map<RoleTrader, List<NpcMiscInventory>> CURRENCY = new WeakHashMap<>();
    private static final Map<RoleTrader, List<NpcMiscInventory>> SOLD = new WeakHashMap<>();
    private static final Map<RoleTrader, Integer> PAGE = new WeakHashMap<>();
    private static final Map<RoleTrader, List<String>> TITLES = new WeakHashMap<>();
    private static final Map<RoleTrader, List<int[]>> GRIDS = new WeakHashMap<>();
    private static final Object LOCK = new Object();

    public static void ensure(RoleTrader role) {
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
        int page = getPage(role);
        return grids == null || page >= grids.size() ? TraderGrid.BASE_ROWS : grids.get(page)[0];
    }

    public static int getColumns(RoleTrader role) {
        List<int[]> grids = GRIDS.get(role);
        int page = getPage(role);
        return grids == null || page >= grids.size() ? TraderGrid.BASE_COLUMNS : grids.get(page)[1];
    }

    public static boolean resize(RoleTrader role, boolean row, int delta) {
        ensure(role);
        synchronized (LOCK) {
            int[] grid = GRIDS.get(role).get(getPage(role));
            int axis = row ? 0 : 1, value = grid[axis] + delta;
            int min = row ? TraderGrid.BASE_ROWS : TraderGrid.BASE_COLUMNS;
            int max = row ? TraderGrid.MAX_ROWS : TraderGrid.MAX_COLUMNS;
            if ((delta != -1 && delta != 1) || value < min || value > max) return false;
            if (delta < 0 && !TraderGrid.edgeEmpty(role, row)) return false;
            grid[axis] = value;
            return true;
        }
    }

    private static int[] readGrid(CompoundTag page) {
        int rows = page.contains("Rows") ? page.getInt("Rows") : TraderGrid.BASE_ROWS;
        int columns = page.contains("Columns") ? page.getInt("Columns") : TraderGrid.BASE_COLUMNS;
        return new int[]{Math.max(TraderGrid.BASE_ROWS, Math.min(TraderGrid.MAX_ROWS, rows)),
                Math.max(TraderGrid.BASE_COLUMNS, Math.min(TraderGrid.MAX_COLUMNS, columns))};
    }

    public static int getPageCount(RoleTrader role) {
        List<NpcMiscInventory> list = CURRENCY.get(role);
        return list == null ? 1 : list.size();
    }

    public static int getPage(RoleTrader role) {
        Integer p = PAGE.get(role);
        return p == null ? 0 : p;
    }

    public static void setPageOnly(RoleTrader role, int page) {
        synchronized (LOCK) {
            List<NpcMiscInventory> c = CURRENCY.get(role);
            if (c == null) return;
            if (page < 0) page = 0;
            if (page > c.size() - 1) page = c.size() - 1;
            PAGE.put(role, page);
        }
    }

    public static void setGridOnly(RoleTrader role, int rows, int columns) {
        ensure(role);
        synchronized (LOCK) {
            int[] grid = GRIDS.get(role).get(getPage(role));
            grid[0] = Math.max(TraderGrid.BASE_ROWS, Math.min(TraderGrid.MAX_ROWS, rows));
            grid[1] = Math.max(TraderGrid.BASE_COLUMNS, Math.min(TraderGrid.MAX_COLUMNS, columns));
        }
    }

    /** 返回编辑界面前固定恢复第一页，避免原版保存链把当前交易页写成第一页。 */
    public static void resetToFirstPage(RoleTrader role) {
        ensure(role);
        synchronized (LOCK) {
            flushCurrent(role);
            copyTo(CURRENCY.get(role).get(0), role.inventoryCurrency);
            copyTo(SOLD.get(role).get(0), role.inventorySold);
            PAGE.put(role, 0);
        }
    }

    public static void switchPage(RoleTrader role, int page) {
        ensure(role);
        synchronized (LOCK) {
            int max = getPageCount(role) - 1;
            if (page < 0) page = 0;
            if (page > max) page = max;
            int cur = getPage(role);
            if (cur == page) {
                return;
            }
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
            if (CURRENCY.get(role).size() >= MAX_PAGES) return;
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

    public static CompoundTag toNBT(RoleTrader role, HolderLookup.Provider lookupProvider) {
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
        boolean anyGrid = false;
        for (int[] grid : GRIDS.get(role)) {
            if (grid[0] != TraderGrid.BASE_ROWS || grid[1] != TraderGrid.BASE_COLUMNS) { anyGrid = true; break; }
        }
        if (c.size() <= 1 && !anyTitle && !anyGrid) return null;
        ListTag pages = new ListTag();
        for (int i = 0; i < c.size(); i++) {
            CompoundTag p = new CompoundTag();
            p.put("Tc", c.get(i).getToNBT(lookupProvider));
            p.put("Ts", SOLD.get(role).get(i).getToNBT(lookupProvider));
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

    /** Market inventory is shared, but each NPC keeps its own page dimensions. */
    public static void loadMarket(RoleTrader role, CompoundTag data) {
        List<int[]> localGrids = GRIDS.get(role);
        role.readNBT(data);
        List<int[]> grids = GRIDS.get(role);
        for (int i = 0; i < grids.size(); i++) {
            grids.set(i, localGrids != null && i < localGrids.size() ? localGrids.get(i)
                    : new int[]{TraderGrid.BASE_ROWS, TraderGrid.BASE_COLUMNS});
        }
    }

    public static void fromNBT(RoleTrader role, CompoundTag compound, HolderLookup.Provider lookupProvider) {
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
            // 存档页数同样受 MAX_PAGES 约束，避免损坏或被构造的 NBT 造成内存放大。
            for (int i = 0; i < pages.size() && c.size() < MAX_PAGES; i++) {
                CompoundTag p = pages.getCompound(i);
                NpcMiscInventory ci = new NpcMiscInventory(TraderGrid.CURRENCY_SIZE);
                NpcMiscInventory si = new NpcMiscInventory(TraderGrid.SOLD_SIZE);
                ci.setFromNBT(lookupProvider, p.getCompound("Tc"));
                si.setFromNBT(lookupProvider, p.getCompound("Ts"));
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
            for (int i = 0; i < pages.size() && c.size() < MAX_PAGES; i++) {
                CompoundTag p = pages.getCompound(i);
                NpcMiscInventory ci = new NpcMiscInventory(TraderGrid.CURRENCY_SIZE);
                NpcMiscInventory si = new NpcMiscInventory(TraderGrid.SOLD_SIZE);
                ci.setFromNBT(lookupProvider, p.getCompound("Tc"));
                si.setFromNBT(lookupProvider, p.getCompound("Ts"));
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
                if (titles.size() >= MAX_PAGES) break;
                String t = tag.getAsString();
                titles.add(t.length() > 256 ? t.substring(0, 256) : t);
            }
            while (titles.size() < c.size()) {
                titles.add("");
            }
            TITLES.put(role, titles);
            GRIDS.put(role, grids);
        }
    }
}
