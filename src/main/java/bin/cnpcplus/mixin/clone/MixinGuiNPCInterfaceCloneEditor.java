package bin.cnpcplus.mixin.clone;

import bin.cnpcplus.clone.CloneEditorClient;
import noppes.npcs.client.gui.util.GuiNPCInterface;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GuiNPCInterface.class, remap = false)
public abstract class MixinGuiNPCInterfaceCloneEditor {
    @Inject(method = "close", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$closeDetachedOnEscape(CallbackInfo ci) {
        if (!CloneEditorClient.active()) return;
        CloneEditorClient.closeFrom((GuiNPCInterface) (Object) this);
        ci.cancel();
    }
}
