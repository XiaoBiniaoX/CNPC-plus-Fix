package top.cnpcplus;

import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.common.world.ForgeChunkManager;
import top.cnpcplus.config.CnpcPlusServerConfig;
import top.cnpcplus.config.NpcAiOptimizerConfig;
import top.cnpcplus.config.NpcInteractionConfig;
import top.cnpcplus.follower.network.FollowerPacketHandler;
import top.cnpcplus.invpage.network.NpcInvPagePacketHandler;
import top.cnpcplus.questtrigger.ModRegistry;
import top.cnpcplus.questtrigger.network.TriggerPacketHandler;
import top.cnpcplus.linked.network.LinkedPacketHandler;
import top.cnpcplus.smelting.SmeltingMenus;
import top.cnpcplus.smelting.network.SmeltingPacketHandler;
import top.cnpcplus.trader.network.TraderPagePacketHandler;

@Mod(CnpcPlus.MOD_ID)
public class CnpcPlus {
    public static final String MOD_ID = "cnpcplus";

    public CnpcPlus() {
        if (net.minecraftforge.fml.loading.FMLEnvironment.dist == net.minecraftforge.api.distmarker.Dist.CLIENT) {
            top.cnpcplus.client.CnpcPlusClientInit.init();
        }
        // 渲染优化配置（蓝图预览/轮廓缓存/阴影上限），独立文件避免与主配置撞车。
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, CnpcPlusServerConfig.getConfig(), "cnpcplus-server.toml");
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, NpcAiOptimizerConfig.SPEC, "cnpcplus-npcfix.toml");
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, NpcInteractionConfig.SPEC, "cnpcplus-interaction.toml");
        // Better_Modlist / Forge 标准配置界面扩展点：只在物理客户端注册；
        // ConfigScreenHandler 是 net.minecraftforge.client 类，专用服务器不加载。
        ForgeChunkManager.setForcedChunkLoadingCallback(MOD_ID, (level, helper) -> {});
        top.cnpcplus.craftingview.network.PacketHandler.init();
        ModRegistry.register();
        TriggerPacketHandler.init();
        NpcInvPagePacketHandler.init();
        TraderPagePacketHandler.init();
        FollowerPacketHandler.init();
        top.cnpcplus.config.network.ConfigPacketHandler.init();
        SmeltingMenus.register();
        SmeltingPacketHandler.init();
        top.cnpcplus.smithing.SmithingMenus.register();
        top.cnpcplus.smithing.SmithingSerializers.register();
        top.cnpcplus.smithing.network.SmithingPacketHandler.init();
        // 阶段231 可视化自定义铁砧配方：不注册 Serializers（不进 RecipeManager），
        // 生效层=AnvilCraftHandler 挂 Forge AnvilUpdateEvent（下方 EVENT_BUS.register）
        top.cnpcplus.anvil.AnvilMenus.register();
        top.cnpcplus.anvil.network.AnvilPacketHandler.init();
        // 阶段232 可视化自定义掉落物配方：不注册 Serializers（不进 RecipeManager），
        // 生效层=DropCraftHandler 挂 EntityJoinLevel/Tick/Leave（服务端物品落地触发，下方注册）
        top.cnpcplus.drop.DropMenus.register();
        top.cnpcplus.drop.network.DropPacketHandler.init();
        top.cnpcplus.station.StationMenu.MENUS.register(net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext.get().getModEventBus());
        top.cnpcplus.station.StationPacket.init();
        top.cnpcplus.shader.ShaderPacket.init();
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(top.cnpcplus.shader.ShaderController.class);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(top.cnpcplus.station.StationPacket.class);
        top.cnpcplus.transport.network.TransportPacketHandler.init();
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e) ->
                        top.cnpcplus.transport.network.PacketTransportImageChunk.clearPlayer(e.getEntity().getUUID()));
        top.cnpcplus.bossbar.BossBarPacket.init();
        top.cnpcplus.wand.network.WandNpcPacket.init();
        top.cnpcplus.debug.DebugToolPacket.init();
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(net.minecraftforge.eventbus.api.EventPriority.LOWEST,
                top.cnpcplus.ai.PursuitLimit::filterTarget);
        top.cnpcplus.clone.ClonePreviewPacket.init();
        top.cnpcplus.clone.CloneEditorPacket.init();
        // 241t：版本横幅 + 传送子系统日志（确认跑的是哪一版 jar；日志在 logs/latest.log 与 CNPC 日志）
        top.cnpcplus.transport.TransportLog.banner();
        LinkedPacketHandler.init();
        top.cnpcplus.villagertrade.network.VillagerEditPacketHandler.init();
        // 熔炼配方注入时机：世界加载时 RecipeManager 的首次 apply 发生在 MinecraftServer 实例创建之前，
        // 那时读不到服务端、也就注入不了。所以在服务端启动完成后再补注入一次（/reload 由 mixin 覆盖）。
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.event.server.ServerStartedEvent e) -> {
                    top.cnpcplus.smelting.SmeltingRecipeManager.injectAll(e.getServer().getRecipeManager());
                    top.cnpcplus.smithing.SmithingRecipeManager.injectAll(e.getServer().getRecipeManager());
                    java.io.File dataDir = new java.io.File(e.getServer().getServerDirectory(), "data/cnpcplus");
                    top.cnpcplus.villagertrade.TradeDataStore.setStoragePath(
                        new java.io.File(dataDir, "villager_trades.dat"));
                });
        // 玩家数据防回退（问题2）：Clone 拷 NBT + 错峰自动保存
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(top.cnpcplus.playerdata.PlayerDataEvents.class);
        // 阶段231 铁砧配方生效层：AnvilUpdateEvent 双端 fire（客户端本地预览 + 服务端权威执行）
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(top.cnpcplus.anvil.AnvilCraftHandler.class);
        // 阶段232 掉落物配方生效层：仅服务端逻辑（ItemToss/EntityLeave + LevelTick pending驱动，
        // 玩家丢出物品落地触发合成；LevelTick 入口 pending 空集 O(1) 短路，无每实体扫描）
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(top.cnpcplus.drop.DropCraftHandler.class);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(top.cnpcplus.quest.QuestProgression.class);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(top.cnpcplus.quest.QuestDamageLedger.class);
        // 233d 掉落物粒子特效运行时（LevelTick END 队列驱动；空队列 O(1) 短路）
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(top.cnpcplus.drop.fx.runtime.DropFxEngine.class);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(top.cnpcplus.drop.fx.runtime.ProjectileFxTracker.class);
        // /cnpcplus playerdata load <player>（对齐 1.21.1，权限 level 4）
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.event.RegisterCommandsEvent e) ->
                        top.cnpcplus.command.CmdPlayerData.register(e.getDispatcher()));
        // S1：PacketNpcUpdate 实体未注册时缓存补放（客户端 tick；类仅在 Dist.CLIENT 分支内被引用，专用服务器不会加载）
        // 服务端停止时清掉配方缓存：单人切换存档后必须重读，否则会把上个存档的配方带进新世界
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.event.server.ServerStoppedEvent e) -> {
                    // 先等异步落盘线程把队列写完，再清缓存（防最后一批修改丢失）
                    top.cnpcplus.smithing.SmithingRecipeRegistry.awaitDiskPending();
                    top.cnpcplus.anvil.AnvilRecipeRegistry.awaitDiskPending();
                    top.cnpcplus.drop.DropRecipeRegistry.awaitDiskPending();
                    top.cnpcplus.craftingview.RecipeDiskWrites.awaitPending();
                    top.cnpcplus.smelting.SmeltingRecipeRegistry.clearCache();
                    top.cnpcplus.smithing.SmithingRecipeRegistry.clearCache();
                    top.cnpcplus.anvil.AnvilRecipeRegistry.clearCache();
                    top.cnpcplus.drop.DropRecipeRegistry.clearCache();
                    top.cnpcplus.villagertrade.TradeDataStore.clear();
                    top.cnpcplus.transport.network.PacketTransportImageChunk.clear();
                    // 233d-UI9：清掉落物「玩家丢出」身份集合（用户拍板「只加关服清理」）——
                    // 防单人换存档时残留实体 id 被新档复用误认成玩家丢出（id 每档从头计数）
                    top.cnpcplus.drop.DropCraftHandler.clearStatics();
                    top.cnpcplus.station.StationRecipes.clear();
                });
    }
}
