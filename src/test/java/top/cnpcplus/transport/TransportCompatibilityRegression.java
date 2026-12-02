package top.cnpcplus.transport;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import net.minecraft.nbt.*;
import org.objectweb.asm.*;
import org.objectweb.asm.commons.*;
import org.objectweb.asm.tree.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import top.cnpcplus.mixin.MixinTransportLocationVisualNbt;

/** Actual CNPC transport.dat loader/codec and extension tails; no game or world files are used. */
public final class TransportCompatibilityRegression {
    public static void main(String[] args) throws Exception {
        net.minecraft.SharedConstants.tryDetectVersion();
        try { net.minecraft.server.Bootstrap.bootStrap(); }
        catch (ExceptionInInitializerError unavailable) {
            // Registries are ready; JavaExec lacks Forge's generated NetworkEvent constructor.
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
        ClassLoader loader = new ClassLoader(TransportCompatibilityRegression.class.getClassLoader()) {
            @Override protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                if (!Set.of("noppes.npcs.controllers.TransportController", "noppes.npcs.controllers.data.TransportLocation",
                        "noppes.npcs.controllers.data.TransportCategory").contains(name)) return super.loadClass(name, resolve);
                synchronized (getClassLoadingLock(name)) {
                    Class<?> loaded = findLoadedClass(name);
                    if (loaded == null) try {
                        ClassNode node = bytecode(name.replace('.', '/'));
                        if (name.endsWith("TransportController")) node.methods.removeIf(method ->
                                !(method.name.equals("loadCategories") && method.desc.startsWith("(Ljava/io/File;"))
                                && !Set.of("getNBT", "getTransport", "getInstance").contains(method.name));
                        ClassWriter writer = new ClassWriter(0);
                        node.accept(new ClassRemapper(writer, new Remapper() {
                            @Override public String mapMethodName(String owner, String member, String descriptor) {
                                return owner.startsWith("net/minecraft/") ? names.getOrDefault(member, member) : member;
                            }
                            @Override public String mapFieldName(String owner, String member, String descriptor) {
                                return owner.startsWith("net/minecraft/") ? names.getOrDefault(member, member) : member;
                            }
                        }));
                        byte[] bytes = writer.toByteArray(); loaded = defineClass(name, bytes, 0, bytes.length);
                    } catch (Exception exception) { throw new ClassNotFoundException(name, exception); }
                    if (resolve) resolveClass(loaded);
                    return loaded;
                }
            }
        };
        Class<?> controllerType = loader.loadClass("noppes.npcs.controllers.TransportController");
        var unsafeField = sun.misc.Unsafe.class.getDeclaredField("theUnsafe"); unsafeField.setAccessible(true);
        Object controller = ((sun.misc.Unsafe)unsafeField.get(null)).allocateInstance(controllerType);
        CompoundTag root = new CompoundTag(); root.putInt("lastID", 31);
        CompoundTag category = new CompoundTag(); category.putInt("CategoryId", 3); category.putString("CategoryTitle", "旧传送组");
        ListTag locations = new ListTag();
        for (int i = 0; i < 3; i++) {
            CompoundTag point = new CompoundTag(); point.putInt("Id", 29 + i); point.putString("Name", "旧点" + i);
            point.putInt("Type", i); point.putDouble("PosX", -129 - i); point.putDouble("PosY", -32 + i);
            point.putDouble("PosZ", 803 + i); point.putString("DimensionType", i == 0 ? "minecraft:overworld" : "oldpack:underground");
            locations.add(point);
        }
        category.put("CategoryLocations", locations);
        ListTag categories = new ListTag(); categories.add(category); root.put("NPCTransportCategories", categories);
        Path directory = Files.createTempDirectory(Path.of("Temp"), "transport-compat-");
        Path file = directory.resolve("transport.dat"); NbtIo.writeCompressed(root, file.toFile());
        byte[] original = Files.readAllBytes(file);
        controllerType.getMethod("loadCategories", java.io.File.class).invoke(controller, file.toFile());
        check(root.equals(controllerType.getMethod("getNBT").invoke(controller)), "native transport.dat changed after load/save");
        check(Arrays.equals(original, Files.readAllBytes(file)), "read changed the source file");
        var readTail = MixinTransportLocationVisualNbt.class.getDeclaredMethod("cnpcplus$readVisual", CompoundTag.class, CallbackInfo.class);
        var writeTail = MixinTransportLocationVisualNbt.class.getDeclaredMethod("cnpcplus$writeVisual", CallbackInfoReturnable.class);
        readTail.setAccessible(true); writeTail.setAccessible(true);
        for (int i = 0; i < locations.size(); i++) {
            CompoundTag point = locations.getCompound(i);
            Object location = controllerType.getMethod("getTransport", int.class).invoke(controller, point.getInt("Id"));
            check(location != null, "native ID no longer resolves");
            CompoundTag saved = (CompoundTag)location.getClass().getMethod("writeNBT").invoke(location);
            var extension = new MixinTransportLocationVisualNbt();
            readTail.invoke(extension, point.copy(), new CallbackInfo("readNBT", false));
            var callback = new CallbackInfoReturnable<CompoundTag>("writeNBT", true, saved);
            writeTail.invoke(extension, callback);
            check(saved.equals(point), "legacy fields changed or metadata required");
            check(extension.cnpcplus$getFare().isEmpty() && extension.cnpcplus$getOwner() == null, "legacy point migrated implicitly");
            CompoundTag expanded = point.copy(); expanded.putUUID(TransportOwnership.KEY, UUID.randomUUID());
            CompoundTag fare = new CompoundTag(); fare.putBoolean("Enabled", true); expanded.put(TransportFare.KEY, fare);
            expanded.putString(TransportKeys.DESC, "保留介绍");
            expanded.putBoolean(TransportKeys.MANUAL_POS, true);
            readTail.invoke(extension, expanded, new CallbackInfo("readNBT", false));
            saved = point.copy(); callback = new CallbackInfoReturnable<>("writeNBT", true, saved);
            writeTail.invoke(extension, callback);
            check(saved.equals(expanded), "extension data changed native fields or was lost");
            check(extension.cnpcplus$hasManualPos(), "manual coordinate choice lost after NBT read");
            readTail.invoke(extension, point.copy(), new CallbackInfo("readNBT", false));
            check(!extension.cnpcplus$hasManualPos(), "legacy point inherited a manual coordinate choice");
        }
        // These are the production injection boundaries, rather than a second implementation of ownership logic.
        ClassNode saveMixin = bytecode("top/cnpcplus/mixin/MixinTransportLocationFareSave");
        for (MethodNode method : saveMixin.methods) for (var instruction : method.instructions) {
            if (instruction instanceof MethodInsnNode call)
                check(!call.owner.equals("top/cnpcplus/transport/TransportLanding")
                        && !Set.of("putInt", "putDouble", "putString").contains(call.name), "save hook rewrites native position/dimension");
        }
        ClassNode editorMixin = bytecode("top/cnpcplus/mixin/MixinGuiNpcTransporterEditorButton");
        for (MethodNode method : editorMixin.methods) if (method.name.equals("cnpcplus$openEditor"))
            for (var instruction : method.instructions) if (instruction instanceof MethodInsnNode call)
                check(!Set.of("save", "sendServer", "sendToServer").contains(call.name),
                        "opening visual editor unexpectedly saves native coordinates");
        String config = Files.readString(Path.of("src/main/resources/mixins.cnpcplus.json"));
        check(!config.contains("\"MixinRoleTransporterOwnership\""), "native travel still redirects stored coordinates");
        check(!config.contains("\"MixinEntityNPCTransportDelete\""), "NPC deletion still removes shared native points");
        check(Files.readString(Path.of("src/main/java/top/cnpcplus/mixin/MixinGuiTransportSelection.java"))
                .indexOf("cnpcplus$fareReady") < 0, "free native travel waits for optional metadata");
        System.out.println("TRANSPORT_COMPATIBILITY_REGRESSION=PASS native transport.dat/IDs/negative coordinates/custom dimension/NBT types/optional metadata/no implicit migration/no save on editor open");
        System.out.println("HEADLESS_ONLY: native loader and codecs plus production injection checks; no Forge startup or actual teleport");
    }

    private static ClassNode bytecode(String resource) throws java.io.IOException {
        try (var input = TransportCompatibilityRegression.class.getResourceAsStream("/" + resource + ".class")) {
            ClassNode node = new ClassNode(); new ClassReader(input).accept(node, 0); return node;
        }
    }
    private static void check(boolean valid, String message) { if (!valid) throw new AssertionError(message); }
}
