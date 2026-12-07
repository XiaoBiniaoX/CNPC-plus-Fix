package top.cnpcplus.mixin;

import net.minecraft.client.gui.GuiGraphics;
import noppes.npcs.shared.client.gui.components.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpcplus.client.gui.ButtonFeedback;

@Mixin(value = {GuiButtonNop.class, GuiMenuTopButton.class, GuiMenuSideButton.class, GuiMenuTopIconButton.class,
        GuiButtonBiDirectional.class, GuiButtonNextPage.class}, remap = false)
public abstract class MixinNpcButtonRender {
    @Inject(method = "renderWidget", at = @At("HEAD"), require = 1)
    private void cnpcplus$down(GuiGraphics g, int x, int y, float partial, CallbackInfo ci) {
        ButtonFeedback.begin((GuiButtonNop)(Object)this, g);
    }
    @Inject(method = "renderWidget", at = @At("RETURN"), require = 1)
    private void cnpcplus$bevel(GuiGraphics g, int x, int y, float partial, CallbackInfo ci) {
        ButtonFeedback.end((GuiButtonNop)(Object)this, g);
    }
}
