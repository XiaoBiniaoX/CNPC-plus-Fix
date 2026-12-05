package top.cnpcplus.mixin;

import noppes.npcs.client.gui.custom.GuiCustom;
import noppes.npcs.client.gui.custom.components.CustomGuiButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpcplus.client.gui.ButtonFeedback;

@Mixin(value = CustomGuiButton.class, remap = false)
public abstract class MixinCustomButtonPress {
    @Shadow protected GuiCustom parent;

    @Inject(method = "m_5691_", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$press(CallbackInfo ci) {
        if (parent == null || !ButtonFeedback.ownClass(parent)) return;
        CustomGuiButton button = (CustomGuiButton)(Object)this;
        boolean right = button instanceof CustomButtonDirectionAccess direction && direction.cnpcplus$isRight();
        if (ButtonFeedback.defer(button, () -> {
            if (button instanceof CustomButtonDirectionAccess direction) direction.cnpcplus$setRight(right);
            button.onPress();
        })) ci.cancel();
    }
}
