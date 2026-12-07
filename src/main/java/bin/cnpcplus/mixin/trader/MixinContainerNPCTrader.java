package bin.cnpcplus.mixin.trader;

import bin.cnpcplus.mixin.AbstractContainerMenuInvoker;
import bin.cnpcplus.mixin.puppet.ContainerMenuAccessor;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import noppes.npcs.containers.ContainerNPCTrader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ContainerNPCTrader.class, remap = false)
public abstract class MixinContainerNPCTrader {

    /** 保留原有快捷移动语义，仅以注入替代 Overwrite。 */
    @Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
    private void cnpcplus$quickMoveStack(Player player, int index, CallbackInfoReturnable<ItemStack> cir) {
        AbstractContainerMenuInvoker menu = (AbstractContainerMenuInvoker) this;
        ContainerMenuAccessor move = (ContainerMenuAccessor) this;
        ItemStack result = ItemStack.EMPTY;
        Slot slot = menu.cnpcplus$getSlots().get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack item = slot.getItem();
            result = item.copy();
            int trades = bin.cnpcplus.trader.TraderGrid.count(((ContainerNPCTrader) (Object) this).role);
            int playerInventoryEnd = trades + 27;
            if (index < playerInventoryEnd) {
                if (!move.cnpcplus$moveItemStackTo(item, playerInventoryEnd, menu.cnpcplus$getSlots().size(), false)) {
                    cir.setReturnValue(ItemStack.EMPTY);
                    return;
                }
            } else if (!move.cnpcplus$moveItemStackTo(item, trades, playerInventoryEnd, false)) {
                cir.setReturnValue(ItemStack.EMPTY);
                return;
            }
            if (item.isEmpty()) {
                slot.set(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
        }
        cir.setReturnValue(result);
    }
}
