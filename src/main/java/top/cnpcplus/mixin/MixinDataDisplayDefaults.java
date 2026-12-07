package top.cnpcplus.mixin;

import net.minecraft.util.RandomSource;
import noppes.npcs.entity.data.DataDisplay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = DataDisplay.class, remap = false)
public abstract class MixinDataDisplayDefaults {
    // Skip the 1-in-10 DataPeople branch on both sides, including temporary render entities.
    @Redirect(method = "<init>", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/util/RandomSource;nextInt(I)I", remap = true), require = 1)
    private int cnpcplus$noRandomCreator(RandomSource random, int bound) { return 1; }

    @ModifyConstant(method = "<init>", constant = @Constant(stringValue = "Noppes"), require = 1)
    private String cnpcplus$defaultName(String original) { return "NPC"; }

    @ModifyConstant(method = "getRandomName", constant = @Constant(stringValue = "noppes"), require = 1)
    private String cnpcplus$fallbackName(String original) { return "NPC"; }
}
