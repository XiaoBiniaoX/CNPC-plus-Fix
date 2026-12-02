package top.cnpcplus;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import org.objectweb.asm.*;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.SimpleRemapper;
import org.objectweb.asm.tree.*;
import top.cnpcplus.api.preview.ClonePreviewApi;
import top.cnpcplus.clone.ClonePreviewData;

/** Runs compiled color/catalog handlers with control shells; native dependency sites and real preview IO. */
public final class EditToolsRegression {
    public static void main(String[] args) throws Exception {
        colors(); catalogs(); exporters(); previewRequests(); nativeSites();
        System.out.println("EDIT_TOOLS_REGRESSION=PASS (production HEX/RGB/HSV, catalog sorting, addon snapshot IO, last preview selection, native sites; no game launch)");
    }

    public static class FieldShell {
        public int id;
        public String value;
        public Consumer<String> responder;
        public String getValue() { return value; }
        public void setValue(String text) { value = text; if (responder != null) responder.accept(text); }
    }
    public static class GuiShell {
        public int width;
        public final Map<Integer, FieldShell> fields = new HashMap<>();
        public FieldShell getTextField(int id) { return fields.get(id); }
        public void m_7856_() {}
    }

    private static void colors() throws Exception {
        Class<?> type = probe("top/cnpcplus/client/gui/SubGuiColorWheel", List.of(
                "editChannel", "editHex", "fromRgb", "fromHsv", "syncFields", "unFocused"));
        GuiShell gui = (GuiShell)type.getConstructor().newInstance();
        for (int id = 10; id <= 13; id++) {
            FieldShell field = new FieldShell(); field.id = id; gui.fields.put(id, field);
            int channel = id - 10;
            field.responder = value -> {
                try {
                    if (channel == 3) invoke(type, gui, "editHex", new Class<?>[]{String.class}, value);
                    else invoke(type, gui, "editChannel", new Class<?>[]{int.class, String.class}, channel, value);
                } catch (Exception e) { throw new AssertionError(e); }
            };
        }
        gui.getTextField(13).setValue("#ff55ff");
        check(field(type, "rgb").getInt(gui) == 0xFF55FF && gui.getTextField(10).value.equals("255")
                && gui.getTextField(11).value.equals("85") && gui.getTextField(12).value.equals("255"), "HEX did not update RGB");
        gui.getTextField(11).setValue("0");
        check(gui.getTextField(13).value.equals("#FF00FF"), "RGB did not update HEX");
        float hue = field(type, "hue").getFloat(gui), saturation = field(type, "saturation").getFloat(gui);
        for (String invalid : List.of("", "#", "12345", "GG00FF", "#1234567", "-000001")) {
            gui.getTextField(13).setValue(invalid);
            check(field(type, "rgb").getInt(gui) == 0xFF00FF && !field(type, "hexValid").getBoolean(gui), "invalid HEX replaced valid color");
            invoke(type, gui, "unFocused", new Class<?>[]{FieldShell.class}, gui.getTextField(13));
            check(gui.getTextField(13).value.equals("#FF00FF") && field(type, "hexValid").getBoolean(gui), "invalid HEX not restored on blur");
        }
        gui.getTextField(13).setValue("000000");
        check(field(type, "rgb").getInt(gui) == 0 && field(type, "hue").getFloat(gui) == hue
                && field(type, "saturation").getFloat(gui) == saturation, "black lost reversible HSV");
        field(type, "value").setFloat(gui, 1);
        invoke(type, gui, "fromHsv", new Class<?>[0]);
        check(gui.getTextField(13).value.equals("#FF00FF"), "brightness did not restore color/HEX");
        gui.getTextField(13).setValue("55aAff");
        check(field(type, "rgb").getInt(gui) == 0x55AAFF && field(type, "value").getFloat(gui) == 1, "HEX without hash failed");
    }

