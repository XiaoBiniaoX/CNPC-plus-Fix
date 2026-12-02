package top.cnpcplus;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.*;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.AABB;
import org.objectweb.asm.*;
import org.objectweb.asm.commons.*;
import top.cnpcplus.data.NpcHitboxStore;

/** Production API with only the NPC/world boundary substituted. No client or game startup. */
public final class HitboxApiRegression {
    public static final class Npc {
        @Override public int hashCode() { return 7; }
        @Override public boolean equals(Object other) { return other instanceof Npc; }
        public Object display = new Object();
        public Pose pose = Pose.STANDING;
        public EntityDimensions model = EntityDimensions.scalable(.6f, 1.8f);
        public NpcHitboxStore.Settings settings = new NpcHitboxStore.Settings(3, 2, 4);
        public float scale = 5;
        Function<Pose, EntityDimensions> resolver;
        public EntityDimensions getDimensions(Pose pose) { return resolver.apply(pose); }
        public Pose getPose() { return pose; }
        public World level() { return null; }
    }
    public static final class World {
        public double getMaxEntityRadius() { return 2; }
        public void increaseMaxEntityRadius(double value) { throw new AssertionError("read-only query changed world"); }
    }
    public static EntityDimensions apply(Npc npc, EntityDimensions size) { return npc.settings.dimensions(size, npc.scale); }

    private static final class DirectedDimensions extends EntityDimensions {
        final double x, y, z;
        final int direction;
        DirectedDimensions(double x, double y, double z, int direction) { super((float)Math.max(Math.max(x, y), z), (float)y, false); this.x = x; this.y = y; this.z = z; this.direction = direction; }
        @Override public AABB makeBoundingBox(double ax, double ay, double az) {
            return switch (direction) {
                case 0 -> new AABB(ax - x / 2, ay, az - z / 2, ax + x / 2, ay + y, az + z / 2);
                case 1 -> new AABB(ax - x / 2, ay - y, az - z / 2, ax + x / 2, ay, az + z / 2);
                case 2 -> new AABB(ax, ay - x / 2, az - z / 2, ax + y, ay + x / 2, az + z / 2);
                case 3 -> new AABB(ax - y, ay - x / 2, az - z / 2, ax, ay + x / 2, az + z / 2);
                case 4 -> new AABB(ax - x / 2, ay - z / 2, az, ax + x / 2, ay + z / 2, az + y);
                default -> new AABB(ax - x / 2, ay - z / 2, az - y, ax + x / 2, ay + z / 2, az);
            };
        }
    }

