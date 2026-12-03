package bin.cnpcplus.api.hitbox;

import net.minecraft.util.math.AxisAlignedBB;

/**
 * Java 8 / Minecraft 1.12.2 equivalent of a dimensions descriptor. Since 4.2.0.
 * Subclasses must be immutable. makeBoundingBox is a pure translation of the
 * same local shape: x/y/z is the entity's local foot anchor, not the box minimum
 * or world-space bottom center. Orientation and gravity belong to the addon.
 */
public class NpcHitboxDimensions {
    private final NpcHitboxSize size;

    public NpcHitboxDimensions(double x, double y, double z) { size = new NpcHitboxSize(x, y, z); }
    public final NpcHitboxSize size() { return size; }

    public AxisAlignedBB makeBoundingBox(double x, double y, double z) {
        return new AxisAlignedBB(x - size.x() / 2, y, z - size.z() / 2,
                x + size.x() / 2, y + size.y(), z + size.z() / 2);
    }
}
