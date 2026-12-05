package bin.cnpcplus.mixin.visibility;

import bin.cnpcplus.data.NpcVisibility;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumHand;
import noppes.npcs.CustomNpcs;
import noppes.npcs.entity.EntityNPCInterface;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = EntityNPCInterface.class, remap = false)
public class MixinNpcVisibility {
    @Inject(method = "func_98034_c", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$hiddenFromPlayer(EntityPlayer player, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(NpcVisibility.hidden((EntityNPCInterface) (Object) this, player));
    }

    @Inject(method = "func_82150_aj", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$clientTransparency(CallbackInfoReturnable<Boolean> cir) {
        EntityNPCInterface npc = (EntityNPCInterface) (Object) this;
        if (npc.world.isRemote) {
            EntityPlayer player = CustomNpcs.proxy.getPlayer();
            if (player != null) cir.setReturnValue(npc.display.getVisible() == 2 || !NpcVisibility.isVisibleTo(npc.display, player));
        }
    }

    @Inject(method = "func_184645_a", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$visibleInteraction(EntityPlayer player, EnumHand hand, CallbackInfoReturnable<Boolean> cir) {
        if (NpcVisibility.hidden((EntityNPCInterface) (Object) this, player)) cir.setReturnValue(false);
    }
}
