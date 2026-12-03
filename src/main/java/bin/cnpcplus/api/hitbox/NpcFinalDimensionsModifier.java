package bin.cnpcplus.api.hitbox;

import noppes.npcs.entity.EntityNPCInterface;

/** Main/entity thread only; return null to abstain. Never refresh the NPC here. */
@FunctionalInterface
public interface NpcFinalDimensionsModifier {
    /** Both size arguments are stable, before any addon transformation. */
    NpcHitboxDimensions modify(EntityNPCInterface npc, NpcHitboxSize effectiveSize,
            NpcHitboxDimensions resolvedDimensions);
}
