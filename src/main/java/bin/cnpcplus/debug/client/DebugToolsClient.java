package bin.cnpcplus.debug.client;

import bin.cnpcplus.debug.DebugToolItem;
import bin.cnpcplus.debug.DebugToolPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;

@Mod.EventBusSubscriber(modid = "cnpcplus", value = Side.CLIENT)
public final class DebugToolsClient {
    private DebugToolsClient() {}
    @SubscribeEvent public static void models(ModelRegistryEvent event) {
        for (DebugToolItem item : new DebugToolItem[]{DebugToolItem.QUEST_WAND, DebugToolItem.FACTION_WAND})
            ModelLoader.setCustomModelResourceLocation(item, 0, new ModelResourceLocation(item.getRegistryName(), "inventory"));
    }
    public static void accept(DebugToolPacket packet) {
        Minecraft mc = Minecraft.getMinecraft();
        if (packet.data == null || mc.player == null || mc.player.getHeldItem(packet.hand).getItem()
                != (packet.quests ? DebugToolItem.QUEST_WAND : DebugToolItem.FACTION_WAND)) return;
        if (packet.open) mc.displayGuiScreen(new GuiDebugTools(packet));
        else if (mc.currentScreen instanceof GuiDebugTools && ((GuiDebugTools)mc.currentScreen).session == packet.session)
            ((GuiDebugTools)mc.currentScreen).receive(packet.data);
    }
}
