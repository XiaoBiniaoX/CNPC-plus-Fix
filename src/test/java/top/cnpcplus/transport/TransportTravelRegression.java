package top.cnpcplus.transport;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.objectweb.asm.*;
import org.objectweb.asm.commons.*;
import org.objectweb.asm.tree.*;

/** Executes native CNPC transport and the paid travel branch; world/network/payment boundaries are substitutes. */
public final class TransportTravelRegression {
    public static final class Player {
        public Object level() { return WORLD; }
        public Object getInventory() { return this; }
        public void sendSystemMessage(Component message) { messages++; }
    }
    public static final class Npc {
        public Object wrappedNPC;
        public boolean isAlive() { return alive; }
        public Object level() { return WORLD; }
        public double distanceToSqr(Player player) { return distance; }
    }
    public static class BaseRole { public Npc npc = new Npc(); }
    public static final class Location {
        public int id;
        public BlockPos pos;
        public ResourceKey<Level> dimension;
        public boolean isDefault() { return defaultPoint; }
    }
    public static final class TransportData { public HashSet<Integer> transports = new HashSet<>(); }
    public static final class Data {
        public TransportData transportData = new TransportData();
        public static Data get(Player player) { return DATA; }
    }
    public static final class Controller {
        public static Controller getInstance() { return CONTROLLER; }
        public Location getTransport(String name) { return targetExists ? TARGET : null; }
    }
    public static final class UseEvent {
        public UseEvent(Player player, Object npc, Location target) { eventTarget = target; }
    }
    public static final class Hooks {
        public static boolean onNPCRole(Npc npc, UseEvent event) { events++; return cancel; }
    }
    public static final class Teleport {
        public static void teleportPlayer(Player player, double x, double y, double z, ResourceKey<Level> dimension) {
            coordinates = new double[]{x, y, z}; actualDimension = dimension; teleports++;
        }
    }
    public static final class Fare {
        public static CompoundTag of(Location location) { return FARE; }
        public static List<Object> items(CompoundTag tag) { return List.of(); }
        public static boolean pay(Object inventory, List<?> costs, boolean consume) {
            if (consume && affordable) payments++;
            return affordable;
        }
    }
    private static final Object WORLD = new Object();
    private static final Data DATA = new Data();
    private static final Controller CONTROLLER = new Controller();
    private static final Location TARGET = new Location(), SOURCE = new Location();
    private static final CompoundTag FARE = new CompoundTag();
    private static boolean cancel, affordable = true, defaultPoint, targetExists = true, alive = true;
    private static double distance;
    private static int events, teleports, payments, messages;
    private static double[] coordinates;
    private static ResourceKey<Level> actualDimension;
    private static Location eventTarget;

