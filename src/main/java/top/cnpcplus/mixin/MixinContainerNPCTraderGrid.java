package top.cnpcplus.mixin;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import noppes.npcs.NpcMiscInventory;
import noppes.npcs.containers.ContainerNPCTrader;
import noppes.npcs.roles.RoleTrader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import top.cnpcplus.trader.TraderGrid;

/** Keep native payment, fuzzy/name matching, role scripts and shift-click trading intact. */
@Mixin(value = ContainerNPCTrader.class, remap = false)
public class MixinContainerNPCTraderGrid {
    @Shadow public RoleTrader role;

    @ModifyConstant(method = "m_150399_", constant = @Constant(intValue = 18, ordinal = 0))
    private int cnpcplus$tradeBoundary(int original) { return TraderGrid.count(role); }

    @ModifyConstant(method = "m_7648_", constant = @Constant(intValue = 18))
    private int cnpcplus$inventoryBoundary(int original) { return TraderGrid.count(role); }

    @Redirect(method = "m_150399_", at = @At(value = "INVOKE",
            target = "Lnoppes/npcs/NpcMiscInventory;m_8020_(I)Lnet/minecraft/world/item/ItemStack;", ordinal = 0))
    private ItemStack cnpcplus$firstCurrency(NpcMiscInventory inventory, int visibleSlot) {
        return inventory.getItem(TraderGrid.firstCurrency(TraderGrid.trade(role, visibleSlot)));
    }

    @Redirect(method = "m_150399_", at = @At(value = "INVOKE",
            target = "Lnoppes/npcs/NpcMiscInventory;m_8020_(I)Lnet/minecraft/world/item/ItemStack;", ordinal = 1))
    private ItemStack cnpcplus$secondCurrency(NpcMiscInventory inventory, int visibleSlotPlus18) {
        return inventory.getItem(TraderGrid.secondCurrency(TraderGrid.trade(role, visibleSlotPlus18 - 18)));
    }

    @Inject(method = "m_7648_", at = @At("HEAD"), cancellable = true)
    private void cnpcplus$protectSamples(Player player, int slot, CallbackInfoReturnable<ItemStack> cir) {
        if (slot < TraderGrid.count(role)) cir.setReturnValue(ItemStack.EMPTY);
    }
}
