package top.cnpcplus.mixin;

import noppes.npcs.entity.EntityCustomNpc;
import noppes.npcs.client.renderer.RenderCustomNpc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = RenderCustomNpc.class, remap = false)
public abstract class MixinRenderCustomNpcSitOffset {
    // STORE ordinal counts writes to slot 4; its first write precedes pose compensation.
    @ModifyVariable(method = "getRenderOffset", at = @At(value = "STORE", ordinal = 0),
            index = 4, remap = false, require = 1)
    private float cnpcplus$retainSitYOffset(float yOffset, EntityCustomNpc npc, float partialTicks) {
        return npc.currentAnimation == 1 ? npc.ais.bodyOffsetY / 10.0F - 0.5F : yOffset;
    }
}
