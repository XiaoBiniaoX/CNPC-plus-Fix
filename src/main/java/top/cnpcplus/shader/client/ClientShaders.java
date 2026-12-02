package top.cnpcplus.shader.client;

import com.google.gson.*;
import com.mojang.blaze3d.pipeline.*;
import com.mojang.blaze3d.shaders.Uniform;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import java.io.*;
import java.util.*;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import org.joml.Matrix4f;
import top.cnpcplus.mixin.ShaderPostChainAccess;
import top.cnpcplus.mixin.ShaderEffectInstanceAccess;
import top.cnpcplus.shader.*;
import top.cnpcplus.shader.ShaderInstance;

/** All GPU objects live on the render thread. No script callback is executed here. */
public final class ClientShaders {
    public static ShaderManager MANAGER = new ShaderManager();
    public static final ShaderController CONTROLLER = ShaderController.localController();
    private static final Map<String, Gpu> LOADED = new LinkedHashMap<>();
    private static final ShaderLoadFailureCache FAILED = new ShaderLoadFailureCache();
    private static final Map<String, ShaderController> OBJECTS = new HashMap<>();
    private static final Map<String, ResourceLocation> SAMPLER_RESOURCES = new HashMap<>();
    private static final PostPipeline POST_PIPELINE = new PostPipeline();
    private static final List<Gpu> RETIRED = new ArrayList<>();
    private static boolean resetPostResources;
    private static Object world;
    private static ShaderInstance currentPost;
    private static PostRenderState postState;
    private static float partial;
    private static Vec3 postCamera;
    private static Matrix4f pendingView, pendingProjection;
    private static Vec3 pendingCamera;
    private static float pendingPartial;
    private static final Matrix4f worldViewProjection = new Matrix4f(), inverseWorldViewProjection = new Matrix4f();
    private ClientShaders() {}

