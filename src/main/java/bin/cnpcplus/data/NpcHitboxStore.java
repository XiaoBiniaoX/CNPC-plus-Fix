package bin.cnpcplus.data;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import bin.cnpcplus.api.hitbox.*;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.World;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.entity.data.DataDisplay;

/** Explicit dimensions are blocks at Size=5; zero retains the native/model-addon dimension. */
public final class NpcHitboxStore {
    public static final String KEY = "CNPCPlusHitbox";
    public static final float MAX = 100;
    public static final Settings AUTO = new Settings(0, 0, 0);
    private static final Map<DataDisplay, Settings> VALUES = new WeakHashMap<>();
    private static final Map<DataDisplay, Boolean> SOLID = new WeakHashMap<>();
    private static final Map<DataDisplay, Float> SHADOW = new WeakHashMap<>();
    private static final Map<EntityNPCInterface, HitboxState> DIMENSIONS = new WeakHashMap<>();
    private static final List<ModifierEntry> MODIFIERS = new ArrayList<>();
    private NpcHitboxStore() { }

    private static final class HitboxState {
        NpcHitboxSize effective;
        NpcHitboxDimensions dimensions;
        AxisAlignedBB localBox;
        int mode;
        long revision;
        boolean refreshing, resolving;
    }
    private static final class ModifierEntry {
        final ResourceLocation id;
        final int priority;
        final NpcFinalDimensionsModifier modifier;
        ModifierEntry(ResourceLocation id, int priority, NpcFinalDimensionsModifier modifier) {
            this.id = id; this.priority = priority; this.modifier = modifier;
        }
    }

    public static NpcHitboxApi.Registration registerModifier(ResourceLocation id, int priority, NpcFinalDimensionsModifier modifier) {
        Objects.requireNonNull(id, "id"); Objects.requireNonNull(modifier, "modifier");
        for (ModifierEntry entry : MODIFIERS) if (entry.id.equals(id)) throw new IllegalArgumentException("Duplicate hitbox modifier: " + id);
        ModifierEntry entry = new ModifierEntry(id, priority, modifier);
        MODIFIERS.add(entry);
        MODIFIERS.sort(Comparator.comparingInt((ModifierEntry value) -> value.priority).thenComparing(value -> value.id.toString()));
        return () -> MODIFIERS.remove(entry);
    }

    public static final class Settings {
        public final float length, width, height;
        public Settings(float length, float width, float height) {
            this.length = clean(length); this.width = clean(width); this.height = clean(height);
        }
        private static float clean(float value) { return Float.isFinite(value) ? Math.max(0, Math.min(MAX, value)) : 0; }
        public static Settings read(NBTTagCompound tag) {
            NBTTagCompound box = tag.getCompoundTag(KEY);
            return new Settings(box.getFloat("Length"), box.getFloat("Width"), box.getFloat("Height"));
        }
        public void write(NBTTagCompound tag) {
            if (length == 0 && width == 0 && height == 0) { tag.removeTag(KEY); return; }
            NBTTagCompound box = new NBTTagCompound();
            box.setFloat("Length", length); box.setFloat("Width", width); box.setFloat("Height", height);
            tag.setTag(KEY, box);
        }
    }
    public static Settings get(DataDisplay display) { return VALUES.getOrDefault(display, AUTO); }
    public static float shadow(DataDisplay display) { return SHADOW.getOrDefault(display, 1f); }
    public static void shadow(DataDisplay display, float value) { SHADOW.put(display, value); }
    public static void put(DataDisplay display, Settings settings) { VALUES.put(display, settings); }
    public static boolean isSolid(DataDisplay display) { return SOLID.containsKey(display); }
    public static int mode(DataDisplay display) { return isSolid(display) ? 2 : display.getHasHitbox() ? 0 : 1; }
    public static void solid(DataDisplay display, boolean solid) {
        if (solid) SOLID.put(display, true); else SOLID.remove(display);
    }
    public static void setMode(EntityNPCInterface npc, int mode) {
        npc.display.setHasHitbox(mode != 1);
        solid(npc.display, mode == 2);
        npc.updateClient = true;
        npc.updateHitbox();
    }
    public static void beginRefresh(EntityNPCInterface npc) {
        HitboxState state = DIMENSIONS.get(npc);
        if (state != null) {
            if (state.resolving) throw new IllegalStateException("Do not refresh dimensions from a hitbox modifier");
            state.refreshing = true;
        }
    }

