package top.cnpcplus.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.world.entity.player.Player;
import noppes.npcs.CustomNpcs;
import noppes.npcs.client.controllers.MusicController;
import noppes.npcs.roles.JobBard;
import noppes.npcs.roles.JobInterface;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpcplus.bard.SongListStore;
import top.cnpcplus.bard.BardSoundGuard;

import java.util.ArrayList;
import java.util.List;

@Mixin(value = JobBard.class, remap = false)
public class MixinJobBardClient {

    @Shadow(remap = false)
    public String song;

    @Unique
    private long cnpcplus$lastPlay = 0L;

    @Unique
    private String cnpcplus$lastPicked = "";

    @Unique
    private String cnpcplus$lastSong = "";

    @Unique
    private boolean cnpcplus$lastActive = false;

    @Inject(method = "aiStep", at = @At("HEAD"), cancellable = true)
    private void cnpcplus$bardAiStep(CallbackInfo ci) {
        JobBard self = (JobBard) (Object) this;
        if (!((JobInterface) self).npc.isClientSide()) return;
        // CNPC keeps ticking the bard job on a corpse; cancel before selection or same-song handoff.
        if (self.npc.isKilled() || self.npc.isDeadOrDying() || BardSoundGuard.isSelectingSound()) {
            ci.cancel();
            return;
        }
        List<String[]> songs = SongListStore.get(self);
        boolean fallback = false;
        if (songs == null || songs.isEmpty()) {
            if (self.song.isEmpty()) {
                return;
            }
            fallback = true;
            songs = new ArrayList<>();
            songs.add(new String[]{self.song, "1"});
        }
        ci.cancel();

        Minecraft mc = Minecraft.getInstance();
        MusicController c = MusicController.Instance;
        if (c == null) return;
        SoundManager sm = mc.getSoundManager();
        Player player = CustomNpcs.proxy.getPlayer();
        if (player == null) return;

        boolean active = c.playing != null && sm.isActive(c.playing);
        boolean mine = c.playing != null && c.playingEntity == self.npc;
        boolean inStartRange = self.npc.level().getEntitiesOfClass(
                Player.class,
                self.npc.getBoundingBox().inflate(self.minRange, self.minRange / 2.0, self.minRange)
        ).contains(player);

        // 原版语义：minRange 只决定是否开始播放，不负责停止已经开始的音乐。
        // 只有开启 hasOffRange 后，玩家离开 maxRange 才停止。
        //
        // 停止判定不放在这里：玩家走远后本 NPC 会离开客户端实体加载范围，aiStep 不再被调用，
        // 写在这里的 stopMusic 永远等不到执行时机（表现就是「勾了停止距离激活也不断歌」）。
        // 判定已移到 BardRangeGuard，由 SoundEngine.tickNonPaused 每 tick 驱动。

        // 循环续播不受minRange限制；启用hasOffRange时仍由BardRangeGuard先检查停止距离。
        // 续播由BardLoopKeeper按歌单处理，避免NPC卸载后无人续播。
        boolean loop = self.isLooping;

        if (mine) {
            if (active) {
                // 歌单里已经没有当前曲（玩家删了正在播的那首）时立刻停，让下面重新选。
                if (!fallback && c.playingResource != null) {
                    String current = c.playingResource.toString();
                    boolean stillListed = false;
                    for (String[] e : songs) {
                        if (e[0].equals(current)) {
                            stillListed = true;
                            break;
                        }
                    }
                    if (!stillListed) {
                        c.stopMusic();
                        this.cnpcplus$lastSong = "";
                    } else {
                        return;
                    }
                } else {
                    return;
                }
            } else if (loop) {
                // 循环续播只交给 BardLoopKeeper：它按歌单 pick 下一首，且不依赖 NPC 仍在 tick。
                // 这里绝不能 stopMusic，否则 playingResource 被清空，keeper 无法得知刚播完的曲。
                // 也绝不能在这里重播 lastSong，那会把歌单锁死成最后一首。
                return;
            } else {
                c.stopMusic();
                this.cnpcplus$lastPlay = 0L;
                this.cnpcplus$lastPicked = "";
            }
        }

        // 尚未播放时必须进入 minRange 才能开始；离开 minRange 不会终止已在播放的音乐。
        // 切歌同样受这条约束（用户要求「切歌相关在触发距离内有效」）。
        if (!inStartRange) return;

        // 其他 NPC 正在播放：通常仍由更近者接管，避免两个诗人范围重叠时每 tick 互相抢歌。
        //
        // 3.4.0 的例外：如果旧诗人开了循环、音乐因而没有在走远后停止，但玩家已经不在
        // 旧诗人的 minRange（触发距离）内，此时走进新诗人的 minRange 就应允许新诗人接管，
        // 即使新诗人比旧诗人略远。否则旧循环曲会永远霸占播放权，违背「进入其他诗人范围
        // 应播放其他诗人音乐」的需求。
        //
        // 3.5.0 修复（2026-09-17）：距离判定加入阈值保护（3.0 格）。只有「旧诗人已不在
        // 触发范围内」或「新诗人明显更近（距离差 ≥ 3 格）」时才接管，避免交界处反复切换。
        if (c.playing != null && c.playingEntity != null && c.playingEntity != self.npc) {
            boolean oldOutsideStartRange = false;
            if (c.playingEntity instanceof noppes.npcs.entity.EntityNPCInterface oldNpc
                    && oldNpc.job instanceof JobBard oldBard) {
                oldOutsideStartRange = !oldNpc.level().getEntitiesOfClass(
                        Player.class,
                        oldNpc.getBoundingBox().inflate(oldBard.minRange,
                                oldBard.minRange / 2.0, oldBard.minRange)
                ).contains(player);
            }
            // 旧诗人仍在触发范围内时，要求新诗人「明显更近」（距离差 ≥ 3.0）才接管。
            if (!oldOutsideStartRange) {
                double oldDist = c.playingEntity.distanceTo(player);
                double newDist = self.npc.distanceTo(player);
                if (newDist >= oldDist - 3.0) return;
            }
        }

        if (active != this.cnpcplus$lastActive) {
            this.cnpcplus$lastActive = active;
        }

        String picked = fallback
                ? (BardSoundGuard.isPlayable(self.song) ? self.song : null)
                : SongListStore.pick(self, this.cnpcplus$lastSong, BardSoundGuard::isPlayable);
        if (picked == null || picked.isEmpty()) return;
        cnpcplus$play(c, self, picked);
    }

