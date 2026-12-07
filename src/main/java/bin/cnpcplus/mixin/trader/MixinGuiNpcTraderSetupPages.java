package bin.cnpcplus.mixin.trader;

import bin.cnpcplus.trader.TraderPager;
import bin.cnpcplus.trader.network.PacketTraderPage;
import bin.cnpcplus.trader.client.TraderPageSyncClient;
import bin.cnpcplus.trader.TraderGrid;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.neoforged.neoforge.network.PacketDistributor;
import noppes.npcs.client.gui.roles.GuiNpcTraderSetup;
import noppes.npcs.roles.RoleTrader;
import noppes.npcs.shared.client.gui.components.GuiButtonNop;
import noppes.npcs.shared.client.gui.components.GuiLabel;
import noppes.npcs.shared.client.gui.components.GuiTextFieldNop;
import noppes.npcs.shared.client.gui.listeners.IGuiInterface;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GuiNpcTraderSetup.class, remap = false)
public class MixinGuiNpcTraderSetupPages {

    @Shadow(remap = false)
    private RoleTrader role;

    @ModifyConstant(method = "init", constant = {@Constant(intValue = 260), @Constant(intValue = 340)})
    private int cnpcplus$moveOptions(int value) { return value + (TraderPager.getColumns(role) - 3) * 94; }

    @ModifyConstant(method = "renderBg", constant = @Constant(intValue = 18, ordinal = 0))
    private int cnpcplus$tradeCount(int value) { return TraderGrid.count(role); }

    @ModifyConstant(method = "renderBg", constant = @Constant(intValue = 3))
    private int cnpcplus$columns(int value) { return TraderPager.getColumns(role); }

    @Inject(method = "init", at = @At("TAIL"))
    private void cnpcplus$pageControls(CallbackInfo ci) {
        GuiNpcTraderSetup self = (GuiNpcTraderSetup) (Object) this;
        self.wrapper.labels.remove(0);
        self.wrapper.textfields.remove(0);
        int page = TraderPager.getPage(this.role);
        int count = TraderPager.getPageCount(this.role);
        int l = self.guiLeft;
        int t = self.guiTop;
        int x = l + 260 + (TraderPager.getColumns(this.role) - TraderGrid.BASE_COLUMNS) * 94;
        self.addLabel(new GuiLabel(8, I18n.get("cnpcplus.trader.pageTitle"), x, t + 112));
        GuiTextFieldNop title = new GuiTextFieldNop(11, (Screen) self, x, t + 122, 150, 20, TraderPager.getPageTitle(this.role));
        title.setMaxLength(256);
        self.addTextField(title);
        self.addLabel(new GuiLabel(9, (page + 1) + "/" + count, x + 120, t + 112));
        String[] keys = {"addrow", "removerow", "addcolumn", "removecolumn"};
        for (int i = 0; i < keys.length; i++) {
            GuiButtonNop button = new GuiButtonNop((IGuiInterface) self, 114 + i,
                    x + (i % 2) * 77, t + 148 + (i / 2) * 21, 73, 20, I18n.get("cnpcplus.trader." + keys[i]));
            button.active = switch (i) {
                case 0 -> TraderPager.getRows(this.role) < TraderGrid.MAX_ROWS;
                case 1 -> TraderPager.getRows(this.role) > TraderGrid.BASE_ROWS && TraderGrid.edgeEmpty(this.role, true);
                case 2 -> TraderPager.getColumns(this.role) < TraderGrid.MAX_COLUMNS;
                default -> TraderPager.getColumns(this.role) > TraderGrid.BASE_COLUMNS && TraderGrid.edgeEmpty(this.role, false);
            };
            self.addButton(button);
        }
        if (page > 0) self.addButton(new GuiButtonNop((IGuiInterface) self, 110, x, t + 194, 73, 20, I18n.get("cnpcplus.trader.prevPage")));
        if (page + 1 < count) self.addButton(new GuiButtonNop((IGuiInterface) self, 111, x + 77, t + 194, 73, 20, I18n.get("cnpcplus.trader.nextPage")));
        self.addButton(new GuiButtonNop((IGuiInterface) self, 113, x, t + 216, 73, 20, I18n.get("cnpcplus.trader.addPage")));
        if (page > 0) self.addButton(new GuiButtonNop((IGuiInterface) self, 112, x + 77, t + 216, 73, 20, I18n.get("cnpcplus.trader.removePage")));
    }

    @Inject(method = "save", at = @At("HEAD"), cancellable = true)
    private void cnpcplus$saveTitle(CallbackInfo ci) {
        TraderPageSyncClient.send((GuiNpcTraderSetup) (Object) this, PacketTraderPage.SAVE, TraderPager.getPage(role));
        ci.cancel();
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void cnpcplus$refreshEdges(net.minecraft.client.gui.GuiGraphics g, int x, int y, float partial, CallbackInfo ci) {
        GuiNpcTraderSetup self = (GuiNpcTraderSetup) (Object) this;
        if (self.getButton(115) != null) self.getButton(115).active = TraderPager.getRows(role) > TraderGrid.BASE_ROWS && TraderGrid.edgeEmpty(role, true);
        if (self.getButton(117) != null) self.getButton(117).active = TraderPager.getColumns(role) > TraderGrid.BASE_COLUMNS && TraderGrid.edgeEmpty(role, false);
    }

    @Inject(method = "buttonEvent", at = @At("HEAD"), cancellable = true)
    private void cnpcplus$onPage(GuiButtonNop button, CallbackInfo ci) {
        if (button.id < 110 || button.id > 117) return;
        int action = switch (button.id) {
            case 112 -> PacketTraderPage.DELETE;
            case 113 -> PacketTraderPage.ADD;
            case 114 -> PacketTraderPage.ROW_ADD;
            case 115 -> PacketTraderPage.ROW_REMOVE;
            case 116 -> PacketTraderPage.COLUMN_ADD;
            case 117 -> PacketTraderPage.COLUMN_REMOVE;
            default -> PacketTraderPage.SWITCH;
        };
        if (!TraderPageSyncClient.waiting(this)) TraderPageSyncClient.send((GuiNpcTraderSetup) (Object) this,
                action, TraderPager.getPage(role) + (button.id == 110 ? -1 : 1));
        ci.cancel();
    }

    @Inject(method = "unFocused", at = @At("HEAD"), cancellable = true)
    private void cnpcplus$onUnfocused(GuiTextFieldNop textField, CallbackInfo ci) {
        if (textField.id == 11) {
            this.cnpcplus$applyTitle();
            ci.cancel();
        }
    }

    private void cnpcplus$applyTitle() {
        GuiNpcTraderSetup self = (GuiNpcTraderSetup) (Object) this;
        GuiTextFieldNop tf = self.getTextField(11);
        if (tf != null) {
            int page = TraderPager.getPage(this.role);
            TraderPager.setPageTitle(this.role, page, tf.getValue());
        }
    }
}
