package bin.cnpcplus.mixin.bard;

import bin.cnpcplus.bard.BardLoopKeeper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import noppes.npcs.client.controllers.MusicController;
import noppes.npcs.client.gui.select.GuiSoundSelection;
import noppes.npcs.client.gui.util.SubGuiInterface;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GuiSoundSelection.class, remap = false)
public abstract class MixinGuiSoundSelection extends SubGuiInterface {
    @Unique private ISound cnpcplus$preview;

    @Inject(method = "<init>", at = @At("RETURN"), require = 1)
    private void cnpcplus$beginPreview(String sound, CallbackInfo ci) {
        MusicController.Instance.stopMusic();
        BardLoopKeeper.clear();
    }

    @Redirect(method = "func_146284_a", at = @At(value = "INVOKE",
            target = "Lnoppes/npcs/client/controllers/MusicController;playSound(Lnet/minecraft/util/SoundCategory;Ljava/lang/String;IIIFF)V"), require = 1)
    private void cnpcplus$playPreview(MusicController controller, SoundCategory category, String sound,
                                      int x, int y, int z, float volume, float pitch) {
        save();
        cnpcplus$preview = new PositionedSoundRecord(new ResourceLocation(sound), category, volume, pitch,
                false, 0, ISound.AttenuationType.LINEAR, x + 0.5F, y, z + 0.5F);
        Minecraft.getMinecraft().getSoundHandler().playSound(cnpcplus$preview);
    }

    @Override public void save() {
        if (cnpcplus$preview != null) {
            Minecraft.getMinecraft().getSoundHandler().stopSound(cnpcplus$preview);
            cnpcplus$preview = null;
        }
    }
}
