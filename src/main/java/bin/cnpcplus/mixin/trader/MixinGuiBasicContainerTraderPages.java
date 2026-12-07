package bin.cnpcplus.mixin.trader;

import bin.cnpcplus.mixin.AbstractContainerScreenAccess;
import bin.cnpcplus.trader.TraderPager;
import bin.cnpcplus.trader.TraderGrid;
import bin.cnpcplus.trader.client.TraderPageSyncClient;
import net.minecraft.client.Minecraft;
import noppes.npcs.containers.ContainerNPCTraderSetup;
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

@Mixin(value = GuiBasicContainer.class, remap = false)
public class MixinGuiBasicContainerTraderPages {

    @Inject(method = "init", at = @At("HEAD"))
    private void cnpcplus$dimensions(CallbackInfo ci) {
        AbstractContainerScreenAccess access = (AbstractContainerScreenAccess) this;
        var role = TraderGrid.role(access.cnpcplus$getMenu());
        if (role == null) return;
        boolean setup = access.cnpcplus$getMenu() instanceof ContainerNPCTraderSetup;
        access.cnpcplus$setImageWidth((setup ? 420 : 223) + (TraderPager.getColumns(role) - 3) * (setup ? 94 : 72));
        access.cnpcplus$setImageHeight((setup ? 246 : 224) + (TraderPager.getRows(role) - 6) * (setup ? 22 : 21));
        var minecraft = Minecraft.getInstance();
        var window = minecraft.getWindow();
        double preferred = window.calculateScale(minecraft.options.guiScale().get(), minecraft.isEnforceUnicode());
        // Native centering needs space above the panel for tabs (17px) and page labels.
        double fit = Math.min((double) window.getWidth() / (access.cnpcplus$getImageWidth() + 16),
                (double) window.getHeight() / (access.cnpcplus$getImageHeight() + 48));
        window.setGuiScale(Math.min(preferred, fit));
        GuiBasicContainer<?> self = (GuiBasicContainer<?>) (Object) this;
        self.width = window.getGuiScaledWidth();
        self.height = window.getGuiScaledHeight();
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void cnpcplus$awaitLayout(double x, double y, int button, CallbackInfoReturnable<Boolean> cir) {
        if (TraderPageSyncClient.waiting(this)) cir.setReturnValue(true);
    }

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void cnpcplus$awaitLayoutKeys(int key, int scanCode, int modifiers, CallbackInfoReturnable<Boolean> cir) {
        if (TraderPageSyncClient.waiting(this) && key != 256) cir.setReturnValue(true);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void cnpcplus$pageButtons(CallbackInfo ci) {
        AbstractContainerScreenAccess access = (AbstractContainerScreenAccess) this;
        if (!(access.cnpcplus$getMenu() instanceof ContainerNPCTrader trader)) return;
        GuiBasicContainer self = (GuiBasicContainer) (Object) this;
        int page = TraderPager.getPage(trader.role);
        int count = TraderPager.getPageCount(trader.role);
        int l = access.cnpcplus$getLeftPos();
        int t = access.cnpcplus$getTopPos();
        int height = (TraderPager.getRows(trader.role) - 6) * 21;
        if (count > 1 && page > 0) self.addButton(new GuiButtonNop((IGuiInterface) self, 100, l + 10, t + 140 + height, 20, 20, "<"));
        if (count > 1 && page + 1 < count) self.addButton(new GuiButtonNop((IGuiInterface) self, 101, l + 195 + (TraderPager.getColumns(trader.role) - 3) * 72, t + 140 + height, 20, 20, ">"));
        self.addLabel(new GuiLabel(200, (page + 1) + "/" + count,
                l + 196 + (TraderPager.getColumns(trader.role) - 3) * 72, t - 12));
    }
}
