package top.cnpcplus.mixin;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import noppes.npcs.containers.ContainerNPCTrader;
import noppes.npcs.containers.ContainerNPCTraderSetup;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpcplus.trader.TraderGrid;

@Mixin(value = {ContainerNPCTrader.class, ContainerNPCTraderSetup.class}, remap = false)
public class MixinTraderContainers {
    @Inject(method = "<init>", at = @At("RETURN"))
    private void cnpcplus$layout(int id, Inventory inventory, int entityId, CallbackInfo ci) {
        TraderGrid.layout((AbstractContainerMenu) (Object) this, inventory);
    }
}
