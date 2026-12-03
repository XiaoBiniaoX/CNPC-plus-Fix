package bin.cnpcplus.config;

import net.minecraftforge.common.config.Configuration;

import java.io.File;

public class CnpcPlusConfig {
    public static String recipeFuzzyMatchRules = "tacz:modern_kinetic_gun|GunId;slashblade:slashblade|";

    private static Configuration config;
    private static File configFile;
    private static long lastModified;

    public static boolean isTargetSearchOptimized() {
        return config == null || config.getBoolean("npcTargetSearchOptimize", "performance", true,
                "Skip impossible NPC target searches and avoid full candidate sorting; keep CNPC random search frequency");
    }

    public static void init(File file) {
        configFile = file;
        config = new Configuration(file);
        load();
    }

    public static void load() {
        if (config == null) return;
        config.load();
        recipeFuzzyMatchRules = config.getString(
                "recipeFuzzyMatchRules",
                "recipe",
                "tacz:modern_kinetic_gun|GunId;slashblade:slashblade|",
                "Format: itemId|field1,field2;itemId2|fieldA  (ignoreDamage=config fuzzy)"
        );
        config.getBoolean(
                "craftingViewEnabled",
                "craftingview",
                true,
                "Show the crafting recipe sidebar on carpentry bench / workbench"
        );
        config.getFloat("BardVolume", "bard", 1.0F, 0.0F, 1.0F,
                "Bard music volume multiplier (0.0-1.0)");
        config.getInt("BardWatchdogSeconds", "bard", 300, 1, 3600,
                "Watchdog seconds: force-switch a bard song that plays longer than this");
        config.getBoolean("interactPassthrough", "interact", true,
                "Let held items (bow, food, potion) still work when the crosshair is on an NPC that has nothing to interact with");
        config.getBoolean("RealArmorEnabled", "realarmor", false,
                "Apply equipped NPC armor and toughness without durability loss (server authoritative)");
        config.getBoolean("RealArmorOverrideCompanion", "realarmor", false,
                "Also replace the companion role's original armor calculation");
        config.getInt("MaxHiredNpcs", "follower", 30, 1, 10000,
                "Maximum number of NPCs a single player may hire (1-10000)");
        config.getString("HireLimitMessage", "follower", "你雇佣的人过多",
                "Message shown when the player tries to hire beyond MaxHiredNpcs");
        config.getInt("FollowerTeleportRange", "follower", 32, 0, 256,
                "Teleport a following NPC to its owner when farther than this many blocks (0 = off)");
        config.getBoolean("returnHomeSmoothArrival", "ai", true,
                "Walk the last steps back to the start point instead of pausing and teleporting when almost there");
        config.getFloat("returnHomeArrivalTolerance", "ai", 3.0F, 0.5F, 32.0F,
                "Horizontal distance (blocks) within which the return-to-start teleport is suppressed");
        config.getInt("returnHomeTimeoutSeconds", "ai", 30, 1, 3600,
                "Seconds before an npc that cannot reach its start point is teleported there (vanilla: 30)");
        config.getInt("traderMarketCacheMode", "performance", 1, 0, 2,
                "Trader market file cache: 0=off (vanilla), 1=validate by timestamp+size, 2=memory only");
        config.getInt("farmerScanRange", "performance", 8, 2, 16,
                "Farmer job block scan range (vanilla: 16). Volume scales with the cube of this value");
        config.getInt("farmerScanSlices", "performance", 4, 1, 16,
                "Split the farmer block scan across this many ticks to avoid a single-frame spike");
        config.getInt("npcHurtScanRange", "performance", 16, 4, 32,
                "Horizontal range for the faction-defend scan when an npc is hurt (vanilla: 32)");
        config.getInt("npcHurtScanCooldown", "performance", 20, 0, 200,
                "Minimum ticks between two faction-defend scans on the same npc, limits AoE chain storms");
        config.getBoolean("npcRetargetCloser", "performance", true,
                "Let an npc already in combat switch to a closer attacker instead of locking onto the first target");
        config.getBoolean("npcTargetSearchOptimize", "performance", true,
                "Skip impossible NPC target searches and avoid full candidate sorting; keep CNPC random search frequency");
        config.getBoolean("keepGlobalEntityRadius", "performance", true,
                "Do not raise the global World.MAX_ENTITY_RADIUS for big npcs; compensate locally instead");
        config.getInt("getsAttackedScanRange", "performance", 12, 4, 16,
                "Range for the faction getsAttacked mob scan (vanilla: 16)");
        config.getInt("borderTickInterval", "performance", 4, 1, 20,
                "Border block scan interval in ticks (vanilla: 1, i.e. every tick)");
        config.getBoolean("lazyItemStackWrapper", "performance", true,
                "Allocate item wrapper sub-objects on first use instead of for every ItemStack");
        config.getBoolean("skipUnusedCollideEvents", "performance", true,
                "Skip building npc collide events when no script and no listener consumes them");
        config.getBoolean("pruneCombatAggressors", "performance", true,
                "Drop invalid entries from the npc aggressor table instead of keeping them forever");
        config.getBoolean("urlSkinDiskCache", "performance", true,
                "Cache downloaded url skins on disk and stop retrying forever after repeated failures");
        config.getBoolean("ponySkinFixDeadBranch", "performance", false,
                "Also fix the discarded color comparison in the pony skin check (option C, changes pegasus/unicorn detection)");
        config.getBoolean("skirtDistanceLod", "performance", true,
                "Reduce skirt segments for distant npcs");
        config.getBoolean("dataTimersOptimize", "performance", true,
                "Skip the per-npc timer list copy every tick when the npc has no active timers");
        config.getBoolean("waypointScanOptimize", "performance", true,
                "Use one AABB query for waypoint location checks instead of two queries with list diffing");
        config.getBoolean("schematicBuildSpread", "performance", true,
                "Spread schematic building across ticks and skip the idle half of the two-pass scan");
        config.getBoolean("farmerDedupOptimized", "performance", true,
                "Dedup farmer tracked blocks with a hash set instead of linear list scans");
        config.getBoolean("textRenderOptimize", "performance", true,
                "Memoize script editor line formatting and skip the per-frame line list copy (client)");
        config.getFloat("nameRenderDistance", "performance", 16.0F, 0.0F, 256.0F,
                "Max distance (blocks) to render npc name plates (client). 0 = original (~22.6)");
        config.getFloat("nameTitleDistance", "performance", 12.0F, 0.0F, 256.0F,
                "Max distance (blocks) to render the <title> line above npc names (client). 0 = hide titles");
        config.getInt("playerDataAutoSaveSeconds", "playerdata", 300, 0, 86400,
                "Seconds between automatic CNPC player data saves (quests/dialogs/transports). 0 = off");
        config.getBoolean("InventoryFactionTab", "client", true,
                "Show CNPC faction tab in survival inventory; Quest Log opened by its key is unchanged");
        config.getBoolean("InventoryQuestTab", "client", true,
                "Show CNPC quest tab in survival inventory; Quest Log opened by its key is unchanged");
        config.getBoolean("IndependentRespawnClock", "respawn", true,
                "Persist an independent in-game respawn clock that advances each server world tick regardless of doDaylightCycle; off restores wall-time countdowns");
        config.getBoolean("WandNpcHitboxes", "client", true,
                "Show actual NPC collision boxes within 30 blocks while holding an NPC, clone or script wand");
        config.getBoolean("BardWandRange", "client", true,
                "Show bard start/stop range grids while holding an NPC, clone or script wand");
        if (config.hasChanged()) {
            config.save();
        }
        lastModified = configFile.lastModified();
    }

