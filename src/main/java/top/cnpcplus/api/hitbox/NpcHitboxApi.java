package top.cnpcplus.api.hitbox;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import com.google.common.collect.MapMaker;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.AABB;
import noppes.npcs.entity.EntityNPCInterface;
import top.cnpcplus.data.NpcHitboxStore;

/** Common-side hitbox API, added in the current 4.2.0 beta. Queries/callbacks run on the entity's main thread. */
public final class NpcHitboxApi {
    private record Modifier(ResourceLocation id, int priority, NpcFinalDimensionsModifier callback) {}
    private record Shape(NpcHitboxSize size, float width, float height, AABB bounds) {}
    private static final class State {
        boolean querying, modifying;
        Shape shape;
        long revision;
    }
    private static volatile List<Modifier> modifiers = List.of();
    // Entity equality uses its numeric ID; integrated client/server copies must stay independent.
    private static final Map<EntityNPCInterface, State> states = new MapMaker().weakKeys().makeMap();
    private NpcHitboxApi() {}

    @FunctionalInterface public interface Registration extends AutoCloseable {
        @Override void close();
    }

    /** Read-only local XYZ after model/display/hitbox settings, before any registered modifier. */
    public static NpcHitboxSize getEffectiveHitboxSize(EntityNPCInterface npc, Pose pose) {
        Objects.requireNonNull(pose);
        State state = states.computeIfAbsent(Objects.requireNonNull(npc), key -> new State());
        boolean previous = state.querying;
        state.querying = true;
        try { return sizeOf(npc.getDimensions(pose)); }
        finally { state.querying = previous; }
    }

    /** Observes current inputs immediately; unchanged effective dimensions/shape keep the same revision. */
    public static long getHitboxRevision(EntityNPCInterface npc) {
        Objects.requireNonNull(npc).getDimensions(npc.getPose());
        State state = states.get(npc);
        return state == null ? 0 : state.revision;
    }

    /** Ascending priority, then ID; the last result wins. Every callback receives the same stable base. */
    public static synchronized Registration registerFinalDimensionsModifier(ResourceLocation id, int priority, NpcFinalDimensionsModifier modifier) {
        Objects.requireNonNull(id); Objects.requireNonNull(modifier);
        if (modifiers.stream().anyMatch(entry -> entry.id.equals(id))) throw new IllegalStateException("Duplicate hitbox modifier: " + id);
        Modifier entry = new Modifier(id, priority, modifier);
        var next = new ArrayList<>(modifiers); next.add(entry);
        next.sort(Comparator.comparingInt(Modifier::priority).thenComparing(value -> value.id.toString()));
        modifiers = List.copyOf(next);
        return () -> {
            synchronized (NpcHitboxApi.class) {
                var remaining = new ArrayList<>(modifiers); remaining.removeIf(value -> value == entry);
                modifiers = List.copyOf(remaining);
            }
        };
    }

    /** Internal final-return hook. Do not call from addons; use the query or modifier above. */
    public static EntityDimensions resolveDimensions(EntityNPCInterface npc, Pose pose, EntityDimensions nativeSize) {
        EntityDimensions base = NpcHitboxStore.apply(npc, nativeSize);
        if (npc.display == null) return base; // Entity constructor runs before NPC data exists.
        State state = states.computeIfAbsent(npc, key -> new State());
        if (state.querying || state.modifying) return base;
        NpcHitboxSize size = sizeOf(base);
        EntityDimensions result = base;
        state.modifying = true;
        try {
            for (Modifier modifier : modifiers) result = Objects.requireNonNull(
                    modifier.callback.modify(npc, pose, size, base), "Hitbox modifier returned null: " + modifier.id);
        } finally { state.modifying = false; }
        AABB bounds = result.makeBoundingBox(0, 0, 0);
        if (pose == npc.getPose()) {
            Shape shape = new Shape(size, result.width, result.height, bounds);
            if (!shape.equals(state.shape)) { state.shape = shape; state.revision++; }
        }
        double radius = Math.max(Math.max(Math.abs(bounds.minX), Math.abs(bounds.maxX)), Math.max(Math.abs(bounds.minZ), Math.abs(bounds.maxZ)));
        if (npc.level() != null && radius > npc.level().getMaxEntityRadius()) npc.level().increaseMaxEntityRadius(radius);
        return result;
    }

    private static NpcHitboxSize sizeOf(EntityDimensions dimensions) {
        AABB bounds = dimensions.makeBoundingBox(0, 0, 0);
        return new NpcHitboxSize(bounds.getXsize(), bounds.getYsize(), bounds.getZsize());
    }
}
