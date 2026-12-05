package top.cnpcplus.mixin;

import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import noppes.npcs.shared.client.gui.components.GuiButtonNop;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpcplus.client.gui.ButtonFeedback;

@Mixin(value = GuiButtonNop.class, remap = false)
public abstract class MixinNpcButtonPress extends Button {
    protected MixinNpcButtonPress(int x, int y, int w, int h, Component label, OnPress press, CreateNarration narration) {
        super(x, y, w, h, label, press, narration);
    }

    @Inject(method = "m_5716_", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$press(double x, double y, CallbackInfo ci) {
        GuiButtonNop button = (GuiButtonNop)(Object)this;
        if (ButtonFeedback.defer(button, () -> button.onClick(x, y))) ci.cancel();
    }

    @Override public void onPress() {
        if (!ButtonFeedback.owns((GuiButtonNop)(Object)this)) { super.onPress(); return; }
        if (!ButtonFeedback.defer(this, this::onPress)) onClick(0, 0);
    }

    @Override public boolean mouseClicked(double x, double y, int mouseButton) {
        if (isValidClickButton(mouseButton) && clicked(x, y)
                && ButtonFeedback.defer(this, () -> super.mouseClicked(x, y, mouseButton))) return true;
        return super.mouseClicked(x, y, mouseButton);
    }
}
