package bin.cnpcplus.mixin.bard;

import bin.cnpcplus.bard.BardRangeGuard;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import noppes.npcs.client.controllers.MusicController;
import noppes.npcs.client.gui.select.GuiSoundSelection;
import noppes.npcs.shared.client.gui.components.GuiBasic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GuiSoundSelection.class, remap = false)
public class MixinGuiSoundSelection extends GuiBasic {
    @Unique private SoundInstance cnpcplus$preview;

    @Inject(method = "<init>", at = @At("RETURN"), require = 1)
    private void cnpcplus$beginPreview(String sound, CallbackInfo ci) {
        MusicController.Instance.stopMusic();
        BardRangeGuard.forget();
    }

    @Redirect(method = "buttonEvent", at = @At(value = "INVOKE",
            target = "Lnoppes/npcs/client/controllers/MusicController;playSound(Lnet/minecraft/sounds/SoundSource;Ljava/lang/String;Lnet/minecraft/core/BlockPos;FF)V"), require = 1)
    private void cnpcplus$playPreview(MusicController controller, SoundSource source, String sound,
                                      BlockPos pos, float volume, float pitch) {
        // Track previews in the same single music slot so the next Play stops this instance.
        BardRangeGuard.forget();
        controller.playMusic(sound, this.player, false);
        this.cnpcplus$preview = controller.playing;
    }

    @Override
    public void save() {
        MusicController controller = MusicController.Instance;
        if (this.cnpcplus$preview != null && controller.playing == this.cnpcplus$preview) {
            controller.stopMusic();
            BardRangeGuard.forget();
        }
        this.cnpcplus$preview = null;
    }

    @Override
    public void removed() {
        this.save();
        super.removed();
    }
}