    private static void catalogs() throws Exception {
        Class<?> type = probe("top/cnpcplus/debug/client/GuiDebugTools", List.of("receive", "activeCategory", "tasks", "label"));
        Object gui = type.getConstructor().newInstance();
        field(type, "quests").setBoolean(gui, true);
        field(type, "entries").set(gui, new ArrayList<>()); field(type, "players").set(gui, new ArrayList<>());
        field(type, "category").setInt(gui, -1); field(type, "target").set(gui, "self");
        CompoundTag data = new CompoundTag(); ListTag entries = new ListTag();
        entries.add(category(1, "Alpha", false)); entries.add(category(2, "Zulu", true)); entries.add(category(3, "Beta", true)); data.put("Entries", entries);
        invoke(type, gui, "receive", new Class<?>[]{CompoundTag.class}, data);
        @SuppressWarnings("unchecked") List<CompoundTag> result = (List<CompoundTag>)field(type, "entries").get(gui);
        check(result.stream().map(entry -> entry.getInt("Id")).toList().equals(List.of(3, 2, 1)), "active folders not sorted first");
        check(field(type, "category").getInt(gui) == 3, "initial folder not selected");
        @SuppressWarnings("unchecked") List<CompoundTag> tasks = (List<CompoundTag>)invoke(type, gui, "tasks", new Class<?>[0]);
        check(tasks.size() == 2 && tasks.get(0).getString("Title").equals("A") && tasks.get(1).getBoolean("Active"), "quest identity/active state lost");
        field(type, "category").setInt(gui, 2);
        entries.getCompound(1).getList("Quests", 10).getCompound(0).putBoolean("Active", false);
        invoke(type, gui, "receive", new Class<?>[]{CompoundTag.class}, data);
        check(field(type, "category").getInt(gui) == 2, "refresh changed selected folder");
        field(type, "quests").setBoolean(gui, false);
        data.putString("Target", "other");
        invoke(type, gui, "receive", new Class<?>[]{CompoundTag.class}, data);
        check(((List<?>)field(type, "entries").get(gui)).size() == 3, "old-target reply replaced current catalog");
        data.putString("Target", "self"); data.put("Entries", new ListTag());
        invoke(type, gui, "receive", new Class<?>[]{CompoundTag.class}, data);
        check(((List<?>)field(type, "entries").get(gui)).isEmpty(), "matching target reply ignored");
    }
    private static CompoundTag category(int id, String title, boolean active) {
        CompoundTag category = new CompoundTag(); category.putInt("Id", id); category.putString("Title", title);
        ListTag quests = new ListTag();
        for (String name : List.of("Z", "A")) {
            CompoundTag task = new CompoundTag(); task.putInt("Id", id * 10 + quests.size()); task.putString("Title", name);
            task.putBoolean("Active", active && name.equals("Z")); quests.add(task);
        }
        category.put("Quests", quests); return category;
    }

    private static void exporters() throws Exception {
        ResourceLocation id = new ResourceLocation("testaddon", "model");
        ClonePreviewApi.register(id, (saved, world) -> {
            check(world != null, "missing world directory");
            return saved.contains("AddonModel") ? saved.getCompound("AddonModel") : null;
        });
        boolean duplicate = false;
        try { ClonePreviewApi.register(id, (saved, world) -> null); } catch (IllegalStateException expected) { duplicate = true; }
        check(duplicate, "duplicate exporter replaced addon");
        Path root = Files.createTempDirectory(Path.of("Temp"), "preview-api-");
        Path clones = Files.createDirectories(root.resolve("clones/1")), file = clones.resolve("addon.json");
        String saved = "{id:'customnpcs:customnpc',Name:'Addon',Scripts:'never export',AddonModel:{Asset:'testaddon:model/test.obj'}}";
        Files.writeString(file, saved);
        CompoundTag snapshot = ClonePreviewData.decode(ClonePreviewData.read(root.resolve("clones").toFile(), root.toFile(), 1, "addon"));
        check(snapshot.getCompound("CNPCPlusPreviewExtensions").getCompound(id.toString()).getString("Asset").equals("testaddon:model/test.obj"), "addon data not delivered");
        check(!snapshot.contains("Scripts") && !snapshot.contains("AddonModel") && Files.readString(file).equals(saved), "preview exported scripts or changed source");
        CompoundTag original = TagParser.parseTag(saved), extensions = ClonePreviewApi.snapshot(original, root.toFile());
        original.getCompound("AddonModel").putString("Asset", "changed");
        check(extensions.getCompound(id.toString()).getString("Asset").endsWith("test.obj"), "addon snapshot aliases source");
    }

