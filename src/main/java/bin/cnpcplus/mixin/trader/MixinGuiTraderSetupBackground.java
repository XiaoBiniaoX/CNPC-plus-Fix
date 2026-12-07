package bin.cnpcplus.mixin.trader;

import bin.cnpcplus.trader.client.TraderGridBackground;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import noppes.npcs.client.gui.roles.GuiNpcTraderSetup;
import noppes.npcs.client.gui.util.GuiContainerNPCInterface2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = GuiContainerNPCInterface2.class, remap = false)
public class MixinGuiTraderSetupBackground {
    @Redirect(method = "renderBg", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIIIII)V", ordinal = 0))
    private void cnpcplus$panel(GuiGraphics g, ResourceLocation texture, int x, int y, int u, int v, int width, int height) {
        if ((Object) this instanceof GuiNpcTraderSetup setup) TraderGridBackground.draw(g, setup.getMenu(), x, y, true);
        else g.blit(texture, x, y, u, v, width, height);
    }

    @Redirect(method = "renderBg", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIIIII)V", ordinal = 1))
    private void cnpcplus$rightPanel(GuiGraphics g, ResourceLocation texture, int x, int y, int u, int v, int width, int height) {
        if (!((Object) this instanceof GuiNpcTraderSetup)) g.blit(texture, x, y, u, v, width, height);
    }
}
