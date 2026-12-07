package bin.cnpcplus.mixin.gui;

import bin.cnpcplus.client.gui.ButtonFeedback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import noppes.npcs.client.gui.util.GuiMenuTopButton;
import noppes.npcs.client.gui.util.GuiNpcMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GuiNpcMenu.class, remap = false)
public abstract class MixinNpcMenuFeedback {
    @Shadow private GuiScreen parent;
    @Shadow protected abstract void topButtonPressed(GuiMenuTopButton button);
    @Redirect(method = "mouseClicked", at = @At(value = "INVOKE", target = "Lnoppes/npcs/client/gui/util/GuiMenuTopButton;func_146116_c(Lnet/minecraft/client/Minecraft;II)Z"), require = 1)
    private boolean cnpcplus$click(GuiMenuTopButton button, Minecraft mc, int x, int y) {
        return ButtonFeedback.click(parent, button, mc, x, y, () -> topButtonPressed(button));
    }
    @Redirect(method = "drawElements", at = @At(value = "INVOKE", target = "Lnoppes/npcs/client/gui/util/GuiMenuTopButton;func_191745_a(Lnet/minecraft/client/Minecraft;IIF)V"), require = 1)
    private void cnpcplus$draw(GuiMenuTopButton button, Minecraft mc, int x, int y, float partial) {
        ButtonFeedback.draw(button, mc, x, y, partial);
    }
    @Inject(method = "save", at = @At("HEAD"), require = 1)
    private void cnpcplus$flush(CallbackInfo ci) { ButtonFeedback.flush(parent); }
}
