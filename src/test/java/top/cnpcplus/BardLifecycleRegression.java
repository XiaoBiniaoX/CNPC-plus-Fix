package top.cnpcplus;

import java.util.*;
import net.minecraft.world.phys.AABB;
import org.objectweb.asm.*;
import org.objectweb.asm.commons.*;
import org.objectweb.asm.tree.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Executes the production stop predicate and pre-selection AI guard without Minecraft or OpenAL. */
public final class BardLifecycleRegression {
    public static class Entity {
        double x, y, z;
        public double getX() { return x; }
        public double getY() { return y; }
        public double getZ() { return z; }
    }
    public static class Player extends Entity {
        public double distanceToSqr(double a, double b, double c) { return (x-a)*(x-a)+(y-b)*(y-b)+(z-c)*(z-c); }
    }
    public static class World {
        public List<Player> getEntitiesOfClass(Class<?> type, AABB box) {
            Player p = Client.INSTANCE.player;
            return p != null && box.contains(p.x, p.y, p.z) ? List.of(p) : List.of();
        }
    }
    public static class Npc extends Entity {
        public Bard job;
        boolean removed, killed, dead, client = true;
        public boolean isRemoved() { return removed; }
        public boolean isKilled() { return removed || killed; } // CNPC's actual removal semantics.
        public boolean isDeadOrDying() { return dead; }
        public boolean isClientSide() { return client; }
        public World level() { return new World(); }
        public AABB getBoundingBox() { return new AABB(-.3, 0, -.3, .3, 1.8, .3); }
    }
    public static class Bard {
        public Npc npc = new Npc();
        public boolean isLooping, hasOffRange = true;
        public int maxRange = 64;
    }
    public static class Controller {
        public static Controller Instance;
        public Object playing = new Object();
        public Entity playingEntity;
        int stops;
        public void stopMusic() { playing = null; playingEntity = null; stops++; }
    }
    public static class Loop {
        static int calls;
        public static boolean tickLoop(Controller controller) { calls++; return false; }
    }
    public static class SoundGuard {
        static boolean selecting;
        public static boolean isSelectingSound() { return selecting; }
    }
    public static class Client {
        static final Client INSTANCE = new Client();
        public Player player = new Player();
        public static Client getInstance() { return INSTANCE; }
    }
    private static final String BASE = Type.getInternalName(BardLifecycleRegression.class);
    private static final String AI = "top/cnpcplus/mixin/MixinJobBardClient";
    private static final String GUARD = "top/cnpcplus/bard/BardRangeGuard";
    private static final String ENGINE = "top/cnpcplus/mixin/MixinSoundEngine";
    private static final Map<String, String> TYPES = Map.ofEntries(
            Map.entry(AI, "ReplayBardAi"), Map.entry(GUARD, "ReplayBardGuard"), Map.entry(ENGINE, "ReplayBardEngine"),
            Map.entry("top/cnpcplus/bard/BardLoopKeeper", BASE + "$Loop"),
            Map.entry("top/cnpcplus/bard/BardSoundGuard", BASE + "$SoundGuard"),
            Map.entry("noppes/npcs/roles/JobBard", BASE + "$Bard"),
            Map.entry("noppes/npcs/roles/JobInterface", BASE + "$Bard"),
            Map.entry("noppes/npcs/entity/EntityNPCInterface", BASE + "$Npc"),
            Map.entry("noppes/npcs/client/controllers/MusicController", BASE + "$Controller"),
            Map.entry("net/minecraft/world/entity/Entity", BASE + "$Entity"),
            Map.entry("net/minecraft/world/entity/player/Player", BASE + "$Player"),
            Map.entry("net/minecraft/client/player/LocalPlayer", BASE + "$Player"),
            Map.entry("net/minecraft/client/Minecraft", BASE + "$Client"),
            Map.entry("net/minecraft/world/level/Level", BASE + "$World"),
            Map.entry("net/minecraft/client/resources/sounds/SoundInstance", "java/lang/Object"));
    private static class Loader extends ClassLoader {
        Class<?> load(ClassNode node) {
            var output = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            node.accept(new ClassRemapper(output, new SimpleRemapper(TYPES)));
            byte[] bytes = output.toByteArray();
            return defineClass(TYPES.get(node.name).replace('/', '.'), bytes, 0, bytes.length);
        }
    }
    public static void main(String[] args) throws Exception {
        var loader = new Loader();
        var stop = loader.load(read(GUARD)).getMethod("shouldStop", Controller.class);
        Bard bard = new Bard(); bard.npc.job = bard;
        Controller controller = new Controller(); controller.playingEntity = bard.npc;
        Player player = Client.INSTANCE.player;
        for (boolean looping : new boolean[]{false, true}) for (boolean offRange : new boolean[]{false, true}) {
            bard.isLooping = looping; bard.hasOffRange = offRange;
            for (boolean removed : new boolean[]{false, true}) for (double distance : new double[]{0, 40, 100, 1200}) {
                bard.npc.removed = removed; player.x = distance;
                boolean expected = removed && distance <= 32 || offRange && distance > 64.3;
                check((boolean)stop.invoke(null, controller) == expected, "range/removal/loop option mismatch");
                bard.npc.dead = true;
                check((boolean)stop.invoke(null, controller), "health-zero bard kept playing");
                bard.npc.dead = false;
                if (!removed) {
                    bard.npc.killed = true;
                    check((boolean)stop.invoke(null, controller), "CNPC corpse kept playing");
                    bard.npc.killed = false;
                }
            }
        }
        controller.playingEntity = new Entity();
        check(!(boolean)stop.invoke(null, controller), "non-NPC music affected");
        controller.playingEntity = bard.npc; controller.playing = null;
        check(!(boolean)stop.invoke(null, controller), "empty playback affected");

        ClassNode ai = read(AI);
        ai.superName = "noppes/npcs/roles/JobInterface";
        ai.methods.removeIf(m -> !List.of("<init>", "cnpcplus$bardAiStep").contains(m.name));
        for (var method : ai.methods) {
            if (method.name.equals("<init>")) {
                for (var insn : method.instructions) if (insn instanceof MethodInsnNode call && call.name.equals("<init>")) call.owner = ai.superName;
                continue;
            }
            // End at the song-store boundary. No sound selection/playback is replaced before this point.
            AbstractInsnNode boundary = Arrays.stream(method.instructions.toArray()).filter(i -> i instanceof MethodInsnNode call
                    && call.owner.equals("top/cnpcplus/bard/SongListStore") && call.name.equals("get")).findFirst().orElseThrow();
            while (method.instructions.getLast() != boundary) method.instructions.remove(method.instructions.getLast());
            method.instructions.set(boundary, new InsnNode(Opcodes.POP));
            method.instructions.add(new InsnNode(Opcodes.RETURN));
            method.localVariables = null; method.tryCatchBlocks.clear();
        }
        Class<?> aiType = loader.load(ai);
        Bard job = (Bard)aiType.getConstructor().newInstance();
        var step = aiType.getDeclaredMethod("cnpcplus$bardAiStep", CallbackInfo.class); step.setAccessible(true);
        for (int state : new int[]{0, 1, 1, 2, 2, 3, 4, 0}) {
            SoundGuard.selecting = state == 4;
            job.npc.killed = state == 1; job.npc.dead = state == 2; job.npc.removed = state == 3;
            for (int tick = 0; tick < 40; tick++) {
                var callback = new CallbackInfo("aiStep", true); step.invoke(job, callback);
                check(callback.isCancelled() == (state != 0), "corpse reached song selection or respawn stayed blocked");
            }
        }
        // Execute the sound-engine callback too: a death stop must clear ownership and skip the keeper.
        var engine = read(ENGINE); engine.access &= ~Opcodes.ACC_ABSTRACT;
        engine.methods.removeIf(m -> !List.of("<init>", "cnpcplus$applyVolumeTick", "calculateVolume", "calculatePitch").contains(m.name)
                && !m.name.startsWith("lambda$cnpcplus$applyVolumeTick"));
        Class<?> engineType = loader.load(engine); Object soundEngine = engineType.getConstructor().newInstance();
        var channels = engineType.getDeclaredField("instanceToChannel"); channels.setAccessible(true); channels.set(soundEngine, new HashMap<>());
        var tick = engineType.getDeclaredMethod("cnpcplus$applyVolumeTick", CallbackInfo.class); tick.setAccessible(true);
        Controller.Instance = controller; controller.playing = new Object(); controller.playingEntity = bard.npc;
        bard.npc.dead = true; bard.isLooping = true;
        for (int i = 0; i < 40; i++) tick.invoke(soundEngine, new CallbackInfo("tickNonPaused", false));
        check(controller.stops == 1 && controller.playing == null && controller.playingEntity == null && Loop.calls == 0,
                "dead bard restarted through loop keeper");
        bard.npc.dead = false; bard.npc.removed = false; controller.playing = new Object(); controller.playingEntity = bard.npc;
        player.x = 0;
        tick.invoke(soundEngine, new CallbackInfo("tickNonPaused", false));
        check(controller.stops == 1 && Loop.calls == 1, "live looping bard no longer reaches keeper");
        player.x = 1200; bard.hasOffRange = true;
        for (int i = 0; i < 40; i++) tick.invoke(soundEngine, new CallbackInfo("tickNonPaused", false));
        check(controller.stops == 2 && controller.playing == null && Loop.calls == 1,
                "out-of-range looping bard restarted through keeper");
        System.out.println("BARD_LIFECYCLE_REGRESSION=PASS death/health-zero/repeated-ticks/respawn/removal/range/loop-options");
        System.out.println("HEADLESS_ONLY: production predicate and AI entry; world/entity/audio boundaries, no game or OpenAL");
    }
    private static ClassNode read(String name) throws Exception {
        var node = new ClassNode();
        try (var input = BardLifecycleRegression.class.getResourceAsStream("/" + name + ".class")) { new ClassReader(input).accept(node, 0); }
        return node;
    }
    private static void check(boolean ok, String message) { if (!ok) throw new AssertionError(message); }
}
