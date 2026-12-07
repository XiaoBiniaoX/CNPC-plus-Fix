package top.cnpcplus.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import noppes.npcs.client.controllers.MusicController;
import noppes.npcs.client.gui.select.GuiSoundSelection;
import noppes.npcs.shared.client.gui.components.GuiBasic;
import noppes.npcs.shared.client.gui.components.GuiButtonNop;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A preview belongs to its selector and must end before the next preview or page close. */
@Mixin(value = GuiSoundSelection.class, remap = false)
public abstract class MixinGuiSoundSelection extends GuiBasic {
    @Shadow public ResourceLocation selectedResource;
    @Unique private SoundInstance cnpcplus$preview;

    @Inject(method = "<init>", at = @At("RETURN"), require = 1)
    private void cnpcplus$pauseBard(String sound, CallbackInfo ci) {
        MusicController.Instance.stopMusic();
    }

    @Inject(method = "buttonEvent", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$playPreview(GuiButtonNop button, CallbackInfo ci) {
        if (button.id != 1) return;
        ci.cancel();
        cnpcplus$stopPreview();
        MusicController.Instance.stopMusic();
        if (selectedResource == null) return;
        var pos = player.blockPosition();
        cnpcplus$preview = new SimpleSoundInstance(selectedResource, SoundSource.NEUTRAL, 1, 1,
                SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.LINEAR,
                pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, false);
        Minecraft.getInstance().getSoundManager().play(cnpcplus$preview);
    }

    @Unique
    private void cnpcplus$stopPreview() {
        if (cnpcplus$preview == null) return;
        Minecraft.getInstance().getSoundManager().stop(cnpcplus$preview);
        cnpcplus$preview = null;
    }

    @Override public void save() { cnpcplus$stopPreview(); }

    @Override public void removed() {
        cnpcplus$stopPreview();
        super.removed();
    }
}