    public static final class PlayerShell {
        public final ServerShell server = new ServerShell(this);
        public final java.util.UUID id = java.util.UUID.randomUUID();
        public Object connection = new Object();
        public boolean allowed = true;
        public java.util.UUID getUUID() { return id; }
    }
    public static final class ServerShell {
        final PlayersShell players;
        ServerShell(PlayerShell player) { players = new PlayersShell(player); }
        public PlayersShell getPlayerList() { return players; }
    }
    public static final class PlayersShell {
        PlayerShell player;
        PlayersShell(PlayerShell player) { this.player = player; }
        public PlayerShell getPlayer(java.util.UUID id) { return player; }
    }
    public static final class ContextShell {
        final PlayerShell player;
        ContextShell(PlayerShell player) { this.player = player; }
        public PlayerShell getSender() { return player; }
        public java.util.concurrent.CompletableFuture<Void> enqueueWork(Runnable work) { work.run(); return java.util.concurrent.CompletableFuture.completedFuture(null); }
        public void setPacketHandled(boolean handled) { check(handled, "packet not handled"); }
    }
    public static final class TickShell {
        public final net.minecraftforge.event.TickEvent.Phase phase = net.minecraftforge.event.TickEvent.Phase.END;
        final ServerShell server;
        TickShell(ServerShell server) { this.server = server; }
        public ServerShell getServer() { return server; }
    }
    private static final List<String> reads = new ArrayList<>(), replies = new ArrayList<>();
    private static final List<java.util.concurrent.CompletableFuture<byte[]>> futures = new ArrayList<>();
    public static java.io.File getLevelSaveDirectory() { return new java.io.File("Temp"); }
    public static boolean allowed(PlayerShell player) { return player.allowed; }
    public static java.util.concurrent.Future<byte[]> readAsync(java.io.File clones, java.io.File world, int tab, String name) {
        reads.add(name);
        var future = new java.util.concurrent.CompletableFuture<byte[]>(); futures.add(future); return future;
    }
    public static void reply(PlayerShell player, int tab, String name, long request, byte[] bytes) { replies.add(name + ":" + request + ":" + bytes.length); }

