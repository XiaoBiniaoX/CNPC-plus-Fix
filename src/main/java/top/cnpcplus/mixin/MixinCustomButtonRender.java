package top.cnpcplus.mixin;

import net.minecraft.client.gui.GuiGraphics;
import noppes.npcs.client.gui.custom.components.CustomGuiButton;
import noppes.npcs.client.gui.custom.components.CustomGuiButtonList;
import noppes.npcs.shared.client.gui.components.GuiColorButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpcplus.client.gui.ButtonFeedback;

@Mixin(value = {CustomGuiButton.class, CustomGuiButtonList.class, GuiColorButton.class}, remap = false)
public abstract class MixinCustomButtonRender {
    @Inject(method = "onRender", at = @At("HEAD"), require = 1)
    private void cnpcplus$down(GuiGraphics g, int x, int y, float partial, CallbackInfo ci) {
        ButtonFeedback.begin((CustomGuiButton)(Object)this, g);
    }

    @Inject(method = "onRender", at = @At("RETURN"), require = 1)
    private void cnpcplus$bevel(GuiGraphics g, int x, int y, float partial, CallbackInfo ci) {
        ButtonFeedback.end((CustomGuiButton)(Object)this, g);
    }
}
