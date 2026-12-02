package top.cnpcplus.api.hitbox;

import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import noppes.npcs.entity.EntityNPCInterface;

/** Each callback receives the unmodified CNPCplus base, even when several modifiers are registered. */
@FunctionalInterface
public interface NpcFinalDimensionsModifier {
    EntityDimensions modify(EntityNPCInterface npc, Pose pose, NpcHitboxSize effectiveSize, EntityDimensions resolvedDimensions);
}
