package bin.cnpcplus.mixin.bard;

import bin.cnpcplus.config.CnpcPlusConfig;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.SoundManager;
import net.minecraft.util.math.MathHelper;
import bin.cnpcplus.bard.BardSoundState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SoundManager.class)
public class MixinSoundManager {
    @Inject(method = "getClampedVolume", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$bardVolume(ISound sound, CallbackInfoReturnable<Float> cir) {
        if (sound == BardSoundState.playing) {
            cir.setReturnValue(MathHelper.clamp(sound.getVolume() * CnpcPlusConfig.getBardVolume(), 0.0F, 1.0F));
        }
        // All other sounds retain the native category-volume calculation and clamp.
    }
}
