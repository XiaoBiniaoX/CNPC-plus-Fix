package bin.cnpcplus.mixin.visibility;

import bin.cnpcplus.data.NpcVisibility;
import net.minecraft.entity.EntityLivingBase;
import noppes.npcs.ai.selector.NPCAttackSelector;
import noppes.npcs.entity.EntityNPCInterface;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = NPCAttackSelector.class, remap = false)
public class MixinNpcVisibilitySelector {
    @Shadow private EntityNPCInterface npc;

    @Inject(method = "isEntityApplicable", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$visibleTarget(EntityLivingBase target, CallbackInfoReturnable<Boolean> cir) {
        if (NpcVisibility.hiddenFromTarget(npc, target)) cir.setReturnValue(false);
    }
}
