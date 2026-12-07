package bin.cnpcplus.mixin.gui;

import bin.cnpcplus.client.gui.ButtonFeedback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiScreen.class)
public abstract class MixinScreenButtonFeedback {
    @Redirect(method = "mouseClicked", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiButton;mousePressed(Lnet/minecraft/client/Minecraft;II)Z"), require = 1)
    private boolean cnpcplus$click(GuiButton button, Minecraft mc, int x, int y) {
        GuiScreen screen = (GuiScreen) (Object) this;
        return ButtonFeedback.click(screen, button, mc, x, y, () -> ButtonFeedback.dispatch(screen, button));
    }
    @Redirect(method = "drawScreen", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiButton;drawButton(Lnet/minecraft/client/Minecraft;IIF)V"), require = 1)
    private void cnpcplus$draw(GuiButton button, Minecraft mc, int x, int y, float partial) {
        ButtonFeedback.draw(button, mc, x, y, partial);
    }
    @Inject(method = "initGui", at = @At("HEAD"), require = 1)
    private void cnpcplus$rebuild(CallbackInfo ci) { ButtonFeedback.cancel((GuiScreen) (Object) this); }
}
