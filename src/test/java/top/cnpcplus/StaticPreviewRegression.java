package top.cnpcplus;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.shaders.BlendMode;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.ByteBuffer;
import java.util.*;
import java.util.zip.ZipFile;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.*;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Type;
import org.objectweb.asm.commons.*;
import top.cnpcplus.perf.client.WeakInvalidationRegistry;
import static org.lwjgl.opengl.GL33C.*;

/** Actual production cache/FBO/quad/state on the GPU; only game/entity/window/GUI boundaries substituted. */
public final class StaticPreviewRegression {
    public static final class Window { public double scale = 1; public double getGuiScale() { return scale; } }
    public static final class Buffers { public Object bufferSource() { return null; } }
    public static final class Graphics {
        final PoseStack pose = new PoseStack();
        public Graphics(StaticPreviewRegression mc, Object buffers) {}
        public void flush() {}
        public PoseStack pose() { return pose; }
    }
    public static final class Dispatcher implements top.cnpcplus.mixin.EntityPreviewDispatcherAccess {
        Quaternionf camera = new Quaternionf(); boolean shadows = true;
        public Quaternionf cameraOrientation() { return camera; }
        public void overrideCameraOrientation(Quaternionf value) { camera = value; }
        public void setRenderShadow(boolean value) { shadows = value; }
        @Override public boolean cnpcplus$renderShadow() { return shadows; }
    }
    public static final boolean ON_OSX = false;
    static final StaticPreviewRegression INSTANCE = new StaticPreviewRegression();
    final Window window = new Window(); final Dispatcher dispatcher = new Dispatcher();
    static TextureTarget main;
    static ShaderInstance textureShader, colorShader;
    static BlendMode applied;
    static int fallback;
    static final WeakInvalidationRegistry invalidations = new WeakInvalidationRegistry();
    public static StaticPreviewRegression getInstance() { return INSTANCE; }
    public Window getWindow() { return window; }
    public RenderTarget getMainRenderTarget() { return main; }
    public Buffers renderBuffers() { return new Buffers(); }
    public Dispatcher getEntityRenderDispatcher() { return dispatcher; }
    public static ShaderInstance getPositionTexShader() { return textureShader; }
    public static BlendMode cnpcplus$lastApplied() { return applied; }
    public static void cnpcplus$lastApplied(BlendMode value) { applied = value; }
    public interface BlendAccess {
        static BlendMode cnpcplus$lastApplied() { return applied; }
        static void cnpcplus$lastApplied(BlendMode value) { applied = value; }
    }
    public static void register(WeakInvalidationRegistry.Resettable value) { invalidations.register(value); }
    public static boolean nativeDisplay(Graphics g, Object npc, int x, int y, float scale, int rotation, int tx, int ty, float left, float top, boolean a, boolean b) { fallback++; return true; }