    /** Reload file edits when opening the inventory; no watcher thread or restart required. */
    public static void refreshInventoryOptions() {
        if (configFile != null && configFile.lastModified() != lastModified) load();
    }

    public static boolean showInventoryFactionTab() {
        return config == null || config.getBoolean("InventoryFactionTab", "client", true,
                "Show CNPC faction tab in survival inventory; Quest Log opened by its key is unchanged");
    }

    public static boolean showInventoryQuestTab() {
        return config == null || config.getBoolean("InventoryQuestTab", "client", true,
                "Show CNPC quest tab in survival inventory; Quest Log opened by its key is unchanged");
    }

    public static Configuration getConfig() {
        return config;
    }

    public static boolean independentRespawnClock() {
        return config == null || config.getBoolean("IndependentRespawnClock", "respawn", true,
                "Persist an independent in-game respawn clock that advances each server world tick regardless of doDaylightCycle; off restores wall-time countdowns");
    }
    public static boolean wandNpcHitboxes() {
        return config == null || config.getBoolean("WandNpcHitboxes", "client", true,
                "Show actual NPC collision boxes within 30 blocks while holding an NPC, clone or script wand");
    }

    public static boolean bardWandRange() {
        return config == null || config.getBoolean("BardWandRange", "client", true,
                "Show bard start/stop range grids while holding an NPC, clone or script wand");
    }

    public static boolean isRealArmorEnabled() {
        return config != null && config.getBoolean("RealArmorEnabled", "realarmor", false,
                "Apply equipped NPC armor and toughness without durability loss (server authoritative)");
    }

