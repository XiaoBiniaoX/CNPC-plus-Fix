package top.cnpcplus.mixin;

import noppes.npcs.containers.ContainerNPCTrader;
import noppes.npcs.shared.client.gui.components.GuiBasicContainer;
import noppes.npcs.shared.client.gui.components.GuiButtonNop;
import noppes.npcs.shared.client.gui.components.GuiLabel;
import noppes.npcs.shared.client.gui.listeners.IGuiInterface;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import noppes.npcs.containers.ContainerNPCTraderSetup;
import top.cnpcplus.trader.TraderGrid;
import top.cnpcplus.trader.client.TraderGridClient;
import top.cnpcplus.trader.TraderPager;

@Mixin(value = GuiBasicContainer.class, remap = false)
public class MixinGuiBasicContainerTraderPages {

    @Inject(method = "m_7856_", at = @At("HEAD"))
    private void cnpcplus$dimensions(CallbackInfo ci) {
        AbstractContainerScreenAccess access = (AbstractContainerScreenAccess) (Object) this;
        var role = TraderGrid.role(access.cnpcplus$getMenu());
        if (role == null) return;
        boolean setup = access.cnpcplus$getMenu() instanceof ContainerNPCTraderSetup;
        access.cnpcplus$setImageWidth((setup ? 420 : 223) + (TraderPager.getColumns(role) - 3) * (setup ? 94 : 72));
        access.cnpcplus$setImageHeight((setup ? 246 : 224) + (TraderPager.getRows(role) - 6) * (setup ? 22 : 21));
    }

    @Inject(method = "m_6375_", at = @At("HEAD"), cancellable = true)
    private void cnpcplus$awaitLayout(double x, double y, int button, CallbackInfoReturnable<Boolean> cir) {
        if (TraderGridClient.waiting(this)) cir.setReturnValue(true);
    }

    @Inject(method = "m_7933_", at = @At("HEAD"), cancellable = true)
    private void cnpcplus$awaitLayoutKeys(int key, int scanCode, int modifiers, CallbackInfoReturnable<Boolean> cir) {
        if (TraderGridClient.waiting(this) && key != 256) cir.setReturnValue(true);
    }

    @Inject(method = "m_7856_", at = @At("TAIL"))
    private void cnpcplus$pageButtons(CallbackInfo ci) {
        AbstractContainerScreenAccess access = (AbstractContainerScreenAccess) (Object) this;
        if (!(access.cnpcplus$getMenu() instanceof ContainerNPCTrader trader)) return;
        GuiBasicContainer self = (GuiBasicContainer) (Object) this;
        int page = TraderPager.getPage(trader.role);
        int count = TraderPager.getPageCount(trader.role);
        int l = access.cnpcplus$getLeftPos();
        int t = access.cnpcplus$getTopPos();
        int width = (TraderPager.getColumns(trader.role) - 3) * 72;
        int height = (TraderPager.getRows(trader.role) - 6) * 21;
        if (page > 0) self.addButton(new GuiButtonNop((IGuiInterface) self, 100, l + 10, t + 140 + height, 20, 20, "<"));
        if (page + 1 < count) self.addButton(new GuiButtonNop((IGuiInterface) self, 101, l + 195 + width, t + 140 + height, 20, 20, ">"));
        self.addLabel(new GuiLabel(200, (page + 1) + "/" + count, l + 196 + width, t - 12));
    }
}