    private static final class Gpu implements AutoCloseable {
        PostChain post;
        final Map<VertexFormat, net.minecraft.client.renderer.ShaderInstance> render = new HashMap<>();
        int width, height;
        @Override public void close() { if (post != null) post.close(); render.values().forEach(net.minecraft.client.renderer.ShaderInstance::close); }
    }
    public static boolean isLoaded(String id) { return LOADED.containsKey(id); }
    public static String[] loaded() { return LOADED.keySet().toArray(String[]::new); }
    public static boolean load(String id) {
        RenderSystem.assertOnRenderThread();
        if (isLoaded(id)) return true;
        if (FAILED.contains(id)) return false;
        ShaderDefinition definition = MANAGER.get(id);
        Minecraft mc = Minecraft.getInstance();
        Gpu gpu = new Gpu();
        // Explicit API preloads are synchronous, but cannot leak allocation state
        // into whichever game pipeline happens to be active at the call site.
        try (PostRenderState state = postState == null ? new PostRenderState(mc.getMainRenderTarget()) : null) {
            disposeRetired();
            try {
                if (LOADED.size() >= 32) {
                    for (String old : new ArrayList<>(LOADED.keySet())) if (unload(old)) break;
                    if (LOADED.size() >= 32) throw new IllegalStateException("At most 32 loaded shader effects");
                }
                if (definition.type.equals("POST")) {
                    // Bound resource-pack target allocation before vanilla PostChain allocates GPU memory.
                    try (Reader reader = mc.getResourceManager().getResourceOrThrow(ResourceLocation.parse(definition.shaderResource)).openAsReader()) {
                        JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                        JsonArray targets = json.has("targets") ? json.getAsJsonArray("targets") : new JsonArray();
                        long bytes = 0;
                        if (targets.size() > 4) throw new IllegalArgumentException("At most 4 temporary shader targets");
                        for (JsonElement target : targets) {
                            int w = mc.getMainRenderTarget().width, h = mc.getMainRenderTarget().height;
                            if (target.isJsonObject()) {
                                JsonObject value = target.getAsJsonObject();
                                if (value.has("width")) w = value.get("width").getAsInt();
                                if (value.has("height")) h = value.get("height").getAsInt();
                            }
                            if (w < 1 || h < 1 || w > 8192 || h > 8192) throw new IllegalArgumentException("Invalid shader target dimensions");
                            bytes += (long)w * h * 8;
                        }
                        if (bytes > 268435456L) throw new IllegalArgumentException("Shader targets exceed 256 MiB");
                    }
                    RenderTarget scriptTarget = POST_PIPELINE.target(mc.getMainRenderTarget().width, mc.getMainRenderTarget().height);
                    gpu.post = new PostChain(mc.getTextureManager(), new ScriptShaderResources(mc.getResourceManager()),
                            scriptTarget, ResourceLocation.parse(definition.shaderResource));
                    gpu.width = mc.getMainRenderTarget().width; gpu.height = mc.getMainRenderTarget().height;
                    resizePost(gpu, gpu.width, gpu.height);
                    for (PostPass pass : ((ShaderPostChainAccess)gpu.post).cnpcplus$passes()) {
                        if (pass.inTarget.getColorTextureId() == pass.outTarget.getColorTextureId())
                            throw new IllegalArgumentException("Post pass reads and writes the same color texture: " + pass.getName());
                    }
                } else {
                    gpu.render.put(DefaultVertexFormat.NEW_ENTITY, new net.minecraft.client.renderer.ShaderInstance(mc.getResourceManager(), ResourceLocation.parse(definition.shaderResource), DefaultVertexFormat.NEW_ENTITY));
                    if (definition.json.has("blockShaderResource")) gpu.render.put(DefaultVertexFormat.BLOCK,
                            new net.minecraft.client.renderer.ShaderInstance(mc.getResourceManager(), ResourceLocation.parse(definition.json.get("blockShaderResource").getAsString()), DefaultVertexFormat.BLOCK));
                }
                LOADED.put(id, gpu);
                return true;
            } catch (IOException | RuntimeException e) {
                FAILED.add(id);
                gpu.close();
                org.slf4j.LoggerFactory.getLogger("cnpcplus").error("[shader] load {}", id, e);
                return false;
            }
        }
    }
    public static boolean unload(String id) {
        if (CONTROLLER.isActive(id) || bin.cnpcplus.bard.client.BardRangeOverlay.isActive(id)
                || OBJECTS.values().stream().anyMatch(c -> c.isActive(id))) return false;
        Gpu gpu = LOADED.remove(id); if (gpu == null) return false; RETIRED.add(gpu); return true;
    }
    public static boolean reload(String id) {
        Gpu gpu = LOADED.remove(id); if (gpu != null) RETIRED.add(gpu); FAILED.remove(id); return load(id);
    }
    public static void reloadAll() {
        clear(); FAILED.clear(); MANAGER = new ShaderManager(); MANAGER.reloadDefinitions(Minecraft.getInstance().getResourceManager());
        syncCatalog();
    }
    public static void syncCatalog() {
        if (Minecraft.getInstance().getConnection() == null) return;
        if (!Minecraft.getInstance().getConnection().hasChannel(ShaderCatalogPacket.TYPE)) return;
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(new ShaderCatalogPacket("", ""));
        int count = 0;
        for (String id : MANAGER.getAll()) {
            ShaderDefinition definition = MANAGER.get(id);
            if (!definition.remote) continue;
            String json = definition.json.toString();
            if (json.length() > 12288 || count >= 128) {
                org.slf4j.LoggerFactory.getLogger("cnpcplus").error("[shader] pack catalog limit: {}", id);
                continue;
            }
            net.neoforged.neoforge.network.PacketDistributor.sendToServer(new ShaderCatalogPacket(id, json));
            count++;
        }
    }
    @SubscribeEvent public static void login(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingIn event) { syncCatalog(); }
    public static ShaderController objectController(String target) { return OBJECTS.computeIfAbsent(target, key -> ShaderController.localController(key)); }
    public static void accept(CompoundTag tag) {
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) return;
            if (world != mc.level) clear();
            world = mc.level;
            if (tag.contains("Dimension") && !tag.getString("Dimension").equals(mc.level.dimension().location().toString())) return;
            ShaderInstance instance = ShaderInstance.read(tag, MANAGER);
            if (!instance.definition.remote) throw new IllegalArgumentException("Shader is not remotely callable: " + instance.getId());
            ShaderController controller = instance.target.equals("post") ? CONTROLLER : objectController(instance.target);
            if (!instance.isActive()) controller.instances.remove(instance.token);
        else { instance.controller = controller; controller.instances.put(instance.token, instance); }
        } catch (RuntimeException e) { org.slf4j.LoggerFactory.getLogger("cnpcplus").error("[shader] receive", e); }
    }
    public static void clear() {
        bin.cnpcplus.bard.client.BardRangeOverlay.clear();
        CONTROLLER.instances.clear(); OBJECTS.clear(); RETIRED.addAll(LOADED.values()); LOADED.clear();
        SAMPLER_RESOURCES.clear();
        resetPostResources = true; currentPost = null; world = null;
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (world != mc.level) { clear(); world = mc.level; }
        if (mc.isPaused()) return;
        CONTROLLER.tick(); OBJECTS.values().removeIf(c -> { c.tick(); return c.instances.isEmpty(); });
        for (String id : loaded()) if (!CONTROLLER.isActive(id) && OBJECTS.values().stream().noneMatch(c -> c.isActive(id))) unload(id);
    }
    @SubscribeEvent public static void logout(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) { clear(); }

    /** FRAME_START: dispose GPU resources independently of script stop/tick/network callbacks. */
    public static void beginFrame() {
        pendingView = null; pendingProjection = null; pendingCamera = null;
        POST_PIPELINE.beginFrame();
        boolean releasePost = POST_PIPELINE.isAllocated() && LOADED.values().stream().noneMatch(gpu -> gpu.post != null);
        if (RETIRED.isEmpty() && !resetPostResources && !releasePost) return;
        try (PostRenderState state = new PostRenderState(Minecraft.getInstance().getMainRenderTarget())) {
            disposeRetired();
            POST_PIPELINE.retainHistories(CONTROLLER.instances.keySet());
            if (releasePost) POST_PIPELINE.close();
        }
    }

    private static void disposeRetired() {
        RETIRED.forEach(Gpu::close); RETIRED.clear();
        if (resetPostResources) { POST_PIPELINE.close(); resetPostResources = false; }
    }

    private static List<ShaderInstance> postInstances() {
        List<ShaderInstance> instances = null;
        for (ShaderInstance preview : bin.cnpcplus.bard.client.BardRangeOverlay.instances()) {
            if (!preview.isActive()) continue;
            if (FAILED.contains(preview.getId())) fail(preview, "GPU resource loading failed");
            else {
                if (instances == null) instances = new ArrayList<>();
                instances.add(preview);
            }
        }
        for (ShaderInstance instance : CONTROLLER.instances.values()) {
            if (!instance.isActive()) continue;
            if (FAILED.contains(instance.getId())) {
                // A new script/network instance must not allocate targets for a failed ID.
                fail(instance, "GPU resource loading failed");
            } else {
                if (instances == null) instances = new ArrayList<>(CONTROLLER.instances.size());
                instances.add(instance);
            }
        }
        return instances == null ? List.of() : instances;
    }

    @SubscribeEvent public static void render(net.neoforged.neoforge.client.event.RenderLevelStageEvent event) {
        if (event.getStage() != net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_LEVEL
                || postInstances().isEmpty()) return;
        pendingPartial = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        pendingView = new Matrix4f(event.getModelViewMatrix());
        pendingProjection = new Matrix4f(event.getProjectionMatrix());
        pendingCamera = event.getCamera().getPosition();
        capturePostDepth();
    }

    /** GameRenderer calls this after game post processing and before the GUI projection. */
    public static void renderPendingPost() {
        if (pendingView == null) return;
        try { renderPost(pendingPartial, pendingView, pendingProjection, pendingCamera); }
        finally { pendingView = null; pendingProjection = null; pendingCamera = null; }
    }

    private static void resizePost(Gpu gpu, int width, int height) {
        gpu.post.resize(width, height);
        // 1.21.1 post coordinates are bottom-left, unlike the GUI's negative Y.
        // Resource-pack vertices consuming ProjMat must agree with script_blit UVs.
        Matrix4f projection = new Matrix4f().setOrtho(0, width, 0, height, 0.1f, 1000);
        for (PostPass pass : ((ShaderPostChainAccess)gpu.post).cnpcplus$passes()) pass.setOrthoMatrix(projection);
    }

    /** WORLD_COMPLETE: read-only depth handoff, before vanilla post passes and GUI. */
    public static void capturePostDepth() {
        List<ShaderInstance> instances = postInstances();
        if (instances.isEmpty()) return;
        try {
            POST_PIPELINE.captureDepth(Minecraft.getInstance().getMainRenderTarget());
        } catch (RuntimeException e) {
            for (ShaderInstance instance : instances) fail(instance, "World depth capture failed: " + e);
        }
    }

    public static void renderPost(float framePartial, Matrix4f view, Matrix4f projection) {
        renderPost(framePartial, view, projection, Minecraft.getInstance().gameRenderer.getMainCamera().getPosition());
    }
    public static void renderPost(float framePartial, Matrix4f view, Matrix4f projection, Vec3 camera) {
        Minecraft mc = Minecraft.getInstance();
        List<ShaderInstance> instances = postInstances();
        if (mc.level == null || instances.isEmpty()) return;
        partial = mc.isPaused() ? 0 : framePartial;
        worldViewProjection.set(projection).mul(view);
        inverseWorldViewProjection.set(worldViewProjection).invert();
        RenderTarget main = mc.getMainRenderTarget();
        if (org.lwjgl.opengl.GL33C.glGetInteger(org.lwjgl.opengl.GL33C.GL_DRAW_FRAMEBUFFER_BINDING) != main.frameBufferId) {
            for (ShaderInstance instance : instances) fail(instance, "Script composite stage does not own the final game target");
            return;
        }
        try (PostRenderState state = new PostRenderState(main)) {
            postState = state;
            List<ShaderInstance> ready = new ArrayList<>(instances.size());
            for (ShaderInstance instance : instances) {
                if (load(instance.getId())) ready.add(instance);
                else fail(instance, "GPU resource loading failed");
            }
            if (ready.isEmpty()) return;
            postCamera = camera;
            // AFTER_GAME_POST -> SCRIPT_EFFECTS -> BEFORE_GUI. The game target is
            // only read here and receives one color copy after all private passes.
            POST_PIPELINE.captureScene(main);
            POST_PIPELINE.retainHistories(CONTROLLER.instances.keySet());
            ready.sort(Comparator.comparingInt(ShaderInstance::getPriority));
            for (ShaderInstance instance : ready) {
                currentPost = instance;
                Gpu gpu = LOADED.get(instance.getId());
                if (gpu.width != main.width || gpu.height != main.height) { resizePost(gpu, main.width, main.height); gpu.width = main.width; gpu.height = main.height; }
                POST_PIPELINE.beginEffect(instance.token, instance.textures.values().stream().anyMatch(id -> id.startsWith("cnpcplus:history")));
                try {
                    gpu.post.process(partial);
                    POST_PIPELINE.finishEffect(instance.token, !mc.isPaused() && !instance.isPaused());
                } catch (RuntimeException e) {
                    fail(instance, e.toString());
                    POST_PIPELINE.rollbackEffect();
                }
            }
            currentPost = null;
            POST_PIPELINE.present(main);
        } catch (RuntimeException e) {
            for (ShaderInstance instance : instances) fail(instance, "Script post pipeline failed: " + e);
        } finally {
            currentPost = null; postState = null; postCamera = null;
        }
    }
    private static void fail(ShaderInstance instance, String message) {
        boolean duplicate = instance.state.equals("ERROR") && instance.error.equals(message);
        instance.error = message; instance.state = "ERROR";
        if (!duplicate && !FAILED.contains(instance.getId()))
            org.slf4j.LoggerFactory.getLogger("cnpcplus").error("[shader] {} {}", instance.getId(), message);
    }
    public static int postClearMask(RenderTarget target, int mask) {
        // Only our private main has unused depth: all reads of that attachment
        // are redirected to sceneDepth(). Temporary targets keep vanilla clears.
        return currentPost != null && POST_PIPELINE.isScriptTarget(target)
                ? mask & ~org.lwjgl.opengl.GL33C.GL_DEPTH_BUFFER_BIT : mask;
    }
    /** Prepare the pass while keeping bindPost(EffectInstance) available to addon mixins. */
    public static void preparePost(PostPass pass) {
        if (currentPost == null) return;
        EffectInstance effect = pass.getEffect();
        bindPost(effect);
        ShaderEffectInstanceAccess access = (ShaderEffectInstanceAccess)effect;
        // Resolve once before outTarget.clear; auxiliary and script samplers can also
        // alias the output even when intarget and outtarget are different targets.
        for (String name : access.cnpcplus$samplerNames()) {
            var sampler = access.cnpcplus$samplers().get(name);
            if (sampler == null) continue;
            int texture = POST_PIPELINE.readTexture(sampler.getAsInt());
            if (texture != -1 && (texture == pass.outTarget.getColorTextureId() || texture == pass.outTarget.getDepthTextureId()))
                throw new IllegalArgumentException("Post sampler reads its output texture: " + pass.getName() + "/" + name);
            effect.setSampler(name, () -> texture);
        }
    }
    /** A script blit copies processed color even when the source alpha is zero. */
    public static void preparePostDraw(PostPass pass) {
        if (currentPost == null) return;
        postState.beforeDraw();
        if (pass.getName().equals("blit") || pass.getName().equals("minecraft:blit")) {
            RenderSystem.disableBlend();
            org.lwjgl.opengl.GL33C.glDisable(org.lwjgl.opengl.GL33C.GL_BLEND);
        }
    }
    /** Called before EffectInstance.apply; addons inject here after our uniforms are set. */
    public static void bindPost(EffectInstance effect) {
        if (currentPost == null) return;
        ShaderEffectInstanceAccess access = (ShaderEffectInstanceAccess)effect;
        postState.beforePass(effect, access.cnpcplus$samplerNames().size());
        bindUniforms(currentPost, effect::getUniform, partial);
        effect.safeGetUniform("WorldViewProjection").set(worldViewProjection);
        effect.safeGetUniform("InverseWorldViewProjection").set(inverseWorldViewProjection);
        Vec3 camera = postCamera;
        effect.safeGetUniform("CameraPosition").set((float)camera.x, (float)camera.y, (float)camera.z);
        Uniform relative = effect.getUniform("CameraRelativeWorldPosition");
        Uniform absolute = effect.getUniform("WorldPosition");
        if (relative != null || absolute != null) {
            Minecraft mc = Minecraft.getInstance();
            Vec3 followed = null;
            if (currentPost.followEntity != null) {
                for (var entity : mc.level.entitiesForRendering()) if (entity.getUUID().equals(currentPost.followEntity)) {
                    followed = entity.getPosition(partial).add(0, entity.getBbHeight() / 2.0, 0);
                    break;
                }
            } else if (mc.player != null && currentPost.definition.json.has("followPlayer")
                    && currentPost.definition.json.get("followPlayer").getAsBoolean()) {
                followed = mc.player.getPosition(partial).add(0, 0.9, 0);
            }
            if (absolute != null && followed != null) absolute.set((float)followed.x, (float)followed.y, (float)followed.z);
            if (relative != null) {
                Vec3 anchor = followed != null ? followed : currentPost.worldPosition(partial);
                Vec3 position = (anchor != null ? anchor : Vec3.ZERO).subtract(postCamera);
                relative.set((float)position.x, (float)position.y, (float)position.z);
            }
        }
        currentPost.textures.forEach((name, id) -> { if (!name.equals("DiffuseSampler")) effect.setSampler(name, () -> texture(id)); });
    }
    /** Retained for addons that call the previous apply hook directly. */
    public static void applyPost(PostPass pass) {
        if (currentPost != null) preparePost(pass);
        pass.getEffect().apply();
        if (currentPost != null) preparePostDraw(pass);
    }
    private static int texture(String id) {
        Minecraft mc = Minecraft.getInstance();
        if (id.equals("minecraft:main")) return currentPost == null ? mc.getMainRenderTarget().getColorTextureId() : POST_PIPELINE.sceneColor();
        if (id.equals("minecraft:depth")) return currentPost == null ? mc.getMainRenderTarget().getDepthTextureId() : POST_PIPELINE.sceneDepth();
        if (id.equals("cnpcplus:history") || id.equals("cnpcplus:history_2") || id.equals("cnpcplus:history_3")) {
            return POST_PIPELINE.history(currentPost.token, id.equals("cnpcplus:history") ? 0 : id.equals("cnpcplus:history_2") ? 1 : 2);
        }
        ResourceLocation resource = SAMPLER_RESOURCES.get(id);
        if (resource == null) {
            resource = ResourceLocation.parse(id);
            if (mc.getResourceManager().getResource(resource).isEmpty()) throw new IllegalArgumentException("Missing sampler texture " + id);
            // Dynamic scripts may cycle texture IDs indefinitely. Bound the CPU
            // cache; texture objects/GL IDs still come from TextureManager each use.
            if (SAMPLER_RESOURCES.size() >= 256) SAMPLER_RESOURCES.clear();
            SAMPLER_RESOURCES.put(id, resource);
        }
        return mc.getTextureManager().getTexture(resource).getId();
    }
    private static void bindUniforms(ShaderInstance instance, Function<String, Uniform> lookup, float framePartial) {
        float now = instance.time + (instance.isPaused() ? 0 : framePartial * instance.speed);
        instance.uniforms.forEach((name, value) -> {
            Uniform uniform = lookup.apply(name); if (uniform == null) return; // Optional in this pass or optimized out by the driver.
            float[] data = instance.animations.containsKey(name) ? instance.animations.get(name).value(now) : value;
            boolean time = name.equals("Time"), opacity = name.equals("Opacity");
            int count = time || opacity ? 1 : data.length;
            if (uniform.getCount() != count) throw new IllegalArgumentException("GPU uniform length mismatch: " + name);
            if (count == 1) {
                float scalar = time ? data[0] + now / 20 : opacity ? data[0] * instance.opacity(framePartial) : data[0];
                if (uniform.getType() <= 3) uniform.set((int)scalar); else uniform.set(scalar);
            } else if (uniform.getType() <= 3) uniform.set((int)data[0]); else uniform.set(data);
        });
    }
    public static MultiBufferSource wrap(String target, MultiBufferSource source, float framePartial) {
        ShaderController controller = OBJECTS.get(target);
        if (controller == null) return source;
        ShaderInstance instance = null;
        for (ShaderInstance candidate : controller.instances.values())
            if (candidate.isActive() && (instance == null || candidate.getPriority() > instance.getPriority())) instance = candidate;
        if (instance == null) return source;
        if (!load(instance.getId())) { fail(instance, "GPU resource loading failed"); return source; }
        return new ObjectBuffers(source, instance, Minecraft.getInstance().isPaused() ? 0 : framePartial);
    }
    public static MultiBufferSource wrapItem(ItemStack stack, MultiBufferSource source) {
        CompoundTag tag = stack.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY).copyTag();
        if (!tag.hasUUID("CNPCPlusShaderItem")) return source;
        return wrap("item:" + tag.getUUID("CNPCPlusShaderItem"), source, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true));
    }
    public static void finish(MultiBufferSource source) {
        if (source instanceof ObjectBuffers buffers) {
            try { buffers.buffers.endBatch(); }
            catch (RuntimeException e) { fail(buffers.instance, e.toString()); }
            finally { buffers.memory.close(); }
        }
    }
    private static final class ObjectBuffers implements MultiBufferSource {
        final MultiBufferSource parent;
        final ByteBufferBuilder memory = new ByteBufferBuilder(256);
        final MultiBufferSource.BufferSource buffers = MultiBufferSource.immediate(memory);
        final Map<RenderType, RenderType> types = new IdentityHashMap<>();
        final ShaderInstance instance;
        final float framePartial;
        ObjectBuffers(MultiBufferSource parent, ShaderInstance instance, float framePartial) { this.parent = parent; this.instance = instance; this.framePartial = framePartial; }
        @Override public VertexConsumer getBuffer(RenderType original) {
            var shader = LOADED.get(instance.getId()).render.get(original.format());
            if (shader == null || original.isOutline()) return parent.getBuffer(original);
            RenderType type = types.computeIfAbsent(original, key -> new RenderType("cnpcplus_shader", key.format(), key.mode(), key.bufferSize(), key.affectsCrumbling(), true, () -> {
                key.setupRenderState();
                bindUniforms(instance, shader::getUniform, framePartial);
                instance.textures.forEach((name, id) -> shader.setSampler(name, texture(id)));
                RenderSystem.setShader(() -> shader);
            }, key::clearRenderState) {});
            return buffers.getBuffer(type);
        }
    }
}
