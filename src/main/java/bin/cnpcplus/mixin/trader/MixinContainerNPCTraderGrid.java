package bin.cnpcplus.mixin.trader;

import bin.cnpcplus.trader.TraderGrid;
import net.minecraft.world.item.ItemStack;
import noppes.npcs.NpcMiscInventory;
import noppes.npcs.containers.ContainerNPCTrader;
import noppes.npcs.roles.RoleTrader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = ContainerNPCTrader.class, remap = false)
public abstract class MixinContainerNPCTraderGrid {
    @Shadow public RoleTrader role;

    @ModifyConstant(method = "clicked", constant = @Constant(intValue = 18, ordinal = 0))
    private int cnpcplus$tradeBoundary(int original) { return TraderGrid.count(role); }

    @Redirect(method = "clicked", at = @At(value = "INVOKE",
            target = "Lnoppes/npcs/NpcMiscInventory;getItem(I)Lnet/minecraft/world/item/ItemStack;", ordinal = 0))
    private ItemStack cnpcplus$firstCurrency(NpcMiscInventory inventory, int visibleSlot) {
        return inventory.getItem(TraderGrid.firstCurrency(TraderGrid.trade(role, visibleSlot)));
    }

    @Redirect(method = "clicked", at = @At(value = "INVOKE",
            target = "Lnoppes/npcs/NpcMiscInventory;getItem(I)Lnet/minecraft/world/item/ItemStack;", ordinal = 1))
    private ItemStack cnpcplus$secondCurrency(NpcMiscInventory inventory, int visibleSlot) {
        return inventory.getItem(TraderGrid.secondCurrency(TraderGrid.trade(role, visibleSlot - 18)));
    }
}
