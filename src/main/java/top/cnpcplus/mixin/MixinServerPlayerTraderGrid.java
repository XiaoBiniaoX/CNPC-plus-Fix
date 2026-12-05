package top.cnpcplus.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpcplus.trader.network.PacketTraderState;

@Mixin(ServerPlayer.class)
public class MixinServerPlayerTraderGrid {
    @Inject(method = "initMenu", at = @At("HEAD"))
    private void cnpcplus$initialGrid(AbstractContainerMenu menu, CallbackInfo ci) {
        PacketTraderState.send((ServerPlayer) (Object) this, menu);
    }
}
