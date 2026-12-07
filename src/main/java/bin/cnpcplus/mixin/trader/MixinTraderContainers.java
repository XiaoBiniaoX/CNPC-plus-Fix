package bin.cnpcplus.mixin.trader;

import bin.cnpcplus.trader.TraderGrid;
import net.minecraft.world.entity.player.Inventory;
import noppes.npcs.containers.ContainerNPCTrader;
import noppes.npcs.containers.ContainerNPCTraderSetup;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = {ContainerNPCTrader.class, ContainerNPCTraderSetup.class}, remap = false)
public abstract class MixinTraderContainers {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void cnpcplus$layout(int id, Inventory inventory, int entityId, CallbackInfo ci) {
        TraderGrid.layout((net.minecraft.world.inventory.AbstractContainerMenu) (Object) this, inventory);
    }
}
