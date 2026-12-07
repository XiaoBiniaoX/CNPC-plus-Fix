package bin.cnpcplus.mixin.gui;

import bin.cnpcplus.client.gui.ButtonFeedback;
import bin.cnpcplus.trader.client.TraderGridClient;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.Minecraft;
import noppes.npcs.client.gui.util.GuiNpcTextField;
import noppes.npcs.client.gui.util.GuiNPCInterface;
import noppes.npcs.client.gui.util.GuiContainerNPCInterface;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = {GuiNPCInterface.class, GuiContainerNPCInterface.class}, remap = false, priority = 1100)
public abstract class MixinNpcFeedbackLifecycle {
    @Inject(method = "func_73866_w_", at = @At("HEAD"), require = 1)
    private void cnpcplus$rebuild(CallbackInfo ci) { ButtonFeedback.cancel((GuiScreen) (Object) this); }
    @Inject(method = "close", at = @At("HEAD"), require = 1)
    private void cnpcplus$close(CallbackInfo ci) { ButtonFeedback.flush((GuiScreen) (Object) this); }
    @Inject(method = "func_73864_a", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$waiting(int x, int y, int button, CallbackInfo ci) {
        if (TraderGridClient.waiting(this)) ci.cancel();
    }
    @Inject(method = "func_73869_a", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$waitingKey(char character, int key, CallbackInfo ci) {
        if (TraderGridClient.waiting(this) && key != 1
                && (key != Minecraft.getMinecraft().gameSettings.keyBindInventory.getKeyCode() || GuiNpcTextField.isActive())) ci.cancel();
    }
}
