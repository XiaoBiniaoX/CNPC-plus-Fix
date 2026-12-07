package bin.cnpcplus.mixin.trader;

import bin.cnpcplus.trader.TraderGrid;
import bin.cnpcplus.trader.TraderPager;
import bin.cnpcplus.trader.client.TraderGridBackground;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;
import noppes.npcs.client.gui.player.GuiNPCTrader;
import noppes.npcs.roles.RoleTrader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = GuiNPCTrader.class, remap = false)
public abstract class MixinGuiNPCTraderGrid {
    @Shadow private RoleTrader role;

    @ModifyConstant(method = {"func_146976_a", "func_146979_b"}, constant = @Constant(intValue = 18, ordinal = 0), require = 2)
    private int cnpcplus$count(int value) { return TraderGrid.count(role); }

    @ModifyConstant(method = {"func_146976_a", "func_146979_b"}, constant = @Constant(intValue = 3), require = 4)
    private int cnpcplus$columns(int value) { return TraderPager.getColumns(role); }

    @ModifyConstant(method = "func_146979_b", constant = @Constant(intValue = 131), require = 2)
    private int cnpcplus$statusY(int value) { return value + (TraderPager.getRows(role) - 6) * 21; }

    @Redirect(method = {"func_146976_a", "func_146979_b"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/util/NonNullList;get(I)Ljava/lang/Object;", ordinal = 0), require = 2)
    private Object cnpcplus$firstPrice(NonNullList<ItemStack> inventory, int visible) {
        return inventory.get(TraderGrid.firstCurrency(TraderGrid.trade(role, visible)));
    }

    @Redirect(method = {"func_146976_a", "func_146979_b"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/util/NonNullList;get(I)Ljava/lang/Object;", ordinal = 1), require = 2)
    private Object cnpcplus$secondPrice(NonNullList<ItemStack> inventory, int visiblePlus18) {
        return inventory.get(TraderGrid.secondCurrency(TraderGrid.trade(role, visiblePlus18 - 18)));
    }

    @Redirect(method = {"func_146976_a", "func_146979_b"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/util/NonNullList;get(I)Ljava/lang/Object;", ordinal = 2), require = 2)
    private Object cnpcplus$sold(NonNullList<ItemStack> inventory, int visible) {
        return inventory.get(TraderGrid.trade(role, visible));
    }

    @Redirect(method = "func_146976_a", at = @At(value = "INVOKE", target = "Lnoppes/npcs/client/gui/player/GuiNPCTrader;func_73729_b(IIIIII)V", ordinal = 0), require = 1)
    private void cnpcplus$panel(GuiNPCTrader gui, int x, int y, int u, int v, int width, int height) {
        TraderGridBackground.draw(gui.inventorySlots, x, y, false);
    }
}
