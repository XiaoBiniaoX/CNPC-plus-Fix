package top.cnpcplus.api.hitbox;

import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import noppes.npcs.entity.EntityNPCInterface;

/** Runs on the entity thread. Return null to leave the preceding result unchanged. @since 4.2.0 */
@FunctionalInterface
public interface NpcFinalDimensionsModifier {
    /**
     * Both size arguments are the stable CNPCplus base, before all addon modifiers.
     * Do not call npc.getDimensions from here; use these arguments for dimensions.
     */
    NpcHitboxShape modify(EntityNPCInterface npc, Pose pose, NpcHitboxSize effectiveSize, EntityDimensions resolvedDimensions);
}
