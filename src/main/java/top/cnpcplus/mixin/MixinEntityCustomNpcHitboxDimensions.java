package top.cnpcplus.mixin;

import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import noppes.npcs.entity.EntityCustomNpc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import top.cnpcplus.api.hitbox.NpcHitboxApi;

@Mixin(value = EntityCustomNpc.class, priority = 900, remap = false)
public abstract class MixinEntityCustomNpcHitboxDimensions {
    @Inject(method = "m_6972_", at = @At("RETURN"), cancellable = true, require = 1)
    private void cnpcplus$finalDimensions(Pose pose, CallbackInfoReturnable<EntityDimensions> cir) {
        cir.setReturnValue(NpcHitboxApi.resolveDimensions((EntityCustomNpc)(Object)this, pose, cir.getReturnValue()));
    }
}
