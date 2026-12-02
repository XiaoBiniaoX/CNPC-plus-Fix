package top.cnpcplus.transport.client;

import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import top.cnpcplus.transport.TransportTrace;

@Mod.EventBusSubscriber(modid = "cnpcplus", value = Dist.CLIENT)
public final class TransportTraceClient {
    private static int age = -1, targetId;
    private static long sequence;
    private static String targetName;

    private TransportTraceClient() {}

    public static void begin(String name, int id, String path) {
        if (!TransportTrace.ENABLED) return;
        age = 0; targetName = name; targetId = id; sequence++;
        TransportTrace.log("side=CLIENT trace=" + sequence + " stage=REQUEST path=" + path
                + " targetId=" + id + " requestedName=" + name + TransportTrace.state(Minecraft.getInstance().player));
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (!TransportTrace.ENABLED || age < 0 || event.phase != TickEvent.Phase.END) return;
        age++;
        if (age == 1 || age == 20 || age == 60 || age == 100) {
            var player = Minecraft.getInstance().player;
            TransportTrace.log("side=CLIENT trace=" + sequence + " stage=TICK+" + age + " targetId=" + targetId
                    + " requestedName=" + targetName + (player == null ? " player=missing" : TransportTrace.state(player)));
        }
        if (age >= 100) age = -1;
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { age = -1; }
}
