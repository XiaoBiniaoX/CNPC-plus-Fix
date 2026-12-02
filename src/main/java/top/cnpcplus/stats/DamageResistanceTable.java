package top.cnpcplus.stats;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import noppes.npcs.NpcDamageSource;
import noppes.npcs.Resistances;

/** Vanilla 1.21.1 catalogue; the 1.20.1 order remains stable, new types are appended. */
public final class DamageResistanceTable {
    public static final float LIMIT = 1000;
    public static final String[] TYPES = {
        "in_fire", "lightning_bolt", "on_fire", "lava", "hot_floor", "in_wall", "cramming", "drown",
        "starve", "cactus", "fall", "fly_into_wall", "out_of_world", "generic", "magic", "wither",
        "dragon_breath", "dry_out", "sweet_berry_bush", "freeze", "stalagmite", "falling_block",
        "falling_anvil", "falling_stalactite", "sting", "mob_attack", "mob_attack_no_aggro", "player_attack",
        "arrow", "trident", "mob_projectile", "fireworks", "fireball", "unattributed_fireball", "wither_skull",
        "thrown", "indirect_magic", "thorns", "explosion", "player_explosion", "sonic_boom", "bad_respawn_point",
        "outside_border", "generic_kill", "wind_charge", "campfire", "spit"
    };
    private static final class Entry {
        final float[] percentages = new float[TYPES.length];
        final float[] nativeValues = {Float.NaN, Float.NaN, Float.NaN};
    }
    private static final Map<Resistances, Entry> VALUES = new WeakHashMap<>();
    private DamageResistanceTable() {}

    public static int index(String id) {
        ResourceLocation key = id == null ? null : ResourceLocation.tryParse(id);
        if (key == null || !key.getNamespace().equals("minecraft")) throw new IllegalArgumentException("Not a vanilla damage type: " + id);
        for (int i = 0; i < TYPES.length; i++) if (TYPES[i].equals(key.getPath())) return i;
        throw new IllegalArgumentException("Unknown vanilla damage type: " + id);
    }
    public static float validate(float percent) {
        if (!Float.isFinite(percent) || Math.abs(percent) > LIMIT) throw new IllegalArgumentException("Resistance must be -1000..1000 percent");
        return percent;
    }
    public static synchronized float[] values(Resistances resistance) {
        Entry entry = VALUES.computeIfAbsent(resistance, key -> new Entry());
        for (int group = 0; group < 3; group++) {
            float value = nativeValue(resistance, group);
            if (value == entry.nativeValues[group]) continue;
            for (int i = 0; i < TYPES.length; i++) if (group(TYPES[i]) == group) entry.percentages[i] = (value - 1) * 100;
            entry.nativeValues[group] = value;
        }
        return entry.percentages;
    }
    public static float get(Resistances resistance, String type) { return values(resistance)[index(type)]; }
    public static void set(Resistances resistance, String type, float percent) {
        int index = index(type);
        percent = validate(percent);
        values(resistance)[index] = percent;
        updateNative(resistance);
    }

    public static void setAll(Resistances resistance, float[] percentages) {
        if (percentages == null || percentages.length != TYPES.length) throw new IllegalArgumentException("Expected " + TYPES.length + " vanilla resistance values");
        for (float value : percentages) validate(value);
        System.arraycopy(percentages, 0, values(resistance), 0, percentages.length);
        updateNative(resistance);
    }

    // CNPC's original categories; knockback is independent of damage types.
    private static int group(String type) {
        return switch (type) {
            case "mob_attack", "mob_attack_no_aggro", "player_attack" -> 0;
            case "arrow", "trident", "mob_projectile", "fireball", "unattributed_fireball", "wither_skull", "thrown", "wind_charge", "spit" -> 1;
            case "explosion", "player_explosion" -> 2;
            default -> -1;
        };
    }

    public static float nativeValue(Resistances resistance, int group) {
        return switch (group) { case 0 -> resistance.melee; case 1 -> resistance.arrow; case 2 -> resistance.explosion; default -> resistance.knockback; };
    }

    public static void setGroup(Resistances resistance, int group, float percent) {
        percent = validate(percent);
        float[] values = values(resistance);
        setNative(resistance, group, 1 + percent / 100);
        for (int i = 0; i < TYPES.length; i++) if (group(TYPES[i]) == group) values[i] = percent;
    }

