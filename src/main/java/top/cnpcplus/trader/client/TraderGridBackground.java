package top.cnpcplus.trader.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.AbstractContainerMenu;
import top.cnpcplus.trader.TraderGrid;
import top.cnpcplus.trader.TraderPager;

public final class TraderGridBackground {
    private static final ResourceLocation PANEL = new ResourceLocation("customnpcs", "textures/gui/menubg.png");
    private static final ResourceLocation SLOT = new ResourceLocation("customnpcs", "textures/gui/slot.png");
    private TraderGridBackground() {}
    public static void draw(GuiGraphics g, AbstractContainerMenu menu, int x, int y, boolean setup) {
        var role = TraderGrid.role(menu);
        int width = (setup ? 420 : 223) + (TraderPager.getColumns(role) - 3) * (setup ? 94 : 72);
        int height = (setup ? 236 : 224) + (TraderPager.getRows(role) - 6) * (setup ? 22 : 21);
        g.blitNineSliced(PANEL, x, y, width, height, 8, 256, 220, 0, 0);
        int first = TraderGrid.count(role) * (setup ? 3 : 1);
        for (int i = first; i < menu.slots.size(); i++) {
            var slot = menu.slots.get(i);
            g.blit(SLOT, x + slot.x - 1, y + slot.y - 1 - (setup ? 10 : 0), 0, 0, 18, 18);
        }
    }
}
