package bin.cnpcplus.mixin;

import net.minecraft.world.phys.Vec3;
import noppes.npcs.client.renderer.RenderCustomNpc;
import noppes.npcs.entity.EntityCustomNpc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = RenderCustomNpc.class, remap = false)
public abstract class MixinRenderCustomNpcSittingYOffset {

    @Inject(method = "getRenderOffset", at = @At("RETURN"), cancellable = true, require = 1)
    private void cnpcplus$applySittingYOffset(EntityCustomNpc npc, float partialTicks,
                                               CallbackInfoReturnable<Vec3> cir) {
        if (npc.currentAnimation != 1 || !npc.isAlive()) return;

        double yOffset = (npc.ais.bodyOffsetY / 10.0 - 0.5) * npc.display.getSize() / 5.0;
        cir.setReturnValue(cir.getReturnValue().add(0.0, yOffset, 0.0));
    }
}
