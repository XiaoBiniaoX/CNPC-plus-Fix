package top.cnpcplus.api.hitbox;

import java.util.Objects;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.phys.AABB;

/**
 * Final dimensions and an immutable box relative to the entity's local foot anchor.
 * EntityDimensions is a final record in 1.21.1; this value supplies its extensible box equivalent.
 * @since 4.2.0
 */
public record NpcHitboxShape(EntityDimensions dimensions, AABB localBounds) {
    public NpcHitboxShape {
        Objects.requireNonNull(dimensions, "dimensions");
        Objects.requireNonNull(localBounds, "localBounds");
    }

    /** Translate the box to a world foot anchor; no centering, rotation or floor adjustment is added. */
    public AABB makeBoundingBox(double x, double y, double z) { return localBounds.move(x, y, z); }
}
