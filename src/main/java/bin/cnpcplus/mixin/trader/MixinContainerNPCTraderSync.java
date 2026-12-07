package bin.cnpcplus.mixin.trader;

import bin.cnpcplus.trader.TraderPager;
import bin.cnpcplus.trader.network.PacketTraderPageSync;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.neoforged.neoforge.network.PacketDistributor;
import noppes.npcs.containers.ContainerNPCTrader;
import noppes.npcs.containers.ContainerNPCTraderSetup;
import noppes.npcs.roles.RoleTrader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ServerPlayer.class, remap = false)
public class MixinContainerNPCTraderSync {

    @Inject(method = "initMenu", at = @At("HEAD"))
    private void cnpcplus$syncPage(AbstractContainerMenu menu, CallbackInfo ci) {
        PacketTraderPageSync.send((ServerPlayer) (Object) this, menu);
    }
}
