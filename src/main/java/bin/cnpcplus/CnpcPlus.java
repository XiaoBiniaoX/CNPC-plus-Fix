package bin.cnpcplus;

import bin.cnpcplus.command.CommandCnpcPlus;
import bin.cnpcplus.config.CnpcPlusConfig;
import bin.cnpcplus.craftingview.network.CraftingViewNetwork;
import bin.cnpcplus.playerdata.PlayerDataPersistence;
import bin.cnpcplus.recipe.RecipeGlobalBootstrap;
import bin.cnpcplus.quest.QuestCompletionEvents;
import bin.cnpcplus.smelting.SmeltingBurnTimeHandler;
import bin.cnpcplus.smelting.SmeltingGuiOpener;
import bin.cnpcplus.smelting.SmeltingRecipeRegistry;
import net.minecraft.util.datafix.FixTypes;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.ModFixs;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import net.minecraftforge.fml.common.event.FMLServerStoppedEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(modid = CnpcPlus.MODID, name = CnpcPlus.NAME, version = CnpcPlus.VERSION,
        dependencies = "required-after:mixinbooter;required-after:customnpcs",
        guiFactory = "bin.cnpcplus.config.CnpcPlusGuiFactory")
public class CnpcPlus {
    public static final String MODID = "cnpcplus";
    public static final String NAME = "CNPCPlus";
    public static final String VERSION = "4.2.1hotfix3";
    public static final Logger LOGGER = LogManager.getLogger(MODID);

    @Mod.EventHandler
    public void onPreInit(FMLPreInitializationEvent event) {
        bin.cnpcplus.script.ExtraScriptHook.tickfix();
        bin.cnpcplus.script.ScriptApiDocs.discover(event.getAsmData());
        CnpcPlusConfig.init(event.getSuggestedConfigurationFile());
        CraftingViewNetwork.init();
        bin.cnpcplus.debug.DebugToolPacket.init();
        net.minecraftforge.fml.common.registry.GameRegistry.registerTileEntity(bin.cnpcplus.station.CampfireTile.class,
                new net.minecraft.util.ResourceLocation(MODID, "campfire"));
    }

    @Mod.EventHandler
    public void onInit(FMLInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(RecipeGlobalBootstrap.class);
        MinecraftForge.EVENT_BUS.register(new QuestCompletionEvents());
        MinecraftForge.EVENT_BUS.register(bin.cnpcplus.quest.QuestRegionRecorder.class);
        MinecraftForge.EVENT_BUS.register(new bin.cnpcplus.quest.QuestProductionProgress());
        MinecraftForge.EVENT_BUS.register(bin.cnpcplus.quest.QuestDamageLedger.INSTANCE);
        MinecraftForge.EVENT_BUS.register(new SmeltingBurnTimeHandler());
        MinecraftForge.EVENT_BUS.register(new PlayerDataPersistence());
        MinecraftForge.EVENT_BUS.register(bin.cnpcplus.fx.FxEngine.class);
        MinecraftForge.EVENT_BUS.register(bin.cnpcplus.melee.RangedBuffStore.class);
        MinecraftForge.EVENT_BUS.register(bin.cnpcplus.crafting.DropCrafting.class);
        MinecraftForge.EVENT_BUS.register(bin.cnpcplus.crafting.network.PacketRecipeUpload.class);
        MinecraftForge.EVENT_BUS.register(bin.cnpcplus.transport.TransportImages.class);
        MinecraftForge.EVENT_BUS.register(bin.cnpcplus.respawn.RespawnClock.class);
        MinecraftForge.EVENT_BUS.register(bin.cnpcplus.shader.ShaderController.class);
        bin.cnpcplus.script.tools.ScriptEvents.init();
        SmeltingGuiOpener.register();
        ModFixs modFixs =
                FMLCommonHandler.instance()
                        .getDataFixer()
                        .init("customnpcs", 1);
        modFixs.registerFix(FixTypes.ENTITY,new CNPCFixData());
    }

    /** Smelting recipes are per save, so the cache must not survive a world change. */
    @Mod.EventHandler
    public void onServerStopped(FMLServerStoppedEvent event) {
        bin.cnpcplus.clone.CloneEditorNetwork.clearSessions();
        bin.cnpcplus.debug.DebugToolPacket.clearSessions();
        bin.cnpcplus.script.ScriptRuntimeHost.releaseAll();
        bin.cnpcplus.script.tools.ScriptScheduler.stop();
        bin.cnpcplus.script.tools.ScriptAsync.stop();
        bin.cnpcplus.script.tools.ScriptDebug.stop();
        bin.cnpcplus.script.tools.ScriptCooldowns.stop();
        bin.cnpcplus.script.tools.ScriptScope.stop();
        SmeltingRecipeRegistry.clearCache();
        bin.cnpcplus.fx.FxEngine.clear();
        bin.cnpcplus.crafting.RecipeStore.clear();
        bin.cnpcplus.station.StationRecipes.clear();
        bin.cnpcplus.crafting.DropCrafting.clear();
        bin.cnpcplus.crafting.network.PacketRecipeUpload.clear();
        bin.cnpcplus.data.NpcExternalData.clear();
        bin.cnpcplus.villagertrade.TradeStore.clear();
        bin.cnpcplus.transport.TransportImages.clear();
        bin.cnpcplus.respawn.RespawnClock.clear();
        bin.cnpcplus.shader.ShaderController.stopServer();
        bin.cnpcplus.quest.QuestRegionRecorder.reset();
    }

    @Mod.EventHandler
    public void onServerStarting(FMLServerStartingEvent event) {
        RecipeGlobalBootstrap.onServerStarting(event.getServer());
        // Only now is CustomNpcs.Dir usable and vanilla recipe registration done.
        SmeltingRecipeRegistry.markReady();
        bin.cnpcplus.crafting.RecipeStore.start();
        bin.cnpcplus.station.StationRecipes.start();
        event.registerServerCommand(new CommandCnpcPlus());
    }
}