    public static NpcHitboxSize effectiveSize(EntityNPCInterface npc) {
        HitboxState state = DIMENSIONS.get(npc);
        return state == null ? baseSize(npc) : state.effective;
    }
    public static NpcHitboxDimensions dimensions(EntityNPCInterface npc) {
        HitboxState state = DIMENSIONS.get(npc);
        if (state != null) return state.dimensions;
        NpcHitboxSize size = baseSize(npc);
        return new NpcHitboxDimensions(size.x(), size.y(), size.z());
    }
    public static long revision(EntityNPCInterface npc) {
        HitboxState state = DIMENSIONS.get(npc);
        return state == null ? 0 : state.revision;
    }

    private static boolean active(EntityNPCInterface npc) {
        return npc.display != null && npc.display.getHasHitbox() && npc.width > 1.0E-5f && !npc.isKilled() && npc.deathTime <= 0;
    }
    private static NpcHitboxSize baseSize(EntityNPCInterface npc) {
        if (!active(npc)) return new NpcHitboxSize(npc.width, npc.height, npc.width);
        Settings settings = get(npc.display);
        float scale = npc.display.getSize() / 5f;
        return new NpcHitboxSize(settings.width == 0 ? npc.width : settings.width * scale,
                settings.height == 0 ? npc.height : settings.height * scale,
                settings.length == 0 ? npc.width : settings.length * scale);
    }

    /** Called once after the concrete NPC/model addon has computed its native size. */
    public static void refresh(EntityNPCInterface npc) {
        HitboxState state = DIMENSIONS.computeIfAbsent(npc, key -> new HitboxState());
        NpcHitboxSize previous = state.effective;
        NpcHitboxSize size = baseSize(npc);
        NpcHitboxDimensions base = new NpcHitboxDimensions(size.x(), size.y(), size.z());
        state.effective = size;
        state.dimensions = base;
        state.resolving = true;
        NpcHitboxDimensions resolved = base;
        try {
            if (active(npc)) for (ModifierEntry entry : new ArrayList<>(MODIFIERS)) {
                NpcHitboxDimensions result = entry.modifier.modify(npc, size, base);
                if (result != null) resolved = result;
            }
        } finally { state.resolving = false; }
        AxisAlignedBB local = Objects.requireNonNull(resolved.makeBoundingBox(0, 0, 0), "modifier bounding box");
        if (!Double.isFinite(local.minX) || !Double.isFinite(local.minY) || !Double.isFinite(local.minZ)
                || !Double.isFinite(local.maxX) || !Double.isFinite(local.maxY) || !Double.isFinite(local.maxZ))
            throw new IllegalArgumentException("Hitbox modifier returned a non-finite bounding box");
        int mode = mode(npc.display);
        if (!size.equals(previous) || !local.equals(state.localBox) || mode != state.mode) state.revision++;
        state.dimensions = resolved;
        state.localBox = local;
        state.mode = mode;
        state.refreshing = false;
        npc.width = (float) Math.max(local.maxX - local.minX, local.maxZ - local.minZ);
        npc.height = (float) (local.maxY - local.minY);
        double radius = Math.max(Math.max(Math.abs(local.minX), Math.abs(local.maxX)), Math.max(Math.abs(local.minZ), Math.abs(local.maxZ)));
        if (radius > World.MAX_ENTITY_RADIUS) World.MAX_ENTITY_RADIUS = radius;
        npc.setEntityBoundingBox(resolved.makeBoundingBox(npc.posX, npc.posY, npc.posZ));
    }

    /** Keep the incoming center/bottom, including movement before posX/posY are updated. */
    public static AxisAlignedBB apply(EntityNPCInterface npc, AxisAlignedBB box) {
        return apply(npc, box, false);
    }

    /** setPosition supplies an untransformed native box; move supplies an already transformed box. */
    public static AxisAlignedBB apply(EntityNPCInterface npc, AxisAlignedBB box, boolean positioning) {
        HitboxState state = DIMENSIONS.get(npc);
        if (state == null || state.refreshing || !active(npc)) return box;
        if (positioning) return state.dimensions.makeBoundingBox(npc.posX, npc.posY, npc.posZ);
        AxisAlignedBB local = state.localBox;
        return state.dimensions.makeBoundingBox((box.minX + box.maxX - local.minX - local.maxX) / 2,
                box.minY - local.minY, (box.minZ + box.maxZ - local.minZ - local.maxZ) / 2);
    }

    /** Restore the local foot anchor, rather than the world-space bottom center, after native movement. */
    public static boolean resetPosition(EntityNPCInterface npc) {
        HitboxState state = DIMENSIONS.get(npc);
        if (state == null || state.refreshing || !active(npc)) return false;
        AxisAlignedBB box = npc.getEntityBoundingBox(), local = state.localBox;
        npc.posX = (box.minX + box.maxX - local.minX - local.maxX) / 2;
        npc.posY = box.minY - local.minY;
        npc.posZ = (box.minZ + box.maxZ - local.minZ - local.maxZ) / 2;
        return true;
    }
}
