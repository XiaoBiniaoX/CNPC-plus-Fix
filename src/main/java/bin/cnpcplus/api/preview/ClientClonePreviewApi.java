package bin.cnpcplus.api.preview;

import bin.cnpcplus.CnpcPlus;
import bin.cnpcplus.shader.client.PostRenderState;
import java.nio.IntBuffer;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentSkipListMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import noppes.npcs.client.gui.util.GuiNPCInterface;
import noppes.npcs.entity.EntityNPCInterface;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

/** Physical-client-only clone model factories. Register from the addon's client initialization. */
@SideOnly(Side.CLIENT)
public final class ClientClonePreviewApi {
    private static final class Registration {
        final Factory factory;
        final boolean cached;
        Registration(Factory factory, boolean cached) { this.factory = factory; this.cached = cached; }
    }
    private static final ConcurrentSkipListMap<ResourceLocation, Registration> FACTORIES = new ConcurrentSkipListMap<>();
    private static final Set<Preview> CACHED = Collections.newSetFromMap(new WeakHashMap<Preview, Boolean>());
    private static boolean listening;
    private ClientClonePreviewApi() { }

    @FunctionalInterface public interface Factory {
        /** Once per selection on the client thread; null tries the next matching factory. */
        Renderer prepare(EntityNPCInterface detachedNpc, NBTTagCompound visualData);
    }
    @FunctionalInterface public interface Renderer extends AutoCloseable {
        /** True handles the model; false requests the native fallback. Never tick or spawn the NPC. */
        boolean render(View view);
        @Override default void close() { }
    }

    /** GUI logical coordinates, absolute on screen; static callbacks use local x=y=0 and rotation=180. */
    public static final class View {
        public final GuiNPCInterface gui;
        public final int x, y, width, height, rotation;
        private final float zoom;
        public View(GuiNPCInterface gui, int x, int y, int width, int height, int rotation) {
            this(gui, x, y, width, height, rotation, 0);
        }
        /** Optional native zoom preserves the host's existing preview scale. Zero fits the bounds. */
        public View(GuiNPCInterface gui, int x, int y, int width, int height, int rotation, float zoom) {
            this.gui = gui; this.x = x; this.y = y; this.width = width; this.height = height;
            this.rotation = rotation; this.zoom = zoom;
        }
        public GuiNPCInterface gui() { return gui; }
        public int x() { return x; }
        public int y() { return y; }
        public int width() { return width; }
        public int height() { return height; }
        public int rotation() { return rotation; }

        /** Uses the installed entity renderer, including addon renderer replacements. */
        public boolean renderNative(EntityLivingBase npc) {
            int anchorX = x - gui.guiLeft + width / 2, anchorY = y - gui.guiTop + height - 4;
            float normalized = npc.height > 2.4F ? 2F / npc.height : 1F;
            float scale = zoom > 0 ? zoom : Math.min((height - 10) / (30F * Math.max(.01F, npc.height) * normalized),
                    (width - 8) / (30F * Math.max(.01F, npc.width) * normalized));
            int mouseX = gui.mouseX, mouseY = gui.mouseY;
            RenderManager manager = Minecraft.getMinecraft().getRenderManager();
            float cameraX = manager.playerViewX, cameraY = manager.playerViewY;
            boolean shadow = manager.isRenderShadow();
            int showName = npc instanceof EntityNPCInterface ? ((EntityNPCInterface)npc).display.getShowName() : 1;
            if (npc instanceof EntityNPCInterface) ((EntityNPCInterface)npc).display.setShowName(1);
            gui.mouseX = gui.guiLeft + anchorX;
            gui.mouseY = Math.round(gui.guiTop + anchorY - 50F * normalized * scale);
            try {
                // PostRenderState starts in 2D mode; CNPC drawNpc does not enable depth itself.
                GlStateManager.enableDepth(); GlStateManager.depthMask(true);
                gui.drawNpc(npc, anchorX, anchorY, scale, rotation);
            }
            finally {
                gui.mouseX = mouseX; gui.mouseY = mouseY;
                manager.playerViewX = cameraX; manager.playerViewY = cameraY; manager.setRenderShadow(shadow);
                if (npc instanceof EntityNPCInterface) ((EntityNPCInterface)npc).display.setShowName(showName);
            }
            return true;
        }

