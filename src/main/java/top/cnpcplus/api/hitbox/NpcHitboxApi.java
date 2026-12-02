package top.cnpcplus.api.hitbox;

import java.util.Objects;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Pose;
import noppes.npcs.entity.EntityNPCInterface;
import top.cnpcplus.data.NpcHitboxStore;

/** Public Java extension for NPC collision geometry. Entity queries require the entity thread. @since 4.2.0 */
public final class NpcHitboxApi {
    private NpcHitboxApi() {}

    /** Process-local registration handle. Closing it unregisters only this modifier and is idempotent. */
    @FunctionalInterface
    public interface Registration extends AutoCloseable { @Override void close(); }

    /** Read-only base-size query; does not run addon modifiers, refresh the entity or move its box. */
    public static NpcHitboxSize getEffectiveHitboxSize(EntityNPCInterface npc, Pose pose) {
        return NpcHitboxStore.effectiveSize(Objects.requireNonNull(npc, "npc"), Objects.requireNonNull(pose, "pose"));
    }

    /**
     * Register on both physical sides before entities load. Duplicate IDs are rejected.
     * Runs by ascending priority, then lexicographic namespaced ID; the last non-null result wins.
     * Every modifier receives the same unmodified base dimensions, never the previous modifier's result.
     */
    public static Registration registerFinalDimensionsModifier(ResourceLocation id, int priority, NpcFinalDimensionsModifier modifier) {
        return NpcHitboxStore.registerModifier(Objects.requireNonNull(id, "id"), priority, Objects.requireNonNull(modifier, "modifier"));
    }

    /**
     * Reconcile current-pose geometry and return its process-local monotonic revision (initially zero).
     * Observes model, pose, display, NBT and addon shape changes; equal geometry does not increment it.
     * Does not refresh dimensions or move the entity. Capture this number on the entity thread for workers.
     */
    public static long getHitboxRevision(EntityNPCInterface npc) {
        return NpcHitboxStore.revision(Objects.requireNonNull(npc, "npc"));
    }
}
