package bin.cnpcplus.mixin.gui;

import bin.cnpcplus.client.gui.ButtonFeedback;
import noppes.npcs.client.gui.custom.GuiCustom;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GuiCustom.class, remap = false)
public abstract class MixinCustomFeedbackLifecycle {
    @Inject(method = "func_73866_w_", at = @At("HEAD"), require = 1)
    private void cnpcplus$rebuild(CallbackInfo ci) { ButtonFeedback.cancel((GuiCustom) (Object) this); }
    @Inject(method = "func_146281_b", at = @At("HEAD"), require = 1)
    private void cnpcplus$close(CallbackInfo ci) { ButtonFeedback.flush((GuiCustom) (Object) this); }
}