        private void clip() {
            Minecraft mc = Minecraft.getMinecraft();
            double sx = mc.displayWidth / (double) gui.width, sy = mc.displayHeight / (double) gui.height;
            int inset = width > 2 && height > 2 ? 1 : 0;
            int left = (int)Math.floor((x + inset) * sx), bottom = (int)Math.floor(mc.displayHeight - (y + height - inset) * sy);
            int right = (int)Math.ceil((x + width - inset) * sx), top = (int)Math.ceil(mc.displayHeight - (y + inset) * sy);
            if (GL11.glIsEnabled(GL11.GL_SCISSOR_TEST)) {
                IntBuffer box = BufferUtils.createIntBuffer(16); GL11.glGetInteger(GL11.GL_SCISSOR_BOX, box);
                left = Math.max(left, box.get(0)); bottom = Math.max(bottom, box.get(1));
                right = Math.min(right, box.get(0) + box.get(2)); top = Math.min(top, box.get(1) + box.get(3));
            }
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
            GL11.glScissor(left, bottom, Math.max(0, right - left), Math.max(0, top - bottom));
        }
    }

    public static void register(ResourceLocation id, Factory factory) { register(id, factory, false); }
    /** Fixed-angle cached texture, invalidated by selection/data/size/GUI scale or resource reload. */
    public static void registerStatic(ResourceLocation id, Factory factory) { register(id, factory, true); }
    private static void register(ResourceLocation id, Factory factory, boolean cached) {
        if (FACTORIES.putIfAbsent(Objects.requireNonNull(id, "id"), new Registration(Objects.requireNonNull(factory, "factory"), cached)) != null)
            throw new IllegalStateException("Duplicate clone preview renderer: " + id);
    }

    public static Preview prepare(EntityNPCInterface npc, NBTTagCompound snapshot) {
        NBTTagCompound extensions = snapshot.getCompoundTag(ClonePreviewApi.EXTENSIONS);
        for (Map.Entry<ResourceLocation, Registration> entry : FACTORIES.entrySet()) {
            if (!extensions.hasKey(entry.getKey().toString(), 10)) continue;
            try (PostRenderState state = new PostRenderState()) {
                if (entry.getValue().cached && !listening) {
                    listening = true;
                    ((IReloadableResourceManager)Minecraft.getMinecraft().getResourceManager()).registerReloadListener(manager -> {
                        for (Preview preview : CACHED.toArray(new Preview[0])) preview.reset();
                    });
                }
                NBTTagCompound visual = extensions.getCompoundTag(entry.getKey().toString()).copy();
                Renderer renderer = entry.getValue().factory.prepare(npc, visual.copy());
                if (renderer != null) return new Preview(npc, renderer, entry.getValue(), visual);
            } catch (RuntimeException | LinkageError error) { failure(error); }
        }
        return new Preview(npc, null, null, null);
    }

    public static final class Preview implements AutoCloseable {
        private final EntityNPCInterface npc;
        private final Registration registration;
        private final NBTTagCompound visual;
        private Renderer renderer;
        private Framebuffer cache;
        private int width, height;
        private double scaleX, scaleY;
        private boolean ready, handled, prepareAgain, closed, cacheFailed;
        private Preview(EntityNPCInterface npc, Renderer renderer, Registration registration, NBTTagCompound visual) {
            this.npc = npc; this.renderer = renderer; this.registration = registration; this.visual = visual;
            if (registration != null && registration.cached) CACHED.add(this);
        }

