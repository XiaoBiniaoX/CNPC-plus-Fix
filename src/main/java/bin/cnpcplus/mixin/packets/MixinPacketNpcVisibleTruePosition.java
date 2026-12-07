package bin.cnpcplus.mixin.packets;

import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.world.entity.Entity;
import noppes.npcs.packets.client.PacketNpcVisibleTrue;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keep fractional coordinates when a hidden NPC is added back to the client. */
@Mixin(value = PacketNpcVisibleTrue.class, remap = false)
public class MixinPacketNpcVisibleTruePosition {
    @Shadow @Final @Mutable private ClientboundAddEntityPacket pkt;

    @Inject(method = "<init>(Lnet/minecraft/world/entity/Entity;)V", at = @At("TAIL"), require = 1)
    private void cnpcplus$usePrecisePosition(Entity entity, CallbackInfo ci) {
        this.pkt = new ClientboundAddEntityPacket(entity.getId(), entity.getUUID(),
                entity.getX(), entity.getY(), entity.getZ(), entity.getXRot(), entity.getYRot(),
                entity.getType(), 0, entity.getDeltaMovement(), entity.getYHeadRot());
    }
}
