package bin.cnpcplus.mixin.gui;

import bin.cnpcplus.client.gui.ButtonFeedback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import noppes.npcs.client.gui.custom.GuiCustom;
import noppes.npcs.client.gui.custom.components.CustomGuiButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = CustomGuiButton.class, remap = false)
public abstract class MixinCustomButtonFeedback {
    @Redirect(method = "mouseClicked", at = @At(value = "INVOKE", target = "Lnoppes/npcs/client/gui/custom/GuiCustom;buttonClick(Lnoppes/npcs/client/gui/custom/components/CustomGuiButton;)V"), require = 1)
    private void cnpcplus$click(GuiCustom gui, CustomGuiButton button) {
        if (ButtonFeedback.applies(gui, button)) ButtonFeedback.queue(gui, button, () -> gui.buttonClick(button));
        else gui.buttonClick(button);
    }
    @Inject(method = "onRender", at = @At("HEAD"), require = 1)
    private void cnpcplus$down(Minecraft mc, int x, int y, int wheel, float partial, CallbackInfo ci) {
        if (ButtonFeedback.pressed((CustomGuiButton) (Object) this)) {
            GlStateManager.pushMatrix(); GlStateManager.translate(0, 1, 0);
        }
    }
    @Inject(method = "onRender", at = @At("RETURN"), require = 1)
    private void cnpcplus$up(Minecraft mc, int x, int y, int wheel, float partial, CallbackInfo ci) {
        if (ButtonFeedback.pressed((CustomGuiButton) (Object) this)) GlStateManager.popMatrix();
    }
}
