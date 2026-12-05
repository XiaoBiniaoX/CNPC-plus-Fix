package bin.cnpcplus.mixin.visibility;

import bin.cnpcplus.data.NpcVisibility;
import noppes.npcs.ai.EntityAIRangedAttack;
import noppes.npcs.entity.EntityNPCInterface;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = EntityAIRangedAttack.class, remap = false)
public class MixinNpcVisibilityRanged {
    @Shadow @Final private EntityNPCInterface npc;

    @Inject(method = "func_75250_a", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$visibleRangedAttack(CallbackInfoReturnable<Boolean> cir) {
        if (NpcVisibility.hiddenFromTarget(npc, npc.getAttackTarget())) cir.setReturnValue(false);
    }
}
