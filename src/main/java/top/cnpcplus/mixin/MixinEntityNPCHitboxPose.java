package top.cnpcplus.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.entity.EntityCustomNpc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import top.cnpcplus.data.NpcHitboxStore;

@Mixin(value = Entity.class, remap = false)
public abstract class MixinEntityNPCHitboxPose {
    @Inject(method = "makeBoundingBox", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$rectangularBox(CallbackInfoReturnable<AABB> cir) {
        // Entity.setPos runs in the superclass constructor, before the NPC display/model exists.
        if ((Object) this instanceof EntityNPCInterface npc && npc.display != null
                && (!(npc instanceof EntityCustomNpc custom) || custom.modelData != null)) cir.setReturnValue(
                NpcHitboxStore.makeBoundingBox(npc, npc.getPose(), npc.getX(), npc.getY(), npc.getZ()));
    }

}
