package top.cnpcplus.mixin;

import net.minecraft.client.gui.screens.Screen;
import noppes.npcs.shared.client.gui.components.GuiWrapper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpcplus.clone.client.CloneEditorClient;

@Mixin(value = GuiWrapper.class, remap = false)
public abstract class MixinCloneEditorClose {
    @Shadow public Screen gui;
    @Inject(method = "close", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$alwaysCloseBackup(CallbackInfo ci) {
        if (CloneEditorClient.close(gui)) ci.cancel();
    }
}