    private static synchronized void setNative(Resistances resistance, int group, float value) {
        switch (group) { case 0 -> resistance.melee = value; case 1 -> resistance.arrow = value; case 2 -> resistance.explosion = value; }
        VALUES.get(resistance).nativeValues[group] = value;
    }

    public static boolean mixed(Resistances resistance, int group) {
        float[] values = values(resistance);
        float first = values[index(group == 0 ? "mob_attack" : group == 1 ? "arrow" : "explosion")];
        for (int i = 0; i < TYPES.length; i++) if (group(TYPES[i]) == group && values[i] != first) return true;
        return false;
    }

    private static void updateNative(Resistances resistance) {
        for (int group = 0; group < 3; group++) {
            if (mixed(resistance, group)) continue;
            String type = group == 0 ? "mob_attack" : group == 1 ? "arrow" : "explosion";
            setNative(resistance, group, 1 + get(resistance, type) / 100);
        }
    }

    public static int index(DamageSource source) {
        if (source.is(NpcDamageSource.NPC)) return index("mob_attack");
        var key = source.typeHolder().unwrapKey();
        if (key.isEmpty() || !key.get().location().getNamespace().equals("minecraft")) return -1;
        String type = key.get().location().getPath();
        for (int i = 0; i < TYPES.length; i++) if (TYPES[i].equals(type)) return i;
        return -1;
    }

    public static void read(Resistances resistance, CompoundTag tag) {
        resistance.melee = readMultiplier(tag, "Melee");
        resistance.arrow = readMultiplier(tag, "Arrow");
        resistance.explosion = readMultiplier(tag, "Explosion");
        resistance.knockback = readMultiplier(tag, "Knockback");
        float[] result = values(resistance);
        CompoundTag array = tag.getCompound("CNPCPlusDamageTypes");
        float generic = tag.contains("CNPCPlusGenericDamage") ? tag.getFloat("CNPCPlusGenericDamage")
                : tag.contains("CNPCPlusGeneric") ? tag.getFloat("CNPCPlusGeneric") : 1;
        float magic = tag.contains("CNPCPlusMagicDamage") ? tag.getFloat("CNPCPlusMagicDamage")
                : tag.contains("CNPCPlusMagic") ? tag.getFloat("CNPCPlusMagic") : 1;
        for (int i = 0; i < TYPES.length; i++) {
            String type = TYPES[i];
            float legacy = switch (type) {
                case "generic", "cramming", "falling_anvil", "cactus" -> generic;
                case "indirect_magic", "sonic_boom", "outside_border", "thorns", "magic", "lightning_bolt", "generic_kill" -> magic;
                case "arrow", "trident", "mob_projectile", "fireball", "unattributed_fireball", "wither_skull", "thrown", "wind_charge", "spit" -> resistance.arrow;
                case "mob_attack", "mob_attack_no_aggro", "player_attack" -> resistance.melee;
                case "explosion", "player_explosion" -> resistance.explosion;
                default -> 1;
            };
            float value = tag.contains("CNPCPlusDamageTypes") ? array.getFloat(type) : (legacy - 1) * 100;
            result[i] = Float.isFinite(value) ? Math.max(-LIMIT, Math.min(LIMIT, value)) : 0;
        }
        updateNative(resistance);
    }
    private static float readMultiplier(CompoundTag tag, String key) {
        float value = tag.contains(key) ? tag.getFloat(key) : 1;
        return Float.isFinite(value) ? Math.max(1 - LIMIT / 100, Math.min(1 + LIMIT / 100, value)) : 1;
    }
    public static void write(Resistances resistance, CompoundTag tag) {
        CompoundTag array = new CompoundTag();
        float[] values = values(resistance);
        for (int i = 0; i < TYPES.length; i++) array.putFloat(TYPES[i], values[i]);
        tag.putFloat("Melee", resistance.melee);
        tag.putFloat("Arrow", resistance.arrow);
        tag.putFloat("Explosion", resistance.explosion);
        tag.put("CNPCPlusDamageTypes", array);
        tag.remove("CNPCPlusGeneric");
        tag.remove("CNPCPlusMagic");
        tag.remove("CNPCPlusGenericDamage");
        tag.remove("CNPCPlusMagicDamage");
    }
}
