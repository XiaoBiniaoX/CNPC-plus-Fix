package top.cnpcplus.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import noppes.npcs.entity.EntityNPCInterface;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import top.cnpcplus.data.NpcHitboxStore;

@Mixin(value = LivingEntity.class, remap = false)
public abstract class MixinLivingEntityHitboxPose {
    @Inject(method = "getLocalBoundsForPose", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$rectangularPose(Pose pose, CallbackInfoReturnable<AABB> cir) {
        if ((Object) this instanceof EntityNPCInterface npc) cir.setReturnValue(NpcHitboxStore.makeBoundingBox(npc, pose, 0, 0, 0));
    }

    @Redirect(method = "wouldNotSuffocateAtTargetPose", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/EntityDimensions;makeBoundingBox(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/AABB;"), require = 1)
    private AABB cnpcplus$targetPoseBox(EntityDimensions dimensions, Vec3 pos, Pose pose) {
        return (Object) this instanceof EntityNPCInterface npc
                ? NpcHitboxStore.makeBoundingBox(npc, pose, pos.x, pos.y, pos.z) : dimensions.makeBoundingBox(pos);
    }
}
