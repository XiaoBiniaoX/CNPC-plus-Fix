package top.cnpcplus.mixin;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import noppes.npcs.Resistances;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import top.cnpcplus.stats.DamageResistanceTable;

@Mixin(value = Resistances.class, remap = false)
public class MixinResistances {

    @Shadow public float knockback;
    @Shadow public float arrow;
    @Shadow public float melee;
    @Shadow public float explosion;

    @Inject(method = "save", at = @At("RETURN"), remap = false)
    private void cnpcplus$saveExt(CallbackInfoReturnable<CompoundTag> cir) {
        DamageResistanceTable.write((Resistances)(Object)this, cir.getReturnValue());
    }

    @Inject(method = "readToNBT", at = @At("RETURN"), remap = false)
    private void cnpcplus$readExt(CompoundTag compound, CallbackInfo ci) {
        DamageResistanceTable.read((Resistances)(Object)this, compound);
    }

    @Inject(method = "applyResistance", at = @At("HEAD"), remap = false, cancellable = true)
    private void cnpcplus$applyResistance(DamageSource source, float damage, CallbackInfoReturnable<Float> cir) {
        int index = DamageResistanceTable.index(source);
        if (index >= 0) cir.setReturnValue(Math.max(0, damage * (1 - DamageResistanceTable.values((Resistances)(Object)this)[index] / 100)));
    }

    @Inject(method = "applyResistance", at = @At("RETURN"), remap = false, cancellable = true)
    private void cnpcplus$nonNegativeDamage(DamageSource source, float damage, CallbackInfoReturnable<Float> cir) {
        // Original CNPC fallback also accepts our expanded native multipliers.
        if (cir.getReturnValue() < 0) cir.setReturnValue(0f);
    }
}
