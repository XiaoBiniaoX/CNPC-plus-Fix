package bin.cnpcplus.mixin.visibility;

import bin.cnpcplus.data.NpcVisibility;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import noppes.npcs.client.renderer.RenderNPCInterface;
import noppes.npcs.entity.EntityNPCInterface;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = RenderNPCInterface.class, remap = false)
public class MixinRenderNpcVisibility {
    @Inject(method = "doRender(Lnoppes/npcs/entity/EntityNPCInterface;DDDFF)V", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$hideModel(EntityNPCInterface npc, double x, double y, double z, float yaw, float ticks, CallbackInfo ci) {
        if (NpcVisibility.hidden(npc, Minecraft.getMinecraft().player)) ci.cancel();
    }

    @Inject(method = "renderName(Lnoppes/npcs/entity/EntityNPCInterface;DDD)V", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$hideName(EntityNPCInterface npc, double x, double y, double z, CallbackInfo ci) {
        if (NpcVisibility.hidden(npc, Minecraft.getMinecraft().player)) ci.cancel();
    }

    @Inject(method = "func_76979_b", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$hideShadowAndFire(Entity entity, double x, double y, double z, float yaw, float ticks, CallbackInfo ci) {
        if (NpcVisibility.hidden((EntityNPCInterface) entity, Minecraft.getMinecraft().player)) ci.cancel();
    }
}
