package bin.cnpcplus.mixin.trader;

import bin.cnpcplus.trader.TraderPager;
import bin.cnpcplus.trader.TraderGrid;
import net.minecraft.nbt.NBTTagCompound;
import noppes.npcs.roles.RoleTrader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Persistence hooks: flush the current page back into the page cache before
 * writeNBT, merge the page data into the role NBT on write, and rebuild the
 * cache from NBT on read. Old saves without page keys stay compatible.
 */
@Mixin(RoleTrader.class)
public class MixinRoleTraderPages {

    @ModifyConstant(method = "<init>", constant = @Constant(intValue = 36), remap = false, require = 1)
    private int cnpcplus$currencyCapacity(int original) { return TraderGrid.CURRENCY_SIZE; }

    @ModifyConstant(method = "<init>", constant = @Constant(intValue = 18), remap = false, require = 1)
    private int cnpcplus$soldCapacity(int original) { return TraderGrid.SOLD_SIZE; }

    @Redirect(method = "load", at = @At(value = "INVOKE", target = "Lnoppes/npcs/roles/RoleTrader;readNBT(Lnet/minecraft/nbt/NBTTagCompound;)V"), remap = false, require = 1)
    private static void cnpcplus$marketGrid(RoleTrader role, NBTTagCompound data) {
        TraderPager.readMarket(role, data);
    }

    @Inject(method = "writeNBT", at = @At("HEAD"), remap = false)
    private void cnpcplus$flushPages(NBTTagCompound nbttagcompound, CallbackInfoReturnable<NBTTagCompound> cir) {
        TraderPager.flushCurrent((RoleTrader) (Object) this);
    }

    @Inject(method = "writeNBT", at = @At("RETURN"), remap = false)
    private void cnpcplus$writePages(NBTTagCompound nbttagcompound, CallbackInfoReturnable<NBTTagCompound> cir) {
        NBTTagCompound pages = TraderPager.toNBT((RoleTrader) (Object) this);
        if (pages != null) {
            nbttagcompound.setInteger("TraderPage", TraderPager.getPage((RoleTrader) (Object) this));
            nbttagcompound.setTag("TraderPages", pages.getTagList("TraderPages", 10));
            if (pages.hasKey("PageTitles")) {
                nbttagcompound.setTag("PageTitles", pages.getTag("PageTitles"));
            }
            if (pages.hasKey("FullPages")) {
                nbttagcompound.setBoolean("FullPages", pages.getBoolean("FullPages"));
            }
        }
    }

    @Inject(method = "readNBT", at = @At("RETURN"), remap = false)
    private void cnpcplus$readPages(NBTTagCompound nbttagcompound, CallbackInfo ci) {
        TraderPager.fromNBT((RoleTrader) (Object) this, nbttagcompound);
        TraderPager.switchPage((RoleTrader) (Object) this, nbttagcompound.getInteger("TraderPage"));
    }
}
