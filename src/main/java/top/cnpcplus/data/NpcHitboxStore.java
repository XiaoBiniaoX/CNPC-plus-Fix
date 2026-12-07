package top.cnpcplus.data;

import java.util.Map;
import java.util.List;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.AABB;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.entity.data.DataDisplay;
import top.cnpcplus.api.hitbox.NpcFinalDimensionsModifier;
import top.cnpcplus.api.hitbox.NpcHitboxApi.Registration;
import top.cnpcplus.api.hitbox.NpcHitboxShape;
import top.cnpcplus.api.hitbox.NpcHitboxSize;

/** Explicit block dimensions at Size=5; zero preserves the native/Gecko axis. */
public final class NpcHitboxStore {
    public static final String KEY = "CNPCPlusHitbox";
    public static final float MAX = 100;
    public static final Settings AUTO = new Settings(0, 0, 0);
    private static final Map<DataDisplay, Settings> VALUES = new WeakHashMap<>();
    private static final Map<EntityNPCInterface, State> STATES = new WeakHashMap<>();
    private static volatile List<Modifier> modifiers = List.of();
    private record Modifier(ResourceLocation id, int priority, NpcFinalDimensionsModifier callback) {}
    private record Base(NpcHitboxSize size, NpcHitboxShape shape) {}
    private static final class State {
        int depth, baseQueries;
        Base queried, active;
        Pose activePose;
        NpcHitboxShape resolved;
        NpcHitboxSize revisionSize;
        AABB revisionBox;
        float revisionWidth, revisionHeight;
        long revision;
    }
    private NpcHitboxStore() {}

    public record Settings(float length, float width, float height, float shadowScale) {
        public Settings(float length, float width, float height) { this(length, width, height, 1); }
        public Settings {
            length = clean(length);
            width = clean(width);
            height = clean(height);
            shadowScale = Float.isFinite(shadowScale) ? Math.max(0, Math.min(1, shadowScale)) : 1;
        }
        public static Settings read(CompoundTag tag) {
            CompoundTag box = tag.getCompound(KEY);
            return new Settings(box.getFloat("Length"), box.getFloat("Width"), box.getFloat("Height"),
                    box.contains("ShadowScale", 99) ? box.getFloat("ShadowScale") : 1);
        }
        public void write(CompoundTag tag) {
            if (equals(AUTO)) { tag.remove(KEY); return; }
            CompoundTag box = new CompoundTag();
            box.putFloat("Length", length);
            box.putFloat("Width", width);
            box.putFloat("Height", height);
            box.putFloat("ShadowScale", shadowScale);
            tag.put(KEY, box);
        }
    }
    private static float clean(float value) { return Float.isFinite(value) ? Math.max(0, Math.min(MAX, value)) : 0; }
    public static synchronized Settings get(DataDisplay display) { return VALUES.getOrDefault(display, AUTO); }
    public static synchronized void put(DataDisplay display, Settings settings) {
        if (settings == null || settings.equals(AUTO)) VALUES.remove(display);
        else VALUES.put(display, settings);
    }
    public static void read(DataDisplay display, CompoundTag tag) { put(display, Settings.read(tag)); }
    public static void write(DataDisplay display, CompoundTag tag) { get(display).write(tag); }

    private static synchronized State state(EntityNPCInterface npc) { return STATES.computeIfAbsent(npc, ignored -> new State()); }

    public static synchronized Registration registerModifier(ResourceLocation id, int priority, NpcFinalDimensionsModifier callback) {
        if (modifiers.stream().anyMatch(entry -> entry.id.equals(id))) throw new IllegalArgumentException("Duplicate hitbox modifier: " + id);
        Modifier entry = new Modifier(id, priority, callback);
        var updated = new ArrayList<>(modifiers);
        updated.add(entry);
        updated.sort(Comparator.comparingInt(Modifier::priority).thenComparing(value -> value.id.toString()));
        modifiers = List.copyOf(updated);
        return () -> {
            synchronized (NpcHitboxStore.class) { modifiers = modifiers.stream().filter(value -> value != entry).toList(); }
        };
    }

