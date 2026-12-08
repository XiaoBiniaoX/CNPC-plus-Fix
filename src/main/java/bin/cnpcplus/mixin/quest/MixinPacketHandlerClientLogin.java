package bin.cnpcplus.mixin.quest;

import io.netty.buffer.ByteBuf;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.fml.common.network.FMLNetworkEvent.ClientCustomPacketEvent;
import noppes.npcs.LogWriter;
import noppes.npcs.client.PacketHandlerClient;
import noppes.npcs.constants.EnumPacketClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = PacketHandlerClient.class, remap = false)
public abstract class MixinPacketHandlerClientLogin {
    @Shadow private void client(ByteBuf buffer, EntityPlayer player, EnumPacketClient type) throws Exception { }

    @Inject(method = "onPacketData", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$queueBeforePlayerLookup(ClientCustomPacketEvent event, CallbackInfo ci) {
        Minecraft mc = Minecraft.getMinecraft();
        ByteBuf buffer = event.getPacket().payload();
        // Join-game is queued on this same thread. Looking up player on Netty can
        // discard the definitions that precede the first player-data snapshot.
        mc.addScheduledTask(() -> {
            EnumPacketClient type = null;
            try {
                EntityPlayer player = mc.player;
                if (player == null) return;
                type = EnumPacketClient.values()[buffer.readInt()];
                LogWriter.debug("Received: " + type);
                client(buffer, player, type);
            } catch (Exception e) {
                LogWriter.error("Error with EnumPacketClient." + type, e);
            } finally {
                buffer.release();
            }
        });
        ci.cancel();
    }
}
