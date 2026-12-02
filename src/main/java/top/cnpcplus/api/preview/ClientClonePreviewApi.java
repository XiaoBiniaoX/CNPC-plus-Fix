package top.cnpcplus.api.preview;

import java.util.Objects;
import java.util.concurrent.ConcurrentSkipListMap;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import noppes.npcs.entity.EntityNPCInterface;
import org.joml.Quaternionf;
import org.joml.Matrix4f;
import top.cnpcplus.client.gui.SafeEntityPreview;
import top.cnpcplus.mixin.EntityPreviewDispatcherAccess;
import top.cnpcplus.perf.client.RenderResourceCaches;
import top.cnpcplus.perf.client.WeakInvalidationRegistry;
import top.cnpcplus.shader.client.PostRenderState;
import static org.lwjgl.opengl.GL33C.*;

/** Client-only registration shared by cloner catalogs, live NPC copying and summoner previews. */
public final class ClientClonePreviewApi {
    private record Registration(Factory factory, boolean cached) {}
    private static final ConcurrentSkipListMap<ResourceLocation, Registration> FACTORIES = new ConcurrentSkipListMap<>();
    private ClientClonePreviewApi() {}

    @FunctionalInterface public interface Factory {
        /** Called once per selection on the render thread. Null declines this addon and uses the next/native renderer. */
        Renderer prepare(EntityNPCInterface detachedNpc, CompoundTag visualData);
    }

    @FunctionalInterface public interface Renderer extends AutoCloseable {
        /** Draw within View's GUI bounds; true means handled, false requests native fallback. Never tick/add the NPC. */
        boolean render(View view);
        @Override default void close() {}
    }

    public record View(GuiGraphics graphics, int x, int y, int width, int height, int rotation) {
        public boolean renderNative(EntityNPCInterface npc) {
            return SafeEntityPreview.nativeDisplay(graphics, npc, width / 2, height - 8,
                    Math.min(height / 72f, width / 55f), rotation, 0, 0, x, y, false, false);
        }
    }

    public static void register(ResourceLocation id, Factory factory) {
        register(id, factory, false);
    }

    /** Fixed-angle texture preview: the renderer runs only on first display or cache invalidation. */
    public static void registerStatic(ResourceLocation id, Factory factory) {
        register(id, factory, true);
    }

    private static void register(ResourceLocation id, Factory factory, boolean cached) {
        if (FACTORIES.putIfAbsent(Objects.requireNonNull(id), new Registration(Objects.requireNonNull(factory), cached)) != null)
            throw new IllegalStateException("Duplicate clone preview renderer: " + id);
    }

    public static Preview prepare(EntityNPCInterface npc, CompoundTag snapshot) {
        CompoundTag extensions = snapshot.getCompound("CNPCPlusPreviewExtensions");
        for (var entry : FACTORIES.entrySet()) {
            if (!extensions.contains(entry.getKey().toString())) continue;
            try {
                CompoundTag visual = extensions.getCompound(entry.getKey().toString()).copy();
                Renderer renderer = entry.getValue().factory.prepare(npc, visual.copy());
                if (renderer != null) return new Preview(npc, renderer, entry.getValue(), visual);
            } catch (RuntimeException | LinkageError error) { failure(error); }
        }
        return new Preview(npc, null, null, null);
    }

    public static final class Preview implements AutoCloseable, WeakInvalidationRegistry.Resettable {
        private final EntityNPCInterface npc;
        private final Registration registration;
        private final CompoundTag visual;
        private Renderer renderer;
        private TextureTarget cache;
        private int width, height;
        private double scale;
        private boolean ready, handled, prepareAgain, closed, cacheFailed;
        private Preview(EntityNPCInterface npc, Renderer renderer, Registration registration, CompoundTag visual) {
            this.npc = npc; this.renderer = renderer; this.registration = registration; this.visual = visual;
            if (registration != null && registration.cached) RenderResourceCaches.register(this);
        }

