package bin.cnpcplus.bard;

import bin.cnpcplus.config.CnpcPlusConfig;
import bin.cnpcplus.bard.client.SoundSelectionPreview;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import noppes.npcs.roles.JobBard;

import java.lang.ref.WeakReference;

/**
 * 循环播放的「兜底续播器」。
 *
 * <h3>为什么必须有它</h3>
 * 循环续播原本写在 {@link bin.cnpcplus.mixin.bard.MixinJobBardClient} 的
 * {@code onLivingUpdate} 里，而那是**吟游诗人实体自己的 tick**。玩家反馈
 * 「疑似只要离得足够远，或者吟游诗人被区块卸载等因素后，bgm 就会断开不再重播」
 * 正是这个结构问题：
 * <ul>
 *   <li>客户端只 tick 加载范围内的实体。玩家走远到诗人被客户端卸载后，
 *       {@code onLivingUpdate} 根本不再被调用，续播分支永远等不到执行。</li>
 *   <li>{@link bin.cnpcplus.mixin.bard.MixinJobBardLoopDelete} 只能挡住
 *       {@code JobBard.delete()} 的**主动停歌**，挡不住「歌自然放完之后没人重播」。
 *       所以表现就是：走远那一刻还在响，这一首放完就彻底安静。</li>
 * </ul>
 * 结论：续播的驱动源不能依赖诗人实体是否还在 tick，必须挂在客户端全局 tick 上。
 *
 * <h3>与「范围内歌单切歌」如何不打架（硬约束）</h3>
 * 哈基彬明确要求循环续播「不能让激活距离内的歌单播放异常」，阶段 26 已经因为
 * 「续播分支排在 minRange 判断之前」把范围内切歌搞坏过一次。所以这里定的分工是：
 * <ul>
 *   <li><b>诗人还在 tick</b>（心跳在 1 秒内）→ 本类完全沉默，一切交给
 *       {@code MixinJobBardClient}，它已经正确区分了「范围内切歌 / 范围外续播」。</li>
 *   <li><b>诗人不再 tick</b>（卸载、移除、走出客户端加载范围）→ 才由本类接手重播。</li>
 * </ul>
 * 这样两者在时间上互斥，不存在「keeper 重播旧曲、诗人想切新曲」的竞争。
 *
 * <h3>让位规则</h3>
 * 若 MusicController 正在放**别的曲子**（另一个诗人已经接管），本类立刻清空状态退出，
 * 绝不与新的播放源抢占。
 *
 * <h3>已知限制（与原版一致，不额外补偿）</h3>
 * {@code isStreamer = true} 时原版用 RECORDS + LINEAR 衰减、坐标取诗人当时的位置，
 * 因此走远后本来就会被距离衰减到听不见 —— 这是原版音频模型决定的，不是本类的缺陷。
 * 「走远仍要听得见」实际只对 {@code isStreamer = false}（MUSIC + 无衰减）成立。
 * 若诗人实体已被回收，重播时退而使用玩家实体占位，仅用于满足 API 的 Entity 参数。
 */
@Mod.EventBusSubscriber(value = Side.CLIENT)
public final class BardLoopKeeper {

    /** 两次重播之间的最小间隔，与 MixinJobBardClient 的 500ms 防抖同源。 */
    private static final long REPLAY_COOLDOWN_MS = 500L;

    /** 超过这个时间没收到诗人心跳，就认为它不再 tick，由本类接手。 */
    private static final long HEARTBEAT_TIMEOUT_MS = 1000L;

    private static final Object LOCK = new Object();

    private static WeakReference<JobBard> job;
    private static WeakReference<Entity> npc;
    private static String song = "";
    private static boolean streamer;
    /** 记录时的循环开关快照。诗人被回收后 BardLoopStore 查不到了，只能靠它。 */
    private static boolean looping;
    private static long heartbeat;
    private static long lastReplay;

    private BardLoopKeeper() {
    }

    /**
     * 诗人每 tick 报一次到。只要还在报到，本类就不插手。
     */
    public static void heartbeat(JobBard self) {
        synchronized (LOCK) {
            if (job != null && job.get() == self) {
                heartbeat = System.currentTimeMillis();
                // 循环开关可能被 GUI 改过，顺手刷新快照。
                looping = BardLoopStore.isLooping(self);
            }
        }
    }

    /**
     * 记录「最后一次播放了什么」。由 {@code MixinJobBardClient.cnpcplus$play} 调用。
     */
    public static void record(JobBard self, String music) {
        if (self == null || music == null || music.isEmpty()) return;
        synchronized (LOCK) {
            job = new WeakReference<JobBard>(self);
            npc = new WeakReference<Entity>(self.npc);
            song = music;
            streamer = self.isStreamer;
            looping = BardLoopStore.isLooping(self);
            heartbeat = System.currentTimeMillis();
            lastReplay = System.currentTimeMillis();
        }
    }

