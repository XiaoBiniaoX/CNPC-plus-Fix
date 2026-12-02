package top.cnpcplus.mixin;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import noppes.npcs.Resistances;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import top.cnpcplus.stats.DamageResistanceTable;

@Mixin(value = Resistances.class, remap = false)
public abstract class MixinResistances {
    @Inject(method = "save", at = @At("RETURN"), require = 1)
    private void cnpcplus$saveArray(CallbackInfoReturnable<CompoundTag> cir) {
        DamageResistanceTable.write((Resistances)(Object)this, cir.getReturnValue());
    }
    @Inject(method = "readToNBT", at = @At("RETURN"), require = 1)
    private void cnpcplus$readArray(CompoundTag tag, CallbackInfo ci) {
        DamageResistanceTable.read((Resistances)(Object)this, tag);
    }
    @Inject(method = "applyResistance", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$applyArray(DamageSource source, float damage, CallbackInfoReturnable<Float> cir) {
        int index = DamageResistanceTable.index(source);
        if (index >= 0) cir.setReturnValue(Math.max(0, damage * (1 - DamageResistanceTable.values((Resistances)(Object)this)[index] / 100)));
    }
    @Inject(method = "applyResistance", at = @At("RETURN"), cancellable = true, require = 1)
    private void cnpcplus$nonNegativeDamage(DamageSource source, float damage, CallbackInfoReturnable<Float> cir) {
        // Unknown mod sources retain CNPC's native categories with the expanded range.
        if (cir.getReturnValue() < 0) cir.setReturnValue(0f);
    }
}
