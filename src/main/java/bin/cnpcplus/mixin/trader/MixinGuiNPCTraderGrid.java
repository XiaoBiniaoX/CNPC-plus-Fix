package bin.cnpcplus.mixin.trader;

import bin.cnpcplus.trader.TraderGrid;
import bin.cnpcplus.trader.TraderPager;
import bin.cnpcplus.trader.client.TraderGridBackground;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.NonNullList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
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

    @ModifyConstant(method = {"renderBg", "renderLabels"}, constant = @Constant(intValue = 18, ordinal = 0))
    private int cnpcplus$tradeCount(int original) { return TraderGrid.count(role); }

    @ModifyConstant(method = {"renderBg", "renderLabels"}, constant = @Constant(intValue = 3))
    private int cnpcplus$columns(int original) { return TraderPager.getColumns(role); }

    @ModifyConstant(method = "renderLabels", constant = @Constant(intValue = 131))
    private int cnpcplus$statusHeight(int original) { return original + (TraderPager.getRows(role) - TraderGrid.BASE_ROWS) * 21; }

    @Redirect(method = {"renderBg", "renderLabels"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/NonNullList;get(I)Ljava/lang/Object;", ordinal = 0))
    private Object cnpcplus$currencyOne(NonNullList<ItemStack> items, int visible) {
        return items.get(TraderGrid.firstCurrency(TraderGrid.trade(role, visible)));
    }

    @Redirect(method = {"renderBg", "renderLabels"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/NonNullList;get(I)Ljava/lang/Object;", ordinal = 1))
    private Object cnpcplus$currencyTwo(NonNullList<ItemStack> items, int visible) {
        // The native call has already added the legacy second-price offset.
        return items.get(TraderGrid.secondCurrency(TraderGrid.trade(role, visible - 18)));
    }

    @Redirect(method = {"renderBg", "renderLabels"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/NonNullList;get(I)Ljava/lang/Object;", ordinal = 2))
    private Object cnpcplus$sold(NonNullList<ItemStack> items, int visible) {
        return items.get(TraderGrid.trade(role, visible));
    }

    @Redirect(method = "renderBg", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIIIII)V", ordinal = 0))
    private void cnpcplus$background(GuiGraphics graphics, ResourceLocation texture, int x, int y, int u, int v, int width, int height) {
        if (TraderPager.getRows(role) == TraderGrid.BASE_ROWS && TraderPager.getColumns(role) == TraderGrid.BASE_COLUMNS) {
            graphics.blit(texture, x, y, u, v, width, height);
        } else {
            TraderGridBackground.draw(graphics, ((GuiNPCTrader) (Object) this).getMenu(), x, y, false);
        }
    }
}