        public boolean render(View view) {
            if (closed || view.width <= 0 || view.height <= 0) return false;
            GuiNPCInterface.drawRect(view.x, view.y, view.x + view.width, view.y + view.height, 0xFF000000);
            if (prepareAgain) {
                prepareAgain = false;
                try (PostRenderState state = new PostRenderState()) { renderer = registration.factory.prepare(npc, visual.copy()); }
                catch (RuntimeException | LinkageError error) { failure(error); }
            }
            if (registration != null && registration.cached && !cacheFailed && OpenGlHelper.isFramebufferEnabled()) {
                try { cache(view); }
                catch (RuntimeException | LinkageError error) {
                    failure(error);
                    try (PostRenderState state = new PostRenderState()) { discardTexture(); releaseRenderer(); }
                    cacheFailed = true;
                }
            }
            try (PostRenderState state = new PostRenderState()) {
                state.restoreScissor(); view.clip();
                if (ready && !cacheFailed) {
                    if (handled) {
                        OpenGlHelper.glUseProgram(0);
                        GlStateManager.disableLighting(); GlStateManager.disableDepth(); GlStateManager.disableAlpha();
                        GlStateManager.enableBlend(); GlStateManager.tryBlendFuncSeparate(1, 771, 1, 771);
                        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit); GlStateManager.enableTexture2D();
                        GlStateManager.bindTexture(cache.framebufferTexture); GlStateManager.color(1, 1, 1, 1);
                        BufferBuilder buffer = Tessellator.getInstance().getBuffer();
                        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
                        buffer.pos(view.x, view.y + view.height, 0).tex(0, 0).endVertex();
                        buffer.pos(view.x + view.width, view.y + view.height, 0).tex(1, 0).endVertex();
                        buffer.pos(view.x + view.width, view.y, 0).tex(1, 1).endVertex();
                        buffer.pos(view.x, view.y, 0).tex(0, 1).endVertex();
                        Tessellator.getInstance().draw();
                    }
                    return handled || view.renderNative(npc);
                }
                return renderModel(view) || view.renderNative(npc);
            }
        }

        private void cache(View view) {
            Minecraft mc = Minecraft.getMinecraft();
            double sx = mc.displayWidth / (double)view.gui.width, sy = mc.displayHeight / (double)view.gui.height;
            try (PostRenderState state = new PostRenderState()) {
                if (width != view.width || height != view.height || scaleX != sx || scaleY != sy) {
                    discardTexture(); width = view.width; height = view.height; scaleX = sx; scaleY = sy;
                }
                if (ready) return;
                GlStateManager.depthMask(true);
                cache = new Framebuffer((int)Math.ceil(width * sx), (int)Math.ceil(height * sy), true);
                cache.setFramebufferColor(0, 0, 0, 0); cache.framebufferClear(); cache.bindFramebuffer(true);
                GlStateManager.matrixMode(GL11.GL_PROJECTION); GlStateManager.loadIdentity();
                GlStateManager.ortho(0, width, height, 0, 1000, 21000);
                GlStateManager.matrixMode(GL11.GL_MODELVIEW); GlStateManager.loadIdentity(); GlStateManager.translate(0, 0, -11000);
                int insetX = (int)Math.ceil(scaleX), insetY = (int)Math.ceil(scaleY);
                GL11.glEnable(GL11.GL_SCISSOR_TEST);
                GL11.glScissor(insetX, insetY, Math.max(0, cache.framebufferWidth - insetX * 2),
                        Math.max(0, cache.framebufferHeight - insetY * 2));
                GlStateManager.enableBlend(); GlStateManager.tryBlendFuncSeparate(770, 771, 1, 771);
                handled = renderModel(new View(view.gui, 0, 0, width, height, 180, view.zoom));
                ready = true;
            }
        }

        private boolean renderModel(View view) {
            if (renderer == null) return false;
            RenderManager manager = Minecraft.getMinecraft().getRenderManager();
            float cameraX = manager.playerViewX, cameraY = manager.playerViewY;
            boolean shadow = manager.isRenderShadow();
            try (PostRenderState state = new PostRenderState()) {
                state.restoreScissor();
                GlStateManager.enableDepth(); GlStateManager.depthMask(true);
                return renderer.render(view);
            }
            catch (RuntimeException | LinkageError error) { failure(error); releaseRenderer(); return false; }
            finally { manager.playerViewX = cameraX; manager.playerViewY = cameraY; manager.setRenderShadow(shadow); }
        }
        private void releaseRenderer() {
            Renderer released = renderer; renderer = null;
            if (released != null) try { released.close(); }
            catch (RuntimeException | LinkageError error) { failure(error); }
        }
        private void discardTexture() {
            if (cache != null) cache.deleteFramebuffer();
            cache = null; ready = false;
        }
        private void reset() {
            if (closed) return;
            try (PostRenderState state = new PostRenderState()) { releaseRenderer(); discardTexture(); }
            prepareAgain = true; cacheFailed = false;
        }
        @Override public void close() {
            if (closed) return;
            closed = true; CACHED.remove(this);
            try (PostRenderState state = new PostRenderState()) { releaseRenderer(); discardTexture(); }
        }
    }

    private static void failure(Throwable error) {
        CnpcPlus.LOGGER.warn("[preview] addon renderer failed; using native renderer", error);
    }
}