    private static void previewRequests() throws Exception {
        String original = "top/cnpcplus/clone/ClonePreviewPacket", pending = original + "$Pending", mapped = original + "Probe";
        Map<String, String> names = Map.of(
                original, mapped, pending, mapped + "$Pending",
                "net/minecraft/server/level/ServerPlayer", Type.getInternalName(PlayerShell.class),
                "net/minecraft/server/MinecraftServer", Type.getInternalName(ServerShell.class),
                "net/minecraft/server/players/PlayerList", Type.getInternalName(PlayersShell.class),
                "net/minecraft/server/network/ServerGamePacketListenerImpl", "java/lang/Object",
                "net/minecraftforge/network/NetworkEvent$Context", Type.getInternalName(ContextShell.class),
                "net/minecraftforge/event/TickEvent$ServerTickEvent", Type.getInternalName(TickShell.class),
                "noppes/npcs/CustomNpcs", Type.getInternalName(EditToolsRegression.class));
        Map<String, byte[]> classes = new HashMap<>();
        for (String resource : List.of(original, pending)) {
            ClassNode source = read(resource), node = new ClassNode();
            if (resource.equals(original)) {
                source.methods.removeIf(m -> !List.of("<init>", "handle", "tick", "allowed", "readAsync", "reply").contains(m.name) && !m.name.startsWith("lambda$handle$"));
                for (FieldNode field : source.fields) if (List.of("PENDING", "EMPTY").contains(field.name)) field.access &= ~Opcodes.ACC_FINAL;
            }
            source.accept(new ClassRemapper(node, new SimpleRemapper(names)));
            if (resource.equals(original)) for (MethodNode method : node.methods) if (List.of("allowed", "readAsync", "reply").contains(method.name)) {
                method.instructions.clear(); method.tryCatchBlocks.clear(); method.localVariables = null;
                int local = 0;
                for (Type argument : Type.getArgumentTypes(method.desc)) { method.instructions.add(new VarInsnNode(argument.getOpcode(Opcodes.ILOAD), local)); local += argument.getSize(); }
                method.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC, Type.getInternalName(EditToolsRegression.class), method.name, method.desc, false));
                method.instructions.add(new InsnNode(Type.getReturnType(method.desc).getOpcode(Opcodes.IRETURN)));
            }
            ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS); node.accept(writer); classes.put(node.name.replace('/', '.'), writer.toByteArray());
        }
        ClassLoader loader = new ClassLoader(EditToolsRegression.class.getClassLoader()) {
            @Override protected Class<?> findClass(String name) throws ClassNotFoundException {
                byte[] bytes = classes.get(name); if (bytes == null) throw new ClassNotFoundException(name); return defineClass(name, bytes, 0, bytes.length);
            }
        };
        Class<?> packet = loader.loadClass(mapped.replace('/', '.'));
        field(packet, "PENDING").set(null, new java.util.WeakHashMap<>()); field(packet, "EMPTY").set(null, new byte[0]);
        PlayerShell player = new PlayerShell(); ContextShell context = new ContextShell(player);
        var constructor = packet.getConstructor(int.class, int.class, String.class, long.class);
        java.util.function.Supplier<ContextShell> supplier = () -> context;
        invoke(packet, constructor.newInstance(0, 1, "A", 1), "handle", new Class<?>[]{java.util.function.Supplier.class}, supplier);
        // Move the recorded instant forward: all following requests are deterministically inside the rate limit.
        pendingTime(packet, player, System.nanoTime() + 1_000_000_000L);
        invoke(packet, constructor.newInstance(0, 1, "B", 2), "handle", new Class<?>[]{java.util.function.Supplier.class}, supplier);
        invoke(packet, constructor.newInstance(0, 1, "C", 3), "handle", new Class<?>[]{java.util.function.Supplier.class}, supplier);
        check(reads.equals(List.of("A")) && futures.get(0).isCancelled(), "rapid selection read intermediate entry or retained old IO");
        invoke(packet, null, "tick", new Class<?>[]{TickShell.class}, new TickShell(player.server));
        check(reads.size() == 1 && replies.isEmpty(), "rate limit delivered early/stale response");
        pendingTime(packet, player, System.nanoTime() - 200_000_000L);
        invoke(packet, null, "tick", new Class<?>[]{TickShell.class}, new TickShell(player.server));
        check(reads.equals(List.of("A", "C")), "last selected entry never read");
        futures.get(1).complete(new byte[]{7});
        invoke(packet, null, "tick", new Class<?>[]{TickShell.class}, new TickShell(player.server));
        check(replies.equals(List.of("C:3:1")), "last selection did not receive its own nonce/data");
        invoke(packet, null, "tick", new Class<?>[]{TickShell.class}, new TickShell(player.server));
        check(replies.size() == 1, "duplicate response");
        invoke(packet, constructor.newInstance(1, 1, "D", 4), "handle", new Class<?>[]{java.util.function.Supplier.class}, supplier);
        check(reads.equals(List.of("A", "C", "D")), "independent summoner slot blocked");
        player.connection = new Object();
        invoke(packet, null, "tick", new Class<?>[]{TickShell.class}, new TickShell(player.server));
        check(futures.get(2).isCancelled() && replies.size() == 1, "reconnected player retained old preview");
    }
    private static void pendingTime(Class<?> packet, PlayerShell player, long time) throws Exception {
        Map<?, ?> servers = (Map<?, ?>)field(packet, "PENDING").get(null);
        Object[] slots = (Object[])((Map<?, ?>)servers.get(player.server)).get(player.id);
        Object previous = slots[0]; Class<?> type = previous.getClass();
        var constructor = type.getDeclaredConstructors()[0]; constructor.setAccessible(true);
        slots[0] = constructor.newInstance(field(type, "connection").get(previous), field(type, "tab").get(previous),
                field(type, "name").get(previous), field(type, "request").get(previous), time,
                field(type, "future").get(previous), field(type, "delayed").get(previous));
    }

    private static void nativeSites() throws Exception {
        ClassNode faction = read("noppes/npcs/client/gui/global/GuiNPCManageFactions");
        check(faction.fields.stream().anyMatch(f -> f.name.equals("faction") && f.desc.endsWith("/Faction;")), "faction shadow changed");
        for (String name : List.of("buttonEvent", "subGuiClosed", "save")) check(faction.methods.stream().anyMatch(m -> m.name.equals(name)), "faction hook missing: " + name);
        MethodNode close = read("noppes/npcs/shared/client/gui/components/GuiWrapper").methods.stream().filter(m -> m.name.equals("close")).findFirst().orElseThrow();
        List<String> calls = new ArrayList<>();
        for (var instruction : close.instructions) if (instruction instanceof MethodInsnNode call) calls.add(call.name);
        check(calls.indexOf("save") < calls.indexOf("subGuiClosed"), "parent callback precedes color save");
        MethodNode init = read("noppes/npcs/client/gui/roles/GuiNpcBard").methods.stream().filter(m -> m.name.equals("m_7856_")).findFirst().orElseThrow();
        int ranges = 0;
        for (var instruction : init.instructions) if (instruction instanceof MethodInsnNode call && call.name.equals("setMinMaxDefault")) {
            var max = instruction.getPrevious().getPrevious();
            if (max instanceof IntInsnNode number && number.operand == 512) ranges++;
        }
        check(ranges == 2, "both native bard range controls must permit 512");
        ClassNode packet = read("top/cnpcplus/debug/DebugToolPacket");
        List<String> writes = new ArrayList<>();
        for (MethodNode method : packet.methods) for (var instruction : method.instructions) if (instruction instanceof MethodInsnNode call
                && (call.owner.contains("PlayerQuestController") || call.name.equals("saveFaction") || call.name.equals("save") && call.owner.endsWith("/PlayerData"))) writes.add(call.name);
        check(writes.contains("addActiveQuest") && writes.contains("saveFaction") && writes.contains("save") && !writes.contains("startQuest"), "debug tools bypass native accept/save");
    }

    private static Class<?> probe(String resource, List<String> keep) throws Exception {
        ClassNode source = read(resource);
        source.methods.removeIf(m -> !keep.contains(m.name) && keep.stream().noneMatch(name -> m.name.startsWith("lambda$" + name + "$")));
        source.innerClasses.clear(); source.nestHostClass = null; source.nestMembers = null;
        Map<String, String> names = Map.of(source.name, source.name + "Probe",
                "noppes/npcs/shared/client/gui/components/GuiBasic", Type.getInternalName(GuiShell.class),
                "noppes/npcs/shared/client/gui/components/GuiTextFieldNop", Type.getInternalName(FieldShell.class));
        ClassNode node = new ClassNode(); source.accept(new ClassRemapper(node, new SimpleRemapper(names)));
        node.interfaces.clear(); node.access = Opcodes.ACC_PUBLIC;
        MethodNode init = new MethodNode(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        init.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        init.instructions.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, node.superName, "<init>", "()V", false));
        init.instructions.add(new InsnNode(Opcodes.RETURN)); node.methods.add(init);
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS); node.accept(writer); byte[] bytes = writer.toByteArray();
        return new ClassLoader(EditToolsRegression.class.getClassLoader()) { Class<?> load() { return defineClass(null, bytes, 0, bytes.length); } }.load();
    }
    private static ClassNode read(String name) throws Exception {
        try (var input = EditToolsRegression.class.getClassLoader().getResourceAsStream(name + ".class")) {
            ClassNode node = new ClassNode(); new ClassReader(input).accept(node, 0); return node;
        }
    }
    private static Object invoke(Class<?> type, Object self, String name, Class<?>[] args, Object... values) throws Exception {
        Method method = type.getDeclaredMethod(name, args); method.setAccessible(true); return method.invoke(self, values);
    }
    private static Field field(Class<?> type, String name) throws Exception { Field field = type.getDeclaredField(name); field.setAccessible(true); return field; }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