    public static void main(String[] args) throws Exception {
        check(GLFW.glfwInit(), "GLFW initialization");
        GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MAJOR, 3); GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MINOR, 3);
        GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_PROFILE, GLFW.GLFW_OPENGL_CORE_PROFILE);
        long window = GLFW.glfwCreateWindow(64, 64, "Static preview regression", 0, 0);
        check(window != 0, "GL context"); GLFW.glfwMakeContextCurrent(window); GL.createCapabilities();
        RenderSystem.initRenderThread(); RenderSystem.initGameThread(false);
        try (ZipFile vanilla = new ZipFile(args[0])) {
            PackResources pack = (PackResources)Proxy.newProxyInstance(StaticPreviewRegression.class.getClassLoader(), new Class<?>[]{PackResources.class}, (p,m,a) -> null);
            ResourceProvider resources = id -> Optional.of(new Resource(pack, () -> vanilla.getInputStream(vanilla.getEntry("assets/" + id.getNamespace() + "/" + id.getPath()))));
            textureShader = new ShaderInstance(resources, "position_tex", DefaultVertexFormat.POSITION_TEX);
            colorShader = new ShaderInstance(resources, "position_color", DefaultVertexFormat.POSITION_COLOR);
            main = new TextureTarget(64, 64, true, false); main.bindWrite(true);
            RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0, 64, 64, 0, 1000, 21000), VertexSorting.ORTHOGRAPHIC_Z);
            RenderSystem.getModelViewStack().setIdentity(); RenderSystem.getModelViewStack().translate(0, 0, -11000); RenderSystem.applyModelViewMatrix();
            runCache();
            check(glGetError() == GL_NO_ERROR, "cache left GL errors");
            System.out.println("STATIC_PREVIEW_REGRESSION=PASS (production cache hit/rebuild/close/fallback; GPU alpha/orientation/clipping/state; " + glGetString(GL_RENDERER) + ")");
            main.destroyBuffers(); textureShader.close(); colorShader.close();
        } finally { GLFW.glfwDestroyWindow(window); GLFW.glfwTerminate(); }
    }

    private static void runCache() throws Exception {
        String prefix = "top.cnpcplus.api.preview.ClientClonePreviewApi";
        Map<String, String> names = Map.ofEntries(
                Map.entry("net/minecraft/client/Minecraft", Type.getInternalName(StaticPreviewRegression.class)),
                Map.entry("com/mojang/blaze3d/platform/Window", Type.getInternalName(Window.class)),
                Map.entry("net/minecraft/client/renderer/RenderBuffers", Type.getInternalName(Buffers.class)),
                Map.entry("net/minecraft/client/renderer/MultiBufferSource$BufferSource", "java/lang/Object"),
                Map.entry("net/minecraft/client/gui/GuiGraphics", Type.getInternalName(Graphics.class)),
                Map.entry("net/minecraft/client/renderer/entity/EntityRenderDispatcher", Type.getInternalName(Dispatcher.class)),
                Map.entry("net/minecraft/client/renderer/GameRenderer", Type.getInternalName(StaticPreviewRegression.class)),
                Map.entry("noppes/npcs/entity/EntityNPCInterface", "java/lang/Object"),
                Map.entry("net/minecraft/world/entity/Entity", "java/lang/Object"),
                Map.entry("top/cnpcplus/client/gui/SafeEntityPreview", Type.getInternalName(StaticPreviewRegression.class)),
                Map.entry("top/cnpcplus/perf/client/RenderResourceCaches", Type.getInternalName(StaticPreviewRegression.class)),
                Map.entry("top/cnpcplus/mixin/ShaderBlendModeAccess", Type.getInternalName(BlendAccess.class)));
        ClassLoader loader = new ClassLoader(StaticPreviewRegression.class.getClassLoader()) {
            @Override protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                if (!name.startsWith(prefix) && !name.equals("top.cnpcplus.shader.client.PostRenderState")) return super.loadClass(name, resolve);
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
        Class<?> api = loader.loadClass(prefix), factory = loader.loadClass(prefix + "$Factory"), renderer = loader.loadClass(prefix + "$Renderer"), view = loader.loadClass(prefix + "$View");
        int[] prepared = {0}, rendered = {0}, closed = {0}; boolean[] handles = {true};
        Object callback = Proxy.newProxyInstance(loader, new Class<?>[]{factory}, (p,m,a) -> {
            prepared[0]++;
            return Proxy.newProxyInstance(loader, new Class<?>[]{renderer}, (r,method,values) -> {
                if (method.getName().equals("close")) { closed[0]++; return null; }
                rendered[0]++;
                Object frame = values[0];
                check(view.getMethod("rotation").invoke(frame).equals(180) && view.getMethod("x").invoke(frame).equals(0), "static view not fixed/local");
                // An oversized transparent red quad on the top half probes FBO clipping and alpha.
                RenderSystem.setShader(() -> colorShader); RenderSystem.setShaderColor(1, 1, 1, 1);
                RenderSystem.enableBlend(); RenderSystem.defaultBlendFunc(); RenderSystem.disableDepthTest();
                int w = (int)view.getMethod("width").invoke(frame), h = (int)view.getMethod("height").invoke(frame);
                var b = Tesselator.getInstance().getBuilder(); b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
                b.vertex(-8, h / 2, 0).color(255,0,0,128).endVertex(); b.vertex(w + 8, h / 2, 0).color(255,0,0,128).endVertex();
                b.vertex(w + 8, -8, 0).color(255,0,0,128).endVertex(); b.vertex(-8,-8,0).color(255,0,0,128).endVertex();
                BufferUploader.drawWithShader(b.end()); return handles[0];
            });
        });
        ResourceLocation id = new ResourceLocation("test", "static");
        api.getMethod("registerStatic", ResourceLocation.class, factory).invoke(null, id, callback);
        CompoundTag snapshot = new CompoundTag(), extensions = new CompoundTag(), data = new CompoundTag(); data.putString("Model", "test"); extensions.put(id.toString(), data); snapshot.put("CNPCPlusPreviewExtensions", extensions);
        Object preview = api.getMethod("prepare", Object.class, CompoundTag.class).invoke(null, new Object(), snapshot);
        var constructor = view.getConstructor(Graphics.class, int.class,int.class,int.class,int.class,int.class);
        Method render = preview.getClass().getMethod("render", view), close = preview.getClass().getMethod("close");
        Graphics graphics = new Graphics(INSTANCE, null);
        Object frame = constructor.newInstance(graphics, 8,8,16,16,37);
        background();
        RenderSystem.enableScissor(10, 0, 40, 64); RenderSystem.enableDepthTest(); RenderSystem.depthFunc(GL_GREATER); RenderSystem.depthMask(false);
        var before = state(); render.invoke(preview, frame); check(before.equals(state()), "cache miss leaked GL state");
        pixel(12,52,128,0,127); pixel(8,52,0,0,255); pixel(12,44,0,0,255); pixel(25,52,0,0,255);
        for (int i = 0; i < 8; i++) render.invoke(preview, frame);
        check(prepared[0] == 1 && rendered[0] == 1, "cache hit rendered model again");
        frame = constructor.newInstance(graphics, 8,8,20,16,95); render.invoke(preview, frame);
        check(rendered[0] == 2 && prepared[0] == 1, "resize failed to rebuild texture");
        INSTANCE.window.scale = 2; render.invoke(preview, frame); check(rendered[0] == 3, "GUI scale failed to rebuild");
        invalidations.resetAll(); check(closed[0] == 1, "reload did not release renderer"); render.invoke(preview, frame);
        check(prepared[0] == 2 && rendered[0] == 4, "reload did not prepare/rebuild");
        close.invoke(preview); close.invoke(preview); check(closed[0] == 2 && !(boolean)render.invoke(preview, frame), "close not final/idempotent");
        handles[0] = false;
        Object declined = api.getMethod("prepare", Object.class, CompoundTag.class).invoke(null, new Object(), snapshot);
        int nativeBefore = fallback; render.invoke(declined, frame); render.invoke(declined, frame);
        check(fallback == nativeBefore + 2 && rendered[0] == 5, "false cached native fallback or rerendered addon"); close.invoke(declined);
    }
    private static void background() { main.bindWrite(true); RenderSystem.disableScissor(); RenderSystem.depthMask(true); RenderSystem.colorMask(true,true,true,true); RenderSystem.clearColor(0,0,1,1); RenderSystem.clear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT, false); }
    private static String state() {
        int[] viewport = new int[4], scissor = new int[4]; glGetIntegerv(GL_VIEWPORT, viewport); glGetIntegerv(GL_SCISSOR_BOX, scissor);
        return glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING) + ":" + Arrays.toString(viewport) + ":" + Arrays.toString(scissor) + ":" + glIsEnabled(GL_SCISSOR_TEST)
                + ":" + glIsEnabled(GL_DEPTH_TEST) + ":" + glGetInteger(GL_DEPTH_FUNC) + ":" + glGetBoolean(GL_DEPTH_WRITEMASK) + ":" + glIsEnabled(GL_BLEND) + ":" + glGetInteger(GL_BLEND_SRC_RGB) + ":" + glGetInteger(GL_BLEND_DST_RGB);
    }
    private static void pixel(int x,int y,int r,int g,int b) {
        ByteBuffer pixel = ByteBuffer.allocateDirect(4); glReadPixels(x,y,1,1,GL_RGBA,GL_UNSIGNED_BYTE,pixel);
        check(Math.abs(Byte.toUnsignedInt(pixel.get(0))-r)<3 && Math.abs(Byte.toUnsignedInt(pixel.get(1))-g)<3 && Math.abs(Byte.toUnsignedInt(pixel.get(2))-b)<3, "alpha/clip/orientation pixel " + x + "," + y + " = " + Byte.toUnsignedInt(pixel.get(0)) + "/" + Byte.toUnsignedInt(pixel.get(1)) + "/" + Byte.toUnsignedInt(pixel.get(2)));
    }
    private static void check(boolean valid, String message) { if (!valid) throw new AssertionError(message); }
}