    /** 玩家主动停歌 / 换人 / 关循环时清空，避免本类继续重播。 */
    public static void clear() {
        synchronized (LOCK) {
            job = null;
            npc = null;
            song = "";
            looping = false;
        }
    }

    /** A dead bard may only stop its own playback, including playlist entries. */
    public static void stop(JobBard self) {
        synchronized (LOCK) {
            if (job != null && job.get() == self) clear();
        }
        try {
            Class<?> type = Class.forName("noppes.npcs.client.controllers.MusicController");
            Object controller = type.getField("Instance").get(null);
            if (controller != null && type.getField("playingEntity").get(controller) == self.npc) {
                type.getMethod("stopMusic").invoke(controller);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot stop dead bard playback", e);
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;

        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null || mc.player == null || SoundSelectionPreview.isOpen()) {
            clear();
            return;
        }
        // 延迟引用 MusicController：@EventBusSubscriber 在早期扫描时不能触发客户端类加载。
        // 避免类常量/字段描述符促使 Mixin 预处理提前解析它；import 本身不会加载类。
        Object controller;
        try {
            Class<?> clazz = Class.forName("noppes.npcs.client.controllers.MusicController");
            controller = clazz.getField("Instance").get(null);
        } catch (Exception e) {
            return;
        }
        if (controller == null) return;

        String music;
        boolean isStreamer;
        Entity anchor;
        synchronized (LOCK) {
            if (song.isEmpty()) return;

            JobBard bard = job == null ? null : job.get();
            // Ordinary distance removal also sets isDead; health / the loaded corpse
            // flag distinguish death without breaking loops after chunk unloading.
            if (bard != null && (bard.npc.getHealth() <= 0.0F
                    || bard.npc.isKilled() && !bard.npc.isDead)) {
                stop(bard);
                return;
            }
            // 诗人还活着就以它的实时开关为准；已被回收则只能用快照。
            boolean loopOn = bard != null ? BardLoopStore.isLooping(bard) : looping;
            if (!loopOn) {
                clear();
                return;
            }
            // An explicit stop or a new owner invalidates this replay, even if
            // the next bard plays the same resource or its sound has just ended.
            try {
                Class<?> clazz = controller.getClass();
                Object playingResource = clazz.getField("playingResource").get(controller);
                Entity kept = npc == null ? null : npc.get();
                Object owner = clazz.getField("playingEntity").get(controller);
                if (playingResource == null || !playingResource.toString().equals(song)
                        || owner != (kept != null ? kept : mc.player)) {
                    clear();
                    return;
                }
                if (bard != null && BardRangeGuard.outsideStopRange(bard, mc.player)) {
                    stop(bard);
                    return;
                }
                // Live entity ticks handle playlist selection; the keeper only
                // resumes an unchanged owner after its heartbeat expires.
                if (System.currentTimeMillis() - heartbeat < HEARTBEAT_TIMEOUT_MS) return;
                if (System.currentTimeMillis() - lastReplay < REPLAY_COOLDOWN_MS) return;
                // 我的歌还在响，不用管。
                boolean isPlaying = (Boolean) clazz.getMethod("isPlaying", String.class).invoke(controller, song);
                if (isPlaying) return;
            } catch (Exception e) {
                return;
            }

            // BardVolume 为 0 时 SoundManager.setVolume 会直接 stopSound，
            // 此时重播会变成每 500ms 疯狂重启，直接跳过。
            if (CnpcPlusConfig.getBardVolume() <= 0.0F) return;

            music = song;
            isStreamer = streamer;
            Entity kept = npc == null ? null : npc.get();
            anchor = kept != null ? kept : mc.player;
            lastReplay = System.currentTimeMillis();
        }

        // 必须经由 MusicController：MixinSoundManager 靠
        // sound == MusicController.Instance.playing 的引用相等来识别吟游诗人的声音，
        // 自建 ISound 会让独立音量滑块失效（阶段 24 的红线）。
        // 用反射调用 playStreaming / playMusic
        try {
            Class<?> clazz = controller.getClass();
            if (isStreamer) {
                clazz.getMethod("playStreaming", String.class, Entity.class).invoke(controller, music, anchor);
            } else {
                clazz.getMethod("playMusic", String.class, Entity.class).invoke(controller, music, anchor);
            }
        } catch (Exception e) {
            // 反射失败则放弃本次重播
        }
    }
}