    public static boolean isRealArmorOverrideCompanion() {
        return config != null && config.getBoolean("RealArmorOverrideCompanion", "realarmor", false,
                "Also replace the companion role's original armor calculation");
    }

    public static int getMaxHiredNpcs() {
        return config == null ? 30 : config.getInt("MaxHiredNpcs", "follower", 30, 1, 10000,
                "Maximum number of NPCs a single player may hire (1-10000)");
    }

    public static String getHireLimitMessage() {
        return config == null ? "你雇佣的人过多"
                : config.getString("HireLimitMessage", "follower", "你雇佣的人过多",
                        "Message shown when the player tries to hire beyond MaxHiredNpcs");
    }

    public static int getFollowerTeleportRange() {
        return config == null ? 32 : config.getInt("FollowerTeleportRange", "follower", 32, 0, 256,
                "Teleport a following NPC to its owner when farther than this many blocks (0 = off)");
    }

    public static void save() {
        if (config != null) {
            config.save();
        }
    }

    public static String getRecipeFuzzyMatchRules() {
        return recipeFuzzyMatchRules;
    }

    /** Hot-reloadable: reads live from the Configuration object. */
    public static boolean isCraftingViewEnabled() {
        return config == null || config.getBoolean("craftingViewEnabled", "craftingview", true,
                "Show the crafting recipe sidebar on carpentry bench / workbench");
    }

    /** Bard music volume multiplier (0.0-1.0), applies to bard playlist playback. */
    public static float getBardVolume() {
        return config == null ? 1.0F : config.getFloat("BardVolume", "bard", 1.0F, 0.0F, 1.0F,
                "Bard music volume multiplier (0.0-1.0)");
    }

    public static void setBardVolume(float volume) {
        if (config == null) return;
        float value = Math.max(0.0F, Math.min(1.0F, volume));
        config.get("bard", "BardVolume", 1.0D, "Bard music volume multiplier (0.0-1.0)").set(value);
        config.save();
    }

    /** Watchdog: force-switch a bard song that plays longer than this (seconds). */
    public static int getBardWatchdogSeconds() {
        return config == null ? 300 : config.getInt("BardWatchdogSeconds", "bard", 300, 1, 3600,
                "Watchdog seconds: force-switch a bard song that plays longer than this");
    }

    /**
     * 准星对着「没有任何交互内容」的 NPC 时，是否放行手持物品的右键使用。
     *
     * 开关留在这里是为了万一与其他改右键的 mod 冲突时能直接关掉，
     * 而不必回退整个版本。
     */
    public static boolean isInteractPassthroughEnabled() {
        return config == null || config.getBoolean("interactPassthrough", "interact", true,
                "Let held items (bow, food, potion) still work when the crosshair is on an NPC that has nothing to interact with");
    }

    /**
     * 返回起点时，快到了是否走完最后一段而不是停顿 + 瞬移。
     *
     * 关掉即恢复原版行为，便于出问题时对照。
     */
    public static boolean isReturnHomeSmoothArrival() {
        return config == null || config.getBoolean("returnHomeSmoothArrival", "ai", true,
                "Walk the last steps back to the start point instead of pausing and teleporting when almost there");
    }

    /**
     * 抑制返回起点瞬移的水平距离容差（格）。
     *
     * 超出这个距离仍然瞬移 —— 那种情况是真卡住（卡墙里、掉洞里、地形不可达），
     * 保底机制不能拆。
     */
    public static float getReturnHomeArrivalTolerance() {
        return config == null ? 3.0F : config.getFloat("returnHomeArrivalTolerance", "ai",
                3.0F, 0.5F, 32.0F,
                "Horizontal distance (blocks) within which the return-to-start teleport is suppressed");
    }

    /**
     * 返回起点的超时瞬移时间（秒）。
     *
     * 原版是 {@code EntityAIReturn.MaxTotalTicks = 600} ticks，即 **30 秒**
     * （哈基彬印象里的「1 分钟左右」偏大）。这里保持原版默认值，
     * 只是让它可以在 cfg 里改。
     */
    public static int getReturnHomeTimeoutSeconds() {
        return config == null ? 30 : config.getInt("returnHomeTimeoutSeconds", "ai",
                30, 1, 3600,
                "Seconds before an npc that cannot reach its start point is teleported there (vanilla: 30)");
    }

    /** 超时瞬移的 tick 阈值，直接换算自 {@link #getReturnHomeTimeoutSeconds()}。 */
    public static int getReturnHomeTimeoutTicks() {
        return getReturnHomeTimeoutSeconds() * 20;
    }

