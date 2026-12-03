package bin.cnpcplus.api.hitbox;

/** Immutable local X width, Y height and Z depth, in blocks. Since CNPCplus 4.2.0. */
public final class NpcHitboxSize {
    private final double x, y, z;

    public NpcHitboxSize(double x, double y, double z) {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z) || x < 0 || y < 0 || z < 0)
            throw new IllegalArgumentException("Hitbox dimensions must be finite and nonnegative");
        this.x = x; this.y = y; this.z = z;
    }

    public double x() { return x; }
    public double y() { return y; }
    public double z() { return z; }

    @Override public boolean equals(Object other) {
        if (!(other instanceof NpcHitboxSize)) return false;
        NpcHitboxSize size = (NpcHitboxSize) other;
        return Double.compare(x, size.x) == 0 && Double.compare(y, size.y) == 0 && Double.compare(z, size.z) == 0;
    }
    @Override public int hashCode() { return java.util.Objects.hash(x, y, z); }
    @Override public String toString() { return "NpcHitboxSize[" + x + ", " + y + ", " + z + "]"; }
}
