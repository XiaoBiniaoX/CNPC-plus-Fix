package bin.cnpcplus.mixin.gui;

import bin.cnpcplus.client.gui.ButtonFeedback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import noppes.npcs.client.gui.util.GuiNPCInterface;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = GuiNPCInterface.class, remap = false)
public abstract class MixinNpcButtonFeedback {
    @Redirect(method = "func_73864_a", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiButton;func_146116_c(Lnet/minecraft/client/Minecraft;II)Z"), require = 1)
    private boolean cnpcplus$click(GuiButton button, Minecraft mc, int x, int y) {
        GuiScreen screen = (GuiScreen) (Object) this;
        return ButtonFeedback.click(screen, button, mc, x, y, () -> ButtonFeedback.dispatch(screen, button));
    }
}