    /** Wrap parent/subclass calls, including returns cancelled by earlier dimension mixins. */
    public static EntityDimensions resolve(EntityNPCInterface npc, Pose pose, Supplier<EntityDimensions> original) {
        State state = state(npc);
        EntityDimensions nativeSize;
        state.depth++;
        try { nativeSize = original.get(); }
        finally { state.depth--; }
        if (state.depth != 0) return nativeSize;
        Base base = base(npc, nativeSize);
        if (state.baseQueries > 0) {
            state.queried = base;
            return base.shape.dimensions();
        }
        // Nested queries see the base; a modifier's result is never fed back into the pipeline.
        if (state.active != null) return base.shape.dimensions();
        NpcHitboxShape result = base.shape;
        state.active = base;
        state.activePose = pose;
        try {
            // Explicitly disabled hitboxes must not be restored by a model addon.
            for (Modifier modifier : npc.display != null && npc.display.getHitboxState() == 1 ? List.<Modifier>of() : modifiers) {
                var next = modifier.callback.modify(npc, pose, base.size, base.shape.dimensions());
                if (next != null) result = next;
            }
        } finally {
            state.active = null;
            state.activePose = null;
        }
        state.resolved = result;
        if (pose == npc.getPose()) {
            float width = result.dimensions().width(), height = result.dimensions().height();
            if (state.revisionSize != null && (!base.size.equals(state.revisionSize)
                    || !result.localBounds().equals(state.revisionBox) || width != state.revisionWidth || height != state.revisionHeight)) state.revision++;
            state.revisionSize = base.size;
            state.revisionBox = result.localBounds();
            state.revisionWidth = width;
            state.revisionHeight = height;
        }
        return result.dimensions();
    }

    private static Base base(EntityNPCInterface npc, EntityDimensions nativeSize) {
        // Some CNPC entity models return their dimensions before checking the outer NPC's display.
        if (npc.display != null && npc.display.getHitboxState() == 1) {
            nativeSize = EntityDimensions.scalable(1.0E-5F, nativeSize.height());
        }
        Settings settings = get(npc.display);
        if (npc.display == null || npc.display.getHitboxState() == 1 || nativeSize.width() <= 1.0E-5F
                || settings.length == 0 && settings.width == 0 && settings.height == 0) {
            return new Base(new NpcHitboxSize(nativeSize.width(), nativeSize.height(), nativeSize.width()),
                    new NpcHitboxShape(nativeSize, nativeSize.makeBoundingBox(0, 0, 0)));
        }
        float modelSize = npc.display.getSize();
        float scale = Float.isFinite(modelSize) && modelSize > 0 ? modelSize / 5 : 1;
        float x = settings.width == 0 ? nativeSize.width() : settings.width * scale;
        float z = settings.length == 0 ? nativeSize.width() : settings.length * scale;
        float height = settings.height == 0 ? nativeSize.height() : settings.height * scale;
        float width = Math.max(x, z);
        float vertical = nativeSize.height() > 0 ? height / nativeSize.height() : 1;
        EntityDimensions dimensions = new EntityDimensions(width, height, nativeSize.eyeHeight() * vertical,
                nativeSize.attachments().scale(width / nativeSize.width(), vertical, width / nativeSize.width()), nativeSize.fixed());
        return new Base(new NpcHitboxSize(x, height, z),
                new NpcHitboxShape(dimensions, new AABB(-x / 2D, 0, -z / 2D, x / 2D, height, z / 2D)));
    }

    private static Base queryBase(EntityNPCInterface npc, Pose pose) {
        State state = state(npc);
        if (state.active != null && state.activePose == pose) return state.active;
        state.baseQueries++;
        try {
            npc.getDimensions(pose);
            return state.queried;
        } finally { state.baseQueries--; }
    }

    public static NpcHitboxSize effectiveSize(EntityNPCInterface npc, Pose pose) { return queryBase(npc, pose).size; }

    public static long revision(EntityNPCInterface npc) {
        npc.getDimensions(npc.getPose());
        return state(npc).revision;
    }

    /** Use the final shape directly; no later rectangular ratios may alter addon boxes. */
    public static AABB makeBoundingBox(EntityNPCInterface npc, Pose pose, double x, double y, double z) {
        State state = state(npc);
        if (state.active != null) return queryBase(npc, pose).shape.makeBoundingBox(x, y, z);
        npc.getDimensions(pose);
        return state.resolved.makeBoundingBox(x, y, z);
    }
}