    // ------------------------------------------------------------ 性能优化开关
    //
    // 全部集中在 performance 分类下，每一项都能单独关掉退回原版行为。
    // 这是刻意的：性能改动一旦出问题，用户改 cfg 就能撤回，不必回退整个版本。

    /**
     * 商人市场文件缓存模式（性能问题 6）。
     *
     * 0 = 关闭（原版行为，每次交互读盘 + 解析）
     * 1 = 时间戳 + 文件长度校验（默认）
     * 2 = 纯内存不校验（最快，但外部改文件不生效）
     *
     * 哈基彬要求「留接口可以随时撤回」，这就是那个接口。
     */
    public static int getTraderMarketCacheMode() {
        return config == null ? 1 : config.getInt("traderMarketCacheMode", "performance", 1, 0, 2,
                "Trader market file cache: 0=off (vanilla), 1=validate by timestamp+size, 2=memory only");
    }

    /** 农夫扫描半径（性能问题 2）。原版 16，体积按立方增长。 */
    public static int getFarmerScanRange() {
        return config == null ? 8 : config.getInt("farmerScanRange", "performance", 8, 2, 16,
                "Farmer job block scan range (vanilla: 16). Volume scales with the cube of this value");
    }

    /** 农夫扫描分摊到多少 tick（性能问题 2 的分摊要求）。 */
    public static int getFarmerScanSlices() {
        return config == null ? 4 : config.getInt("farmerScanSlices", "performance", 4, 1, 16,
                "Split the farmer block scan across this many ticks to avoid a single-frame spike");
    }

    /** NPC 受伤后阵营求援扫描的水平半径（性能问题 4）。原版 32。 */
    public static int getNpcHurtScanRange() {
        return config == null ? 16 : config.getInt("npcHurtScanRange", "performance", 16, 4, 32,
                "Horizontal range for the faction-defend scan when an npc is hurt (vanilla: 32)");
    }

    /** 同一 NPC 两次求援扫描的最小间隔 tick（性能问题 4，防 AOE 连锁）。 */
    public static int getNpcHurtScanCooldown() {
        return config == null ? 20 : config.getInt("npcHurtScanCooldown", "performance", 20, 0, 200,
                "Minimum ticks between two faction-defend scans on the same npc, limits AoE chain storms");
    }

    /** 战斗中是否允许换到更近的攻击者（性能问题 4 的仇恨死逻辑）。 */
    public static boolean isNpcRetargetCloserEnabled() {
        return config == null || config.getBoolean("npcRetargetCloser", "performance", true,
                "Let an npc already in combat switch to a closer attacker instead of locking onto the first target");
    }

    /** 是否阻止大体积 NPC 抬高全局 World.MAX_ENTITY_RADIUS（性能问题 5）。 */
    public static boolean isKeepGlobalEntityRadius() {
        return config == null || config.getBoolean("keepGlobalEntityRadius", "performance", true,
                "Do not raise the global World.MAX_ENTITY_RADIUS for big npcs; compensate locally instead");
    }

    /** faction getsAttacked 扫描半径（性能问题 10）。原版 16。 */
    public static int getGetsAttackedScanRange() {
        return config == null ? 12 : config.getInt("getsAttackedScanRange", "performance", 12, 4, 16,
                "Range for the faction getsAttacked mob scan (vanilla: 16)");
    }

    /** 边界方块扫描间隔 tick（性能问题 12）。原版每 tick。 */
    public static int getBorderTickInterval() {
        return config == null ? 4 : config.getInt("borderTickInterval", "performance", 4, 1, 20,
                "Border block scan interval in ticks (vanilla: 1, i.e. every tick)");
    }

    /** ItemStack wrapper 子对象是否懒分配（性能问题 11）。 */
    public static boolean isLazyItemStackWrapper() {
        return config == null || config.getBoolean("lazyItemStackWrapper", "performance", true,
                "Allocate item wrapper sub-objects on first use instead of for every ItemStack");
    }

    /** 无脚本无监听时是否跳过碰撞事件构建（性能问题 13）。 */
    public static boolean isSkipUnusedCollideEvents() {
        return config == null || config.getBoolean("skipUnusedCollideEvents", "performance", true,
                "Skip building npc collide events when no script and no listener consumes them");
    }

    /** 是否清理 CombatHandler 里的失效仇恨条目（性能问题 14）。 */
    public static boolean isPruneCombatAggressors() {
        return config == null || config.getBoolean("pruneCombatAggressors", "performance", true,
                "Drop invalid entries from the npc aggressor table instead of keeping them forever");
    }

