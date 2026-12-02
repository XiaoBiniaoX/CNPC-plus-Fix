package top.cnpcplus;

import java.util.Arrays;
import net.minecraft.nbt.CompoundTag;
import noppes.npcs.Resistances;
import top.cnpcplus.stats.DamageResistanceTable;

public final class DamageResistanceRegression {
    public static void main(String[] args) {
        var resistance = new Resistances();
        resistance.melee = 1.5f;
        equal(DamageResistanceTable.get(resistance, "mob_attack"), 50, "initial native melee");
        DamageResistanceTable.setGroup(resistance, 1, -50);
        for (String type : new String[]{"arrow", "trident", "mob_projectile", "fireball", "unattributed_fireball", "wither_skull", "thrown"})
            equal(DamageResistanceTable.get(resistance, type), -50, "native projectile " + type);
        DamageResistanceTable.set(resistance, "mob_attack", 75);
        check(DamageResistanceTable.mixed(resistance, 0), "individual change collapsed melee group");
        equal(DamageResistanceTable.get(resistance, "player_attack"), 50, "unrelated melee detail");
        DamageResistanceTable.set(resistance, "mob_attack_no_aggro", 75);
        DamageResistanceTable.set(resistance, "player_attack", 75);
        equal(resistance.melee, 1.75f, "uniform details update native");
        resistance.melee = .5f;
        equal(DamageResistanceTable.get(resistance, "mob_attack"), -50, "direct native field sync");
        DamageResistanceTable.set(resistance, "arrow", 80);
        DamageResistanceTable.setGroup(resistance, 1, -50);
        equal(DamageResistanceTable.get(resistance, "arrow"), -50, "same native value resets mixed details");

        float[] all = new float[44];
        for (int i = 0; i < all.length; i++) all[i] = i % 2 == 0 ? -1000 : 1000;
        DamageResistanceTable.setAll(resistance, all);
        resistance.knockback = -9;
        CompoundTag tag = resistance.save();
        DamageResistanceTable.write(resistance, tag);
        var restored = new Resistances();
        restored.readToNBT(tag);
        DamageResistanceTable.read(restored, tag);
        check(Arrays.equals(all, DamageResistanceTable.values(restored)), "44-value NBT round trip");
        equal(restored.knockback, -9, "knockback lower bound NBT");
        var old = new CompoundTag();
        old.putFloat("Melee", 1.6f);
        old.putFloat("Arrow", .25f);
        old.putFloat("Explosion", 2);
        old.putFloat("Knockback", 1001);
        old.putFloat("CNPCPlusMagic", 1.3f);
        DamageResistanceTable.read(restored, old);
        equal(DamageResistanceTable.get(restored, "mob_attack"), 60, "legacy melee");
        equal(DamageResistanceTable.get(restored, "thrown"), -75, "legacy projectile");
        equal(DamageResistanceTable.get(restored, "magic"), 30, "legacy magic");
        equal(restored.knockback, 11, "old upper bound clamped");
        var details = new CompoundTag();
        details.putFloat("mob_attack", -100000);
        details.putFloat("arrow", Float.NaN);
        old.put("CNPCPlusDamageTypes", details);
        DamageResistanceTable.read(restored, old);
        equal(DamageResistanceTable.get(restored, "mob_attack"), -1000, "old detail lower bound");
        equal(DamageResistanceTable.get(restored, "arrow"), 0, "old nonfinite detail");
        for (float invalid : new float[]{-1001, 1001, Float.NaN, Float.POSITIVE_INFINITY}) {
            float[] before = DamageResistanceTable.values(resistance).clone();
            all[43] = invalid;
            boolean rejected = false;
            try { DamageResistanceTable.setAll(resistance, all); }
            catch (IllegalArgumentException expected) { rejected = true; }
            check(rejected && Arrays.equals(before, DamageResistanceTable.values(resistance)), "invalid array partly applied: " + invalid);
        }
        System.out.println("DAMAGE_RESISTANCE_MAPPING_RANGE_NBT=PASS");
    }

    private static void equal(float actual, float expected, String label) {
        check(Math.abs(actual - expected) < .001f, label + ": " + actual + " != " + expected);
    }
    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }
}
