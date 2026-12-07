package top.cnpcplus.mixin;

import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import noppes.npcs.entity.EntityCustomNpc;
import noppes.npcs.entity.EntityNPCInterface;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import top.cnpcplus.api.hitbox.NpcHitboxApi;

// Run after existing corpse reducers; a near-zero result is never expanded again.
@Mixin(value = EntityNPCInterface.class, priority = 900, remap = false)
public abstract class MixinEntityNPCHitboxDimensions {
    @Inject(method = "m_6094_", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$noHitboxNoPush(CallbackInfoReturnable<Boolean> cir) {
        if (((EntityNPCInterface)(Object)this).display.getHitboxState() == 1) cir.setReturnValue(false);
    }

    @Inject(method = "m_6972_", at = @At("RETURN"), cancellable = true, require = 1)
    private void cnpcplus$rectangularHitbox(Pose pose, CallbackInfoReturnable<EntityDimensions> cir) {
        // EntityCustomNpc has its own final-return hook, after its model scaling and corpse rules.
        if ((Object)this instanceof EntityCustomNpc) return;
        cir.setReturnValue(NpcHitboxApi.resolveDimensions((EntityNPCInterface)(Object)this, pose, cir.getReturnValue()));
    }
}
