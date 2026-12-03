package bin.cnpcplus.mixin.clone;

import bin.cnpcplus.clone.CloneEditorClient;
import noppes.npcs.client.gui.util.GuiNPCInterface;
import noppes.npcs.client.gui.util.GuiNpcMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GuiNpcMenu.class, remap = false)
public abstract class MixinGuiNpcMenuCloneEditor {
    @Shadow private net.minecraft.client.gui.GuiScreen parent;

    @Inject(method = "close", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$closeDetached(CallbackInfo ci) {
        if (!CloneEditorClient.active() || !(parent instanceof GuiNPCInterface)) return;
        CloneEditorClient.closeFrom((GuiNPCInterface) parent);
        ci.cancel();
    }
}