    /** URL 皮肤是否启用落盘缓存与失败退避（性能问题 15）。 */
    public static boolean isUrlSkinDiskCache() {
        return config == null || config.getBoolean("urlSkinDiskCache", "performance", true,
                "Cache downloaded url skins on disk and stop retrying forever after repeated failures");
    }

    /**
     * 是否顺带修复 pony 皮肤检查里那个被丢弃的颜色比较（性能问题 16 的方案 C）。
     *
     * 默认关：那处 `Color.equals` + `ifeq` 跳到紧邻下一条指令，比较结果完全丢弃，
     * 属原作者的源码 bug。修了会改变 pegasus/unicorn 的判定行为，
     * 而我无法确认原意，所以交给哈基彬决定 —— 这就是他要的「口子」。
     */
    public static boolean isPonySkinFixDeadBranch() {
        return config != null && config.getBoolean("ponySkinFixDeadBranch", "performance", false,
                "Also fix the discarded color comparison in the pony skin check (option C, changes pegasus/unicorn detection)");
    }

    /** 裙摆是否按距离降段数（性能问题 17）。 */
    public static boolean isSkirtDistanceLod() {
        return config == null || config.getBoolean("skirtDistanceLod", "performance", true,
                "Reduce skirt segments for distant npcs");
    }

    /** DataTimers.update 空表短路 + 复用快照缓冲（阶段 33 / 优化 #13）。 */
    public static boolean isDataTimersOptimizeEnabled() {
        return config == null || config.getBoolean("dataTimersOptimize", "performance", true,
                "Skip the per-npc timer list copy every tick when the npc has no active timers");
    }

    /** 路径点定位扫描单次 AABB 查询（阶段 33 / 优化 #12）。 */
    public static boolean isWaypointScanOptimizeEnabled() {
        return config == null || config.getBoolean("waypointScanOptimize", "performance", true,
                "Use one AABB query for waypoint location checks instead of two queries with list diffing");
    }

    /** 蓝图建造分摊 + 预筛（阶段 33 / 优化 #1 第三部分）。 */
    public static boolean isSchematicBuildSpreadEnabled() {
        return config == null || config.getBoolean("schematicBuildSpread", "performance", true,
                "Spread schematic building across ticks and skip the idle half of the two-pass scan");
    }

    /** 农夫 trackedBlocks 哈希去重（阶段 33 / 优化 #2 遗留项）。 */
    public static boolean isFarmerDedupOptimized() {
        return config == null || config.getBoolean("farmerDedupOptimized", "performance", true,
                "Dedup farmer tracked blocks with a hash set instead of linear list scans");
    }

    /** 脚本编辑器行格式化记忆化 + 每帧行列表拷贝消除（阶段 33 / 优化 #6，客户端）。 */
    public static boolean isTextRenderOptimizeEnabled() {
        return config == null || config.getBoolean("textRenderOptimize", "performance", true,
                "Memoize script editor line formatting and skip the per-frame line list copy (client)");
    }

    /**
     * NPC 名字铭牌的最大渲染距离（格，客户端）。
     *
     * 原版 CNPC 硬编码 512.0 平方距离 ≈ 22.6 格，每个范围内 NPC 每帧
     * 2~3 次 FontRenderer.drawString（各自独立贴图绑定 + tessellator flush）。
     * 0 = 恢复原版硬编码距离。
     */
    public static double getNameRenderDistance() {
        return config == null ? 16.0D : config.getFloat("nameRenderDistance", "performance",
                16.0F, 0.0F, 256.0F,
                "Max distance (blocks) to render npc name plates (client). 0 = original (~22.6)");
    }

    /**
     * 名字上方 &lt;称号&gt; 行的最大渲染距离（格，客户端）。
     *
     * 称号行在原版里没有独立距离限制（只要名字画就画），
     * 砍掉远处称号 = 每个远处 NPC 少一次 drawString。
     * 0 = 完全不画称号。
     */
    public static double getNameTitleDistance() {
        return config == null ? 12.0D : config.getFloat("nameTitleDistance", "performance",
                12.0F, 0.0F, 256.0F,
                "Max distance (blocks) to render the <title> line above npc names (client). 0 = hide titles");
    }

    /** CNPC 玩家数据（任务/对话/传送点）自动存档间隔（秒）。0 = 关闭。默认 300s = 5 分钟。 */
    public static int getPlayerDataAutoSaveSeconds() {
        return config == null ? 300 : config.getInt("playerDataAutoSaveSeconds", "playerdata",
                300, 0, 86400,
                "Seconds between automatic CNPC player data saves (quests/dialogs/transports). 0 = off");
    }
}
