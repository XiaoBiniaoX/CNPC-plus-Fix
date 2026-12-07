package bin.cnpcplus.mixin.gui;

import bin.cnpcplus.client.gui.ButtonFeedback;
import noppes.npcs.client.gui.util.SubGuiInterface;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SubGuiInterface.class, remap = false)
public abstract class MixinSubGuiFeedback {
    @Inject(method = "close", at = @At("HEAD"), require = 1)
    private void cnpcplus$close(CallbackInfo ci) { ButtonFeedback.flush((SubGuiInterface) (Object) this); }
}
