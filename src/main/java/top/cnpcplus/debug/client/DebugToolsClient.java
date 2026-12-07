package top.cnpcplus.debug.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import noppes.npcs.CustomItems;
import top.cnpcplus.debug.DebugToolPacket;
import top.cnpcplus.questtrigger.ModRegistry;

@EventBusSubscriber(modid = "cnpcplus", value = Dist.CLIENT)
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
