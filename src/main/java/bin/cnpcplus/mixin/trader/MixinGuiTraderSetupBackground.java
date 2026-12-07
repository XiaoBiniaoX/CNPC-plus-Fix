package bin.cnpcplus.mixin.trader;

import bin.cnpcplus.trader.client.TraderGridBackground;
import noppes.npcs.client.gui.roles.GuiNpcTraderSetup;
import noppes.npcs.client.gui.util.GuiContainerNPCInterface2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = GuiContainerNPCInterface2.class, remap = false)
public abstract class MixinGuiTraderSetupBackground {
    @Redirect(method = "func_146976_a", at = @At(value = "INVOKE", target = "Lnoppes/npcs/client/gui/util/GuiContainerNPCInterface2;func_73729_b(IIIIII)V"), require = 2)
    private void cnpcplus$panel(GuiContainerNPCInterface2 gui, int x, int y, int u, int v, int width, int height) {
        if (!(gui instanceof GuiNpcTraderSetup)) { gui.drawTexturedModalRect(x, y, u, v, width, height); return; }
        if (u == 0) TraderGridBackground.draw(gui.inventorySlots, x, y, true);
    }
}
