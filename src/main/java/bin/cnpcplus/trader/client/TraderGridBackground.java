package bin.cnpcplus.trader.client;

import bin.cnpcplus.trader.TraderGrid;
import bin.cnpcplus.trader.TraderPager;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.AbstractContainerMenu;

public final class TraderGridBackground {
    private static final ResourceLocation PANEL = ResourceLocation.fromNamespaceAndPath("customnpcs", "textures/gui/menubg.png");
    private static final ResourceLocation SLOT = ResourceLocation.fromNamespaceAndPath("customnpcs", "textures/gui/slot.png");

    private TraderGridBackground() {}

    public static void draw(GuiGraphics graphics, AbstractContainerMenu menu, int x, int y, boolean setup) {
        var role = TraderGrid.role(menu);
        int rows = TraderPager.getRows(role), columns = TraderPager.getColumns(role);
        int width = (setup ? 420 : 223) + (columns - TraderGrid.BASE_COLUMNS) * (setup ? 94 : 72);
        int height = (setup ? 236 : 224) + (rows - TraderGrid.BASE_ROWS) * (setup ? 22 : 21);
        graphics.blitWithBorder(PANEL, x, y, 0, 0, width, height, 256, 220, 8);
        int first = rows * columns * (setup ? 3 : 1);
        for (int i = first; i < menu.slots.size(); i++) {
            var slot = menu.slots.get(i);
            graphics.blit(SLOT, x + slot.x - 1, y + slot.y - 1 - (setup ? 10 : 0), 0, 0, 18, 18);
        }
    }
}