    /** 实际起播 + 记录状态。抽出来是因为循环重播与正常选曲两条路径都要用。 */
    @Unique
    private void cnpcplus$play(MusicController c, JobBard self, String song) {
        if (!BardSoundGuard.isPlayable(song)) return;
        try {
            // 同曲重合区交接：原版 JobBard.aiStep 60-64 在 isPlaying(song) 且
            // playingEntity 不是自己时，只把 playingEntity 换成（更近的）自己，
            // 不 stop 不重播。此前这里无条件 stop+play，表现为此曲在重合区
            // 「断开重播」。距离准入已在 aiStep 125-141 判过，这里只做交接。
            if (c.isPlaying(song) && c.playingEntity != self.npc) {
                c.playingEntity = self.npc;
                this.cnpcplus$lastPicked = song;
                this.cnpcplus$lastSong = song;
                this.cnpcplus$lastPlay = System.currentTimeMillis();
                try {
                    ((noppes.npcs.mixin.MusicManagerMixin) Minecraft.getInstance().getMusicManager()).nextSongDelay(12000);
                } catch (Exception ignored) {
                }
                return;
            }
            // playStreaming / playMusic 第一行都是 `if (isPlaying(music)) return;`。
            // 走进另一个诗人范围但两曲同名时，不先清掉 playingResource，起播会被静默吞掉，
            // 表现为「直接断开而不是播放 BGM」（玩家反馈：因距离关闭音乐为开、循环为关）。
            // BardLoopKeeper 已经用同一招处理「同曲续播」了，这里是夺权路径的对应处理。
            if (c.isPlaying(song)) {
                c.stopMusic();
            }
            if (!BardSoundGuard.play(c, self, song)) return;
            this.cnpcplus$lastPicked = song;
            this.cnpcplus$lastSong = song;
            this.cnpcplus$lastPlay = System.currentTimeMillis();
            try {
                ((noppes.npcs.mixin.MusicManagerMixin) Minecraft.getInstance().getMusicManager()).nextSongDelay(12000);
            } catch (Exception ignored) {
            }
        } catch (Throwable error) {
            BardSoundGuard.failed(c, song, error);
        }
    }
}
