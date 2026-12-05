package bin.cnpcplus.mixin.visibility;

import bin.cnpcplus.data.NpcVisibility;
import net.minecraft.entity.EntityLivingBase;
import noppes.npcs.ai.EntityAIAttackTarget;
import noppes.npcs.entity.EntityNPCInterface;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = EntityAIAttackTarget.class, remap = false)
public class MixinNpcVisibilityMelee {
    @Shadow private EntityNPCInterface npc;

    @Inject(method = "func_75250_a", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$startVisibleAttack(CallbackInfoReturnable<Boolean> cir) {
        if (NpcVisibility.hiddenFromTarget(npc, npc.getAttackTarget())) cir.setReturnValue(false);
    }

    @Inject(method = "func_75253_b", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$continueVisibleAttack(CallbackInfoReturnable<Boolean> cir) {
        EntityLivingBase target = npc.getAttackTarget();
        if (target == null) target = npc.getRevengeTarget();
        if (NpcVisibility.hiddenFromTarget(npc, target)) cir.setReturnValue(false);
    }
}
