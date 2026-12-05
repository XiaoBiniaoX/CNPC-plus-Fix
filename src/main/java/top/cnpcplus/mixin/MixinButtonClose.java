package top.cnpcplus.mixin;

import noppes.npcs.shared.client.gui.components.GuiWrapper;
import noppes.npcs.shared.client.gui.components.GuiBasicContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpcplus.client.gui.ButtonFeedback;

@Mixin(value = {GuiWrapper.class, GuiBasicContainer.class}, remap = false)
public abstract class MixinButtonClose {
    @Inject(method = "close", at = @At("HEAD"), require = 1)
    private void cnpcplus$finishClicks(CallbackInfo ci) {
        Object owner = this;
        ButtonFeedback.finish(owner instanceof GuiWrapper wrapper ? wrapper : ((GuiBasicContainer<?>)owner).getWrapper());
    }
}
