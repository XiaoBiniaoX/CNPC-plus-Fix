package bin.cnpcplus.trader.client;

import bin.cnpcplus.trader.TraderGrid;
import bin.cnpcplus.trader.TraderPager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.util.ResourceLocation;
import noppes.npcs.roles.RoleTrader;

public final class TraderGridBackground {
    private static final ResourceLocation PANEL = new ResourceLocation("customnpcs", "textures/gui/menubg.png");
    private static final ResourceLocation SLOT = new ResourceLocation("customnpcs", "textures/gui/slot.png");
    private TraderGridBackground() {}
    public static void draw(Container menu, int x, int y, boolean setup) {
        RoleTrader role = TraderGrid.role(menu);
        int width = (setup ? 420 : 223) + (TraderPager.getColumns(role) - 3) * (setup ? 94 : 72);
        int height = (setup ? 246 : 224) + (TraderPager.getRows(role) - 6) * (setup ? 22 : 21);
        int top = y - (setup ? 10 : 0);
        Minecraft mc = Minecraft.getMinecraft();
        GlStateManager.color(1, 1, 1, 1);
        mc.getTextureManager().bindTexture(PANEL);
        int[] xs = {0, 8, width - 8, width}, ys = {0, 8, height - 8, height};
        int[] us = {0, 8, 248, 256}, vs = {0, 8, 212, 220};
        for (int row = 0; row < 3; row++) for (int column = 0; column < 3; column++) {
            Gui.drawScaledCustomSizeModalRect(x + xs[column], top + ys[row], us[column], vs[row],
                    us[column + 1] - us[column], vs[row + 1] - vs[row],
                    xs[column + 1] - xs[column], ys[row + 1] - ys[row], 256, 256);
        }
        mc.getTextureManager().bindTexture(SLOT);
        for (int i = TraderGrid.count(role) * (setup ? 3 : 1); i < menu.inventorySlots.size(); i++) {
            Slot slot = menu.inventorySlots.get(i);
            Gui.drawModalRectWithCustomSizedTexture(x + slot.xPos - 1, top + slot.yPos - 1, 0, 0, 18, 18, 256, 256);
        }
    }
}
