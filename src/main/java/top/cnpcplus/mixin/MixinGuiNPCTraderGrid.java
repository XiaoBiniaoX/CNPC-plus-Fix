package top.cnpcplus.mixin;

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
import top.cnpcplus.trader.TraderGrid;
import top.cnpcplus.trader.TraderPager;
import top.cnpcplus.trader.client.TraderGridBackground;

@Mixin(value = GuiNPCTrader.class, remap = false)
public class MixinGuiNPCTraderGrid {
    @Shadow private RoleTrader role;

    @ModifyConstant(method = {"m_7286_", "m_280003_"}, constant = @Constant(intValue = 18, ordinal = 0))
    private int cnpcplus$count(int original) { return TraderGrid.count(role); }

    @ModifyConstant(method = {"m_7286_", "m_280003_"}, constant = @Constant(intValue = 3))
    private int cnpcplus$columns(int original) { return TraderPager.getColumns(role); }

    @ModifyConstant(method = "m_280003_", constant = @Constant(intValue = 131))
    private int cnpcplus$statusHeight(int original) { return original + (TraderPager.getRows(role) - 6) * 21; }

    @Redirect(method = {"m_7286_", "m_280003_"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/NonNullList;get(I)Ljava/lang/Object;", ordinal = 0))
    private Object cnpcplus$currencyOne(NonNullList<ItemStack> items, int visible) {
        return items.get(TraderGrid.firstCurrency(TraderGrid.trade(role, visible)));
    }
    @Redirect(method = {"m_7286_", "m_280003_"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/NonNullList;get(I)Ljava/lang/Object;", ordinal = 1))
    private Object cnpcplus$currencyTwo(NonNullList<ItemStack> items, int visible) {
        return items.get(TraderGrid.secondCurrency(TraderGrid.trade(role, visible - 18)));
    }
    @Redirect(method = {"m_7286_", "m_280003_"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/NonNullList;get(I)Ljava/lang/Object;", ordinal = 2))
    private Object cnpcplus$sold(NonNullList<ItemStack> items, int visible) { return items.get(TraderGrid.trade(role, visible)); }

    @Redirect(method = "m_7286_", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;m_280218_(Lnet/minecraft/resources/ResourceLocation;IIIIII)V", ordinal = 0))
    private void cnpcplus$background(GuiGraphics g, ResourceLocation texture, int x, int y, int u, int v, int width, int height) {
        if (TraderPager.getRows(role) == 6 && TraderPager.getColumns(role) == 3) g.blit(texture, x, y, u, v, width, height);
        else TraderGridBackground.draw(g, ((GuiNPCTrader) (Object) this).getMenu(), x, y, false);
    }
}
