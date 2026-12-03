package bin.cnpcplus.mixin.script;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.LivingEntity;
import noppes.npcs.ScriptPlayerEventHandler;
import noppes.npcs.api.event.PlayerEvent;
import noppes.npcs.controllers.data.PlayerScriptData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import top.cnpcplus.ranged.ProjectileExplosionBuffs;

@Mixin(value = ScriptPlayerEventHandler.class, remap = false)
public abstract class MixinPlayerDamageCancellation {
    @WrapOperation(method = "invoke(Lnet/neoforged/neoforge/event/entity/living/LivingDamageEvent$Pre;)V",
            at = @At(value = "INVOKE", target = "Lnoppes/npcs/EventHooks;onPlayerDamaged(Lnoppes/npcs/controllers/data/PlayerScriptData;Lnoppes/npcs/api/event/PlayerEvent$DamagedEvent;)Z"),
            require = 1)
    private boolean cnpcplus$applyDamageCancellation(PlayerScriptData handler, PlayerEvent.DamagedEvent event,
                                                     Operation<Boolean> original) {
        boolean canceled = original.call(handler, event);
        if (canceled) {
            event.damage = 0.0F;
            ProjectileExplosionBuffs.markCancelled((LivingEntity) handler.getPlayer().getMCEntity());
        }
        return canceled;
    }
}
