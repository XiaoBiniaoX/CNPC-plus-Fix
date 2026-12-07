package bin.cnpcplus.mixin.trader;

import bin.cnpcplus.trader.TraderPager;
import net.minecraft.nbt.CompoundTag;
import noppes.npcs.roles.RoleTrader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = RoleTrader.class, remap = false)
public class MixinRoleTraderPages {

    @ModifyConstant(method = "<init>", constant = @Constant(intValue = 36))
    private int cnpcplus$currencyCapacity(int original) { return bin.cnpcplus.trader.TraderGrid.CURRENCY_SIZE; }

    @ModifyConstant(method = "<init>", constant = @Constant(intValue = 18))
    private int cnpcplus$soldCapacity(int original) { return bin.cnpcplus.trader.TraderGrid.SOLD_SIZE; }

    @Inject(method = "writeNBT", at = @At("HEAD"))
    private void cnpcplus$flushPages(CompoundTag nbttagcompound, CallbackInfoReturnable<CompoundTag> cir) {
        TraderPager.flushCurrent((RoleTrader) (Object) this);
    }

    @Inject(method = "writeNBT", at = @At("RETURN"))
    private void cnpcplus$writePages(CompoundTag nbttagcompound, CallbackInfoReturnable<CompoundTag> cir) {
        CompoundTag pages = TraderPager.toNBT((RoleTrader) (Object) this, ((RoleTrader) (Object) this).npc.registryAccess());
        if (pages != null) {
            nbttagcompound.putInt("TraderPage", TraderPager.getPage((RoleTrader) (Object) this));
            nbttagcompound.put("TraderPages", pages.getList("TraderPages", 10));
            if (pages.contains("PageTitles")) {
                nbttagcompound.put("PageTitles", pages.get("PageTitles"));
            }
            if (pages.contains("FullPages")) {
                nbttagcompound.putBoolean("FullPages", pages.getBoolean("FullPages"));
            }
        }
    }

    @Inject(method = "readNBT", at = @At("RETURN"))
    private void cnpcplus$readPages(CompoundTag nbttagcompound, CallbackInfo ci) {
        TraderPager.fromNBT((RoleTrader) (Object) this, nbttagcompound, ((RoleTrader) (Object) this).npc.registryAccess());
        TraderPager.switchPage((RoleTrader) (Object) this, nbttagcompound.getInt("TraderPage"));
    }
}
