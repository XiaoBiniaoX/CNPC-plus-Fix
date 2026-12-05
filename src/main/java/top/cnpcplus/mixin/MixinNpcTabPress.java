package top.cnpcplus.mixin;

import noppes.npcs.shared.client.gui.components.GuiMenuTopButton;
import noppes.npcs.shared.client.gui.components.GuiButtonBiDirectional;
import noppes.npcs.shared.client.gui.components.GuiButtonNop;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import top.cnpcplus.client.gui.ButtonFeedback;

@Mixin(value = {GuiMenuTopButton.class, GuiButtonBiDirectional.class}, remap = false)
public abstract class MixinNpcTabPress {
    @Inject(method = "m_6375_", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$click(double x, double y, int mouseButton, CallbackInfoReturnable<Boolean> cir) {
        GuiButtonNop button = (GuiButtonNop)(Object)this;
        boolean hit = button instanceof GuiMenuTopButton top ? !top.active && top.visible && top.hover
                : button.active && button.visible && button.isMouseOver(x, y);
        if (mouseButton == 0 && hit && ButtonFeedback.defer(button, () -> {
            if (button instanceof GuiMenuTopButton) button.onClick(x, y);
            else button.mouseClicked(x, y, mouseButton);
        }))
            cir.setReturnValue(true);
    }

    @Inject(method = "m_5716_", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$press(double x, double y, CallbackInfo ci) {
        GuiButtonNop button = (GuiButtonNop)(Object)this;
        if (ButtonFeedback.defer(button, () -> button.onClick(x, y))) ci.cancel();
    }
}