        public boolean render(View view) {
            if (closed || view.width <= 0 || view.height <= 0) return false;
            if (registration == null || !registration.cached || cacheFailed) return renderModel(view) || view.renderNative(npc);
            var mc = Minecraft.getInstance();
            double guiScale = mc.getWindow().getGuiScale();
            view.graphics.flush();
            var shader = RenderSystem.getShader();
            float[] color = RenderSystem.getShaderColor().clone();
            try (var state = new PostRenderState(mc.getMainRenderTarget())) {
                if (prepareAgain) {
                    prepareAgain = false;
                    try { renderer = registration.factory.prepare(npc, visual.copy()); }
                    catch (RuntimeException | LinkageError error) { failure(error); }
                }
                if (width != view.width || height != view.height || scale != guiScale) {
                    discardTexture(); width = view.width; height = view.height; scale = guiScale;
                }
                if (!ready) {
                    cache = new TextureTarget((int)Math.ceil(width * scale), (int)Math.ceil(height * scale), true, Minecraft.ON_OSX);
                    cache.setClearColor(0, 0, 0, 0);
                    cache.clear(Minecraft.ON_OSX); cache.bindWrite(true);
                    RenderSystem.enableScissor(0, 0, cache.width, cache.height);
                    RenderSystem.backupProjectionMatrix();
                    var modelView = RenderSystem.getModelViewStack(); modelView.pushPose();
                    try {
                        RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0, width, height, 0, 1000, 21000), VertexSorting.ORTHOGRAPHIC_Z);
                        modelView.setIdentity(); modelView.translate(0, 0, -11000); RenderSystem.applyModelViewMatrix();
                        RenderSystem.enableBlend(); RenderSystem.defaultBlendFunc();
                        GuiGraphics graphics = new GuiGraphics(mc, mc.renderBuffers().bufferSource());
                        // A small target clips the addon, independent of the surrounding GUI scissor.
                        handled = renderModel(new View(graphics, 0, 0, width, height, 180));
                        graphics.flush();
                        ready = true;
                    } finally {
                        modelView.popPose(); RenderSystem.applyModelViewMatrix(); RenderSystem.restoreProjectionMatrix();
                    }
                }
                // Restore the original destination/viewport before drawing the cached GUI quad.
                state.restoreDestination(); state.restoreScissor(); state.beforeDraw();
                if (handled) {
                    RenderSystem.disableDepthTest(); RenderSystem.enableBlend();
                    RenderSystem.blendFuncSeparate(GL_ONE, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
                    RenderSystem.setShader(GameRenderer::getPositionTexShader);
                    RenderSystem.setShaderColor(1, 1, 1, 1); RenderSystem.setShaderTexture(0, cache.getColorTextureId());
                    var matrix = view.graphics.pose().last().pose();
                    var buffer = Tesselator.getInstance().getBuilder();
                    buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
                    buffer.vertex(matrix, view.x, view.y + view.height, 0).uv(0, 0).endVertex();
                    buffer.vertex(matrix, view.x + view.width, view.y + view.height, 0).uv(1, 0).endVertex();
                    buffer.vertex(matrix, view.x + view.width, view.y, 0).uv(1, 1).endVertex();
                    buffer.vertex(matrix, view.x, view.y, 0).uv(0, 1).endVertex();
                    BufferUploader.drawWithShader(buffer.end());
                }
            } catch (RuntimeException | LinkageError error) {
                failure(error);
                try (var state = new PostRenderState(mc.getMainRenderTarget())) { discardTexture(); releaseRenderer(); }
                cacheFailed = true;
            } finally {
                RenderSystem.setShader(() -> shader);
                RenderSystem.setShaderColor(color[0], color[1], color[2], color[3]);
            }
            return handled && !cacheFailed || view.renderNative(npc);
        }

        private boolean renderModel(View view) {
            if (renderer == null) return false;
            var dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
            var camera = new Quaternionf(dispatcher.cameraOrientation());
            boolean shadow = ((EntityPreviewDispatcherAccess)dispatcher).cnpcplus$renderShadow();
            var modelView = RenderSystem.getModelViewStack();
            view.graphics.pose().pushPose(); modelView.pushPose();
            boolean handled = false;
            try { handled = renderer.render(view); }
            catch (RuntimeException | LinkageError error) { failure(error); releaseRenderer(); }
            finally {
                try { view.graphics.flush(); }
                finally {
                    view.graphics.pose().popPose(); modelView.popPose(); RenderSystem.applyModelViewMatrix();
                    dispatcher.setRenderShadow(shadow); dispatcher.overrideCameraOrientation(camera);
                    RenderSystem.setShaderColor(1, 1, 1, 1); Lighting.setupFor3DItems();
                }
            }
            return handled;
        }

        @Override public void close() {
            if (closed) return;
            closed = true;
            if (registration != null && registration.cached) {
                try (var state = new PostRenderState(Minecraft.getInstance().getMainRenderTarget())) { releaseRenderer(); discardTexture(); }
            } else releaseRenderer();
        }

        private void releaseRenderer() {
            Renderer released = renderer; renderer = null;
            if (released != null) try { released.close(); }
            catch (RuntimeException | LinkageError error) { failure(error); }
        }

        private void discardTexture() {
            if (cache != null) cache.destroyBuffers();
            cache = null; ready = false;
        }

        @Override public void cnpcyouhua$resetRenderCache() {
            if (closed) return;
            try (var state = new PostRenderState(Minecraft.getInstance().getMainRenderTarget())) { releaseRenderer(); discardTexture(); }
            prepareAgain = true; cacheFailed = false;
        }
    }

    private static void failure(Throwable error) {
        org.slf4j.LoggerFactory.getLogger("cnpcplus").warn("[preview] addon renderer failed; using native renderer", error);
    }
}
