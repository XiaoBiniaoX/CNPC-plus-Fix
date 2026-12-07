package bin.cnpcplus.mixin.entity.data;

import net.minecraft.server.level.ServerLevel;
import noppes.npcs.controllers.VisibilityController;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.entity.data.DataDisplay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Synchronize nearby clients even when the default visibility removes controller tracking. */
@Mixin(value = DataDisplay.class, remap = false)
public class MixinDataDisplayTrackNpc {

    @Shadow(remap = false)
    EntityNPCInterface npc;

    @Shadow(remap = false) private int visible;
    @Unique private int cnpcplus$previousVisible;

    @Inject(method = "setVisible", at = @At("HEAD"), remap = false, require = 1)
    private void cnpcplus$rememberVisible(int value, CallbackInfo ci) {
        cnpcplus$previousVisible = this.visible;
    }

    @Inject(method = "setVisible", at = @At("TAIL"), remap = false, require = 1)
    private void cnpcplus$trackNpc(int value, CallbackInfo ci) {
        if (cnpcplus$previousVisible == this.visible || this.npc == null
                || !(this.npc.level() instanceof ServerLevel level)
                || this.npc.isRemoved() || level.getEntity(this.npc.getId()) != this.npc) return;

        VisibilityController.instance.trackNpc(this.npc);
        double range = this.npc.getType().clientTrackingRange() * 16.0;
        double rangeSquared = range * range;
        for (var player : level.players()) {
            if (player.distanceToSqr(this.npc) <= rangeSquared)
                VisibilityController.checkIsVisible(this.npc, player);
        }
    }
}
