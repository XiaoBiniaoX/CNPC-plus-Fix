package top.cnpcplus.mixin;

import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import noppes.npcs.packets.server.SPacketDimensionTeleport;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SPacketDimensionTeleport.class, remap = false)
public abstract class MixinDimensionTeleportPosition {
    @Inject(method = "teleportPlayer", at = @At("HEAD"), cancellable = true, require = 1)
    private static void cnpcplus$keepDestination(ServerPlayer player, double x, double y, double z,
                                                ResourceKey<Level> dimension, CallbackInfo ci) {
        if (player.level().dimension() == dimension) return;
        var level = player.getServer().getLevel(dimension);
        if (level == null) return;
        // The native (level, entity, callback) constructor replaces the requested point with the world spawn.
        player.changeDimension(new DimensionTransition(level, new Vec3(x, y, z), Vec3.ZERO,
                player.getYRot(), player.getXRot(), DimensionTransition.DO_NOTHING));
        ci.cancel();
    }
}
