package top.cnpcplus.mixin;

import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import noppes.npcs.packets.server.SPacketDimensionTeleport;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpcplus.transport.TransportTrace;

@Mixin(value = SPacketDimensionTeleport.class, remap = false)
public abstract class MixinTransportTeleportTrace {
    @Inject(method = "teleportPlayer", at = @At("HEAD"), require = 1)
    private static void cnpcplus$before(ServerPlayer player, double x, double y, double z, ResourceKey<Level> dimension, CallbackInfo ci) {
        TransportTrace.teleport(player, "TELEPORT_BEFORE", x, y, z, dimension);
    }

    @Inject(method = "teleportPlayer", at = @At("RETURN"), require = 1)
    private static void cnpcplus$after(ServerPlayer player, double x, double y, double z, ResourceKey<Level> dimension, CallbackInfo ci) {
        TransportTrace.teleport(player, "TELEPORT_AFTER", x, y, z, dimension);
    }
}
