package top.cnpcplus.mixin;

import net.minecraft.world.entity.LivingEntity;
import noppes.npcs.entity.EntityNPCInterface;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class MixinLivingEntityNpcHitbox {
    // Arrows inflate target AABBs; TaCZ also selects via isPickable. Width alone cannot disable hits.
    @Inject(method = "isPickable", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$noHitboxNoPick(CallbackInfoReturnable<Boolean> cir) {
        if ((Object)this instanceof EntityNPCInterface npc && npc.display.getHitboxState() == 1) {
            cir.setReturnValue(false);
        }
    }
}