    public static void main(String[] args) throws Exception {
        net.minecraft.SharedConstants.tryDetectVersion();
        try { net.minecraft.server.Bootstrap.bootStrap(); }
        catch (ExceptionInInitializerError unavailable) {
            Throwable cause = unavailable;
            while (cause.getCause() != null) cause = cause.getCause();
            if (!(cause instanceof NoSuchMethodException) || !"net.minecraftforge.network.NetworkEvent.<init>()".equals(cause.getMessage())) throw unavailable;
        }
        Map<String, String> names = new HashMap<>();
        for (String line : Files.readAllLines(Path.of("build/createMcpToSrg/output.tsrg"))) {
            if (!line.startsWith("\t") || line.startsWith("\t\t")) continue;
            String[] parts = line.trim().split(" +");
            if (parts.length >= 2) names.put(parts[parts.length - 1], parts[0]);
        }
        Map<String, String> types = new HashMap<>();
        types.put("net/minecraft/server/level/ServerPlayer", Type.getInternalName(Player.class));
        types.put("net/minecraft/world/entity/player/Player", Type.getInternalName(Player.class));
        types.put("net/minecraft/world/entity/Entity", Type.getInternalName(Player.class));
        types.put("net/minecraft/world/entity/player/Inventory", "java/lang/Object");
        types.put("net/minecraft/world/level/Level", "java/lang/Object");
        types.put("noppes/npcs/entity/EntityNPCInterface", Type.getInternalName(Npc.class));
        types.put("noppes/npcs/api/entity/ICustomNpc", "java/lang/Object");
        types.put("noppes/npcs/roles/RoleInterface", Type.getInternalName(BaseRole.class));
        types.put("noppes/npcs/controllers/TransportController", Type.getInternalName(Controller.class));
        types.put("noppes/npcs/controllers/data/TransportLocation", Type.getInternalName(Location.class));
        types.put("noppes/npcs/api/entity/data/role/IRoleTransporter$ITransportLocation", Type.getInternalName(Location.class));
        types.put("noppes/npcs/controllers/data/PlayerData", Type.getInternalName(Data.class));
        types.put("noppes/npcs/controllers/data/PlayerTransportData", Type.getInternalName(TransportData.class));
        types.put("noppes/npcs/api/event/RoleEvent$TransporterUseEvent", Type.getInternalName(UseEvent.class));
        types.put("noppes/npcs/api/event/RoleEvent", Type.getInternalName(UseEvent.class));
        types.put("noppes/npcs/EventHooks", Type.getInternalName(Hooks.class));
        types.put("noppes/npcs/packets/server/SPacketDimensionTeleport", Type.getInternalName(Teleport.class));
        types.put("top/cnpcplus/transport/TransportFare", Type.getInternalName(Fare.class));
        Class<?> nativeRole = replay("noppes/npcs/roles/RoleTransporter", "transport", "NativeTransportReplay", types, names);
        Object role = nativeRole.getConstructor().newInstance();
        Method nativeTravel = nativeRole.getMethod("transport", Player.class, String.class);
        Class<?> paid = replay("top/cnpcplus/transport/network/PacketTransportTravel", "travel", "PaidTransportReplay", types, names);
        Method paidTravel = paid.getDeclaredMethod("travel", Player.class, Npc.class, Location.class, Location.class, CompoundTag.class);
        paidTravel.setAccessible(true);
        Player player = new Player(); Npc npc = new Npc();
        TARGET.id = 31; SOURCE.id = 30; DATA.transportData.transports.add(TARGET.id); FARE.putBoolean("Enabled", true);
        for (var dimension : List.of(Level.OVERWORLD, ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,
                new net.minecraft.resources.ResourceLocation("oldpack", "underground")))) {
            TARGET.dimension = dimension;
            // Unsupported/blocked stored heights must reach the native helper without consulting terrain or entities.
            for (BlockPos position : List.of(new BlockPos(-129, -32, 803), new BlockPos(12, 82, -4), new BlockPos(0, 210, 0))) {
                TARGET.pos = position;
                for (boolean usePaid : new boolean[]{false, true}) {
                    reset();
                    if (usePaid) paidTravel.invoke(null, player, npc, SOURCE, TARGET, FARE.copy());
                    else nativeTravel.invoke(role, player, "legacy");
                    check(teleports == 1 && events == 1 && eventTarget == TARGET, "stored point did not reach native teleport/event");
                    check(Arrays.equals(coordinates, new double[]{position.getX(), position.getY(), position.getZ()})
                            && actualDimension == dimension, "stored coordinates/dimension replaced");
                    check(payments == (usePaid ? 1 : 0), "paid/free semantics changed");
                    check(TARGET.pos.equals(position), "travel mutated stored coordinates");
                }
            }
        }
        for (boolean usePaid : new boolean[]{false, true}) {
            reset(); cancel = true;
            if (usePaid) paidTravel.invoke(null, player, npc, SOURCE, TARGET, FARE.copy()); else nativeTravel.invoke(role, player, "legacy");
            check(teleports == 0 && payments == 0 && events == 1, "script cancellation ignored or charged"); cancel = false;
            reset(); DATA.transportData.transports.clear();
            if (usePaid) paidTravel.invoke(null, player, npc, SOURCE, TARGET, FARE.copy()); else nativeTravel.invoke(role, player, "legacy");
            check(teleports == 0 && payments == 0 && events == 0, "locked point bypassed");
            defaultPoint = true;
            if (usePaid) paidTravel.invoke(null, player, npc, SOURCE, TARGET, FARE.copy()); else nativeTravel.invoke(role, player, "legacy");
            check(teleports == 1, "native default point requires unlock"); defaultPoint = false; DATA.transportData.transports.add(TARGET.id);
        }
        reset(); affordable = false; paidTravel.invoke(null, player, npc, SOURCE, TARGET, FARE.copy());
        check(teleports == 0 && events == 0 && messages == 1, "insufficient fare accepted"); affordable = true;
        reset(); paidTravel.invoke(null, player, npc, SOURCE, TARGET, new CompoundTag());
        check(teleports == 0 && payments == 0 && messages == 1, "unconfirmed fare accepted");
        reset(); distance = 65; paidTravel.invoke(null, player, npc, SOURCE, TARGET, FARE.copy());
        check(teleports == 0 && payments == 0, "remote fare request accepted"); distance = 0;
        System.out.println("TRANSPORT_TRAVEL_REGRESSION=PASS native/paid stored coordinates, custom dimensions, unlock/default, script cancellation and fare gates");
        System.out.println("HEADLESS_ONLY: executes native travel and production paid branch with world/network/payment substitutes; no game teleport");
    }

    private static Class<?> replay(String source, String method, String name, Map<String, String> types, Map<String, String> names) throws Exception {
        ClassNode node = new ClassNode();
        try (var input = TransportTravelRegression.class.getResourceAsStream("/" + source + ".class")) { new ClassReader(input).accept(node, 0); }
        node.methods.removeIf(m -> !m.name.equals(method)); node.fields.clear(); node.interfaces.clear(); node.recordComponents = null;
        node.innerClasses.clear(); node.nestHostClass = null; node.nestMembers = null;
        node.access = Opcodes.ACC_PUBLIC; node.superName = method.equals("transport") ? Type.getInternalName(BaseRole.class) : "java/lang/Object";
        MethodNode constructor = new MethodNode(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        constructor.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        constructor.instructions.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, node.superName, "<init>", "()V", false));
        constructor.instructions.add(new InsnNode(Opcodes.RETURN)); node.methods.add(constructor);
        Map<String, String> mapping = new HashMap<>(types); mapping.put(source, name);
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(new ClassRemapper(writer, new Remapper() {
            @Override public String map(String type) { return mapping.getOrDefault(type, type); }
            @Override public String mapMethodName(String owner, String member, String desc) {
                return owner.startsWith("net/minecraft/") ? names.getOrDefault(member, member) : member;
            }
        }));
        byte[] bytes = writer.toByteArray();
        return new ClassLoader() { Class<?> load() { return defineClass(name, bytes, 0, bytes.length); } }.load();
    }
    private static void reset() { events = teleports = payments = messages = 0; coordinates = null; }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
