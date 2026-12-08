package top.cnpcplus.mixin;

import noppes.npcs.controllers.DialogController;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = DialogController.class, remap = false)
public abstract class MixinDialogControllerAtomicLoad {
    @Redirect(method = "<init>", at = @At(value = "FIELD",
            target = "Lnoppes/npcs/controllers/DialogController;instance:Lnoppes/npcs/controllers/DialogController;",
            opcode = Opcodes.PUTSTATIC), remap = false, require = 1)
    private void cnpcplus$deferInstanceAssign(DialogController value) {
    }

    @Inject(method = "load", at = @At("RETURN"), remap = false, require = 1)
    private void cnpcplus$commitInstance(CallbackInfo ci) {
        DialogController.instance = (DialogController) (Object) this;
    }
}
