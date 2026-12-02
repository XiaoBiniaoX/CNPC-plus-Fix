package top.cnpcplus.debug.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import noppes.npcs.CustomItems;
import top.cnpcplus.debug.DebugToolPacket;
import top.cnpcplus.questtrigger.ModRegistry;

@Mod.EventBusSubscriber(modid = "cnpcplus", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class DebugToolsClient {
    private DebugToolsClient() {}

    @SubscribeEvent public static void colors(RegisterColorHandlersEvent.Item event) {
        ItemStack wand = new ItemStack(CustomItems.wand);
        event.register((stack, tint) -> Minecraft.getInstance().getItemColors().getColor(wand, tint),
                ModRegistry.QUEST_WAND.get(), ModRegistry.FACTION_WAND.get());
    }

    public static void accept(DebugToolPacket.Snapshot packet) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || packet.data() == null) return;
        if (packet.open()) {
            mc.setScreen(new GuiDebugTools(packet));
        } else if (mc.screen instanceof GuiDebugTools gui && gui.session == packet.session()) gui.receive(packet.data());
    }
}
