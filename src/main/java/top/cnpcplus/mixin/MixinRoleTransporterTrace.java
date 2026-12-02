package top.cnpcplus.mixin;

import net.minecraft.server.level.ServerPlayer;
import noppes.npcs.controllers.TransportController;
import noppes.npcs.roles.RoleTransporter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpcplus.transport.TransportTrace;

@Mixin(value = RoleTransporter.class, remap = false, priority = 1100)
public abstract class MixinRoleTransporterTrace {
    @Inject(method = "transport", at = @At("HEAD"), require = 1)
    private void cnpcplus$traceRequest(ServerPlayer player, String name, CallbackInfo ci) {
        if (!TransportTrace.ENABLED) return;
        var role = (RoleTransporter) (Object) this;
        TransportTrace.begin(player, "native", name, role.npc, role.getLocation(), TransportController.getInstance().getTransport(name));
    }
}