    public static void main(String[] args) throws Exception {
        String prefix = "top.cnpcplus.api.hitbox.";
        var names = Map.of("noppes/npcs/entity/EntityNPCInterface", Type.getInternalName(Npc.class),
                "noppes/npcs/entity/data/DataDisplay", "java/lang/Object", "net/minecraft/world/level/Level", Type.getInternalName(World.class),
                "top/cnpcplus/data/NpcHitboxStore", Type.getInternalName(HitboxApiRegression.class));
        ClassLoader loader = new ClassLoader(HitboxApiRegression.class.getClassLoader()) {
            @Override protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                if (name.startsWith("net.minecraft.client.") || name.startsWith("com.mojang.blaze3d.") || name.startsWith("org.lwjgl.")) throw new AssertionError("common API loaded client: " + name);
                if (!name.startsWith(prefix)) return super.loadClass(name, resolve);
                synchronized (getClassLoadingLock(name)) {
                    Class<?> type = findLoadedClass(name);
                    if (type == null) try (var input = getParent().getResourceAsStream(name.replace('.', '/') + ".class")) {
                        ClassWriter writer = new ClassWriter(0); new ClassReader(input).accept(new ClassRemapper(writer, new SimpleRemapper(names)), 0);
                        byte[] bytes = writer.toByteArray(); type = defineClass(name, bytes, 0, bytes.length);
                    } catch (java.io.IOException e) { throw new ClassNotFoundException(name, e); }
                    if (resolve) resolveClass(type); return type;
                }
            }
        };
        Class<?> api = loader.loadClass(prefix + "NpcHitboxApi"), modifier = loader.loadClass(prefix + "NpcFinalDimensionsModifier");
        Method resolve = api.getMethod("resolveDimensions", Npc.class, Pose.class, EntityDimensions.class);
        Method effective = api.getMethod("getEffectiveHitboxSize", Npc.class, Pose.class), revision = api.getMethod("getHitboxRevision", Npc.class);
        Method register = api.getMethod("registerFinalDimensionsModifier", ResourceLocation.class, int.class, modifier);
        Npc npc = new Npc(), other = new Npc();
        for (Npc entity : List.of(npc, other)) entity.resolver = pose -> (EntityDimensions)call(resolve, entity, pose, entity.model);
        Object size = effective.invoke(null, npc, Pose.STANDING);
        check(size.getClass().getMethod("x").invoke(size).equals(2.0) && size.getClass().getMethod("y").invoke(size).equals(4.0)
                && size.getClass().getMethod("z").invoke(size).equals(3.0), "local XYZ merged or reordered");
        long initial = (long)revision.invoke(null, npc);
        check(initial > 0 && (long)revision.invoke(null, npc) == initial, "unchanged queries grow revision");
        other.settings = NpcHitboxStore.AUTO;
        revision.invoke(null, other);
        check((long)revision.invoke(null, npc) == initial, "same-ID client/server entities share revision state");
        other.settings = new NpcHitboxStore.Settings(3, 2, 4);
        List<String> order = new ArrayList<>(); int[] direction = {0}; int[] renders = {0};
        Object low = Proxy.newProxyInstance(loader, new Class<?>[]{modifier}, (proxy, method, values) -> { order.add("a"); return values[3]; });
        Object high = Proxy.newProxyInstance(loader, new Class<?>[]{modifier}, (proxy, method, values) -> {
            order.add("z"); renders[0]++;
            EntityDimensions base = (EntityDimensions)values[3];
            check(base.makeBoundingBox(0, 0, 0).getXsize() == 2 * npc.scale / 5, "modifier received wrapped/rotated result");
            check(npc.getDimensions((Pose)values[1]).getClass() == base.getClass(), "nested dimensions query reapplied modifier");
            call(effective, npc, values[1]);
            AABB box = base.makeBoundingBox(0, 0, 0);
            return new DirectedDimensions(box.getXsize(), box.getYsize(), box.getZsize(), direction[0]);
        });
        AutoCloseable highHandle = (AutoCloseable)register.invoke(null, new ResourceLocation("test", "z"), 10, high);
        AutoCloseable lowHandle = (AutoCloseable)register.invoke(null, new ResourceLocation("test", "a"), 10, low);
        long beforeRotation = (long)revision.invoke(null, npc);
        check(order.equals(List.of("a", "z")) && renders[0] == 1, "priority/ID order or nested reentry changed");
        int beforeQuery = renders[0]; effective.invoke(null, npc, Pose.CROUCHING);
        check(renders[0] == beforeQuery && (long)revision.invoke(null, npc) == beforeRotation, "read-only query invoked modifiers or changed revision");
        for (int facing = 0; facing < 6; facing++) {
            direction[0] = facing;
            EntityDimensions dimensions = npc.getDimensions(Pose.STANDING);
            AABB expected = new DirectedDimensions(2, 4, 3, facing).makeBoundingBox(10, 20, 30);
            check(dimensions instanceof DirectedDimensions && dimensions.makeBoundingBox(10, 20, 30).equals(expected), "six-direction foot anchor " + facing);
            long changed = (long)revision.invoke(null, npc);
            check((facing == 0 || changed > beforeRotation) && (long)revision.invoke(null, npc) == changed, "shape revision unstable " + facing);
            beforeRotation = changed;
        }
        npc.scale = 10;
        check((long)revision.invoke(null, npc) > beforeRotation, "display scale did not invalidate revision");
        long scaled = (long)revision.invoke(null, npc);
        // Loading an identical NBT definition must not invalidate asynchronous work.
        var saved = new net.minecraft.nbt.CompoundTag(); npc.settings.write(saved); npc.settings = NpcHitboxStore.Settings.read(saved);
        check((long)revision.invoke(null, npc) == scaled, "identical NBT changed revision");
        npc.settings = new NpcHitboxStore.Settings(3, 2, 6);
        check((long)revision.invoke(null, npc) > scaled, "hitbox edit did not invalidate revision");
        highHandle.close(); highHandle.close(); lowHandle.close();
        check(!(npc.getDimensions(Pose.STANDING) instanceof DirectedDimensions), "unregistered modifier retained");
        long unregistered = (long)revision.invoke(null, npc);
        long otherRevision = (long)revision.invoke(null, other);
        check(otherRevision > 0 && (long)revision.invoke(null, npc) == unregistered, "per-NPC revisions contaminated");
        npc.settings = NpcHitboxStore.AUTO; npc.model = EntityDimensions.scalable(.8f, 2.2f);
        check((long)revision.invoke(null, npc) > unregistered, "model dimensions update missing");
        npc.pose = Pose.SWIMMING; npc.model = EntityDimensions.scalable(.8f, .5f);
        check((long)revision.invoke(null, npc) > unregistered, "pose dimensions update missing");
        System.out.println("HITBOX_API_REGRESSION=PASS (stable XYZ/base, nested queries, six directions/foot anchor, order/unregister, per-NPC revision, common side)");
    }

    private static Object call(Method method, Object... args) {
        try { return method.invoke(null, args); }
        catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
    }
    private static void check(boolean valid, String message) { if (!valid) throw new AssertionError(message); }
}
