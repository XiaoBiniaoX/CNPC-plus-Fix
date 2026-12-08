package bin.cnpcplus.mixin.render;

import noppes.npcs.client.renderer.RenderNPCInterface;
import noppes.npcs.entity.EntityNPCInterface;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = RenderNPCInterface.class, remap = false)
public abstract class MixinRenderNPCSittingOffset {
    @ModifyVariable(method = "renderLivingAt(Lnoppes/npcs/entity/EntityNPCInterface;DDD)V",
            at = @At("HEAD"), argsOnly = true, ordinal = 1, require = 1)
    private double cnpcplus$sittingOffset(double y, EntityNPCInterface npc, double x, double originalY, double z) {
        // Animation 0 already receives this offset in the native method.
        if (npc.currentAnimation != 0 && npc.isEntityAlive() && !npc.isPlayerSleeping()
                && (npc.currentAnimation == 1 || npc.isRiding())) {
            y += (npc.ais.bodyOffsetY / 10.0F - 0.5F) / 5.0F * npc.display.getSize();
        }
        return y;
    }
}
