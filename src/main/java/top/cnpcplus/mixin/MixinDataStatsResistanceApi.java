package top.cnpcplus.mixin;

import noppes.npcs.Resistances;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.entity.data.DataStats;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpcplus.stats.DamageResistanceTable;

@Mixin(value = DataStats.class, remap = false)
public abstract class MixinDataStatsResistanceApi {
    @Shadow public Resistances resistances;
    @Shadow private EntityNPCInterface npc;
    @Unique public String[] getResistanceTypes() {
        return java.util.Arrays.stream(DamageResistanceTable.TYPES).map(type -> "minecraft:" + type).toArray(String[]::new);
    }
    @Unique public float getResistance(String type) { return DamageResistanceTable.get(resistances, type); }
    @Unique public void setResistance(String type, float percent) { DamageResistanceTable.set(resistances, type, percent); npc.updateClient = true; }
    @Unique public float[] getResistances() { return DamageResistanceTable.values(resistances).clone(); }
    @Unique public void setResistances(float[] percentages) {
        DamageResistanceTable.setAll(resistances, percentages);
        npc.updateClient = true;
    }
    @Unique public void setKnockbackResistance(float percent) { resistances.knockback = 1 + DamageResistanceTable.validate(percent) / 100; npc.updateClient = true; }
    @Unique public float getKnockbackResistance() { return (resistances.knockback - 1) * 100; }
    @Inject(method = "setResistance(IF)V", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$legacySet(int type, float value, CallbackInfo ci) {
        if (!Float.isFinite(value)) throw new IllegalArgumentException("Resistance must be finite");
        value = Math.max(1 - DamageResistanceTable.LIMIT / 100, Math.min(1 + DamageResistanceTable.LIMIT / 100, value));
        if (type >= 0 && type < 3) DamageResistanceTable.setGroup(resistances, type, (value - 1) * 100);
        if (type == 3) resistances.knockback = value;
        npc.updateClient = true;
        ci.cancel();
    }
}
