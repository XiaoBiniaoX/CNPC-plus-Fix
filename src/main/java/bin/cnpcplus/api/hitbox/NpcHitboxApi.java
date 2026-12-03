package bin.cnpcplus.api.hitbox;

import bin.cnpcplus.data.NpcHitboxStore;
import net.minecraft.util.ResourceLocation;
import noppes.npcs.entity.EntityNPCInterface;

/** Side-neutral hitbox API, version 1, introduced in CNPCplus 4.2.0. Main thread only. */
public final class NpcHitboxApi {
    private NpcHitboxApi() { }

    public interface Registration extends AutoCloseable {
        /** Idempotent; affects an existing NPC on its next refreshDimensions call. */
        @Override void close();
    }

    /** Current native pose/model/scale plus CNPCplus overrides, before addon rotation. Read-only. */
    public static NpcHitboxSize getEffectiveHitboxSize(EntityNPCInterface npc) { return NpcHitboxStore.effectiveSize(npc); }

    /** Last resolved descriptor; nested queries inside a modifier return the stable base descriptor. */
    public static NpcHitboxDimensions getResolvedDimensions(EntityNPCInterface npc) { return NpcHitboxStore.dimensions(npc); }

    /** Zero before the first completed refresh; translation alone does not increment this value. */
    public static long getHitboxRevision(EntityNPCInterface npc) { return NpcHitboxStore.revision(npc); }

    /** Ascending priority, then ID string; the last non-null result wins. Every callback receives the base. */
    public static Registration registerFinalDimensionsModifier(ResourceLocation id, int priority, NpcFinalDimensionsModifier modifier) {
        return NpcHitboxStore.registerModifier(id, priority, modifier);
    }

    /** Recompute from native/model dimensions, including addon state changes. Do not call from a modifier. */
    public static void refreshDimensions(EntityNPCInterface npc) { npc.updateHitbox(); }
}
