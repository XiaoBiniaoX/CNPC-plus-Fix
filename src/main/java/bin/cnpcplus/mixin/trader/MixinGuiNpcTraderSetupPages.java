package bin.cnpcplus.mixin.trader;

import bin.cnpcplus.craftingview.network.CraftingViewNetwork;
import bin.cnpcplus.trader.TraderPager;
import bin.cnpcplus.trader.TraderGrid;
import bin.cnpcplus.trader.client.TraderGridClient;
import bin.cnpcplus.trader.network.PacketTraderPage;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.util.text.translation.I18n;
import noppes.npcs.client.gui.roles.GuiNpcTraderSetup;
import noppes.npcs.client.gui.util.GuiNpcButton;
import noppes.npcs.client.gui.util.GuiNpcLabel;
import noppes.npcs.client.gui.util.GuiNpcTextField;
import noppes.npcs.roles.RoleTrader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Per-page layout controls, preserving the native matching and market data. */
@Mixin(GuiNpcTraderSetup.class)
public class MixinGuiNpcTraderSetupPages {

    @Shadow(remap = false)
    private RoleTrader role;

    @ModifyConstant(method = "func_73866_w_", constant = {@Constant(intValue = 260), @Constant(intValue = 340)}, remap = false, require = 1)
    private int cnpcplus$moveOptions(int value) { return value + (TraderPager.getColumns(role) - 3) * 94; }

    @ModifyConstant(method = "func_146976_a", constant = @Constant(intValue = 18, ordinal = 0), remap = false, require = 1)
    private int cnpcplus$count(int value) { return TraderGrid.count(role); }

    @ModifyConstant(method = "func_146976_a", constant = @Constant(intValue = 3), remap = false, require = 2)
    private int cnpcplus$columns(int value) { return TraderPager.getColumns(role); }

    @Inject(method = "func_73866_w_", at = @At("TAIL"), remap = false)
    private void cnpcplus$pageControls(CallbackInfo ci) {
        GuiNpcTraderSetup self = (GuiNpcTraderSetup) (Object) this;
        int page = TraderPager.getPage(role);
        int count = TraderPager.getPageCount(role);
        self.getTextField(0).setVisible(false);
        self.getTextField(0).enabled = false;
        self.getLabel(0).label = "";
        int x = self.field_147003_i + 260 + (TraderPager.getColumns(role) - 3) * 94, y = self.field_147009_r;
        self.addLabel(new GuiNpcLabel(8, "cnpcplus.trader.pagetitle", x, y + 112));
        GuiNpcTextField title = new GuiNpcTextField(11, self, x, y + 122, 150, 20, TraderPager.getPageTitle(role));
        title.setMaxStringLength(256);
        self.addTextField(title);
        self.addLabel(new GuiNpcLabel(9, (page + 1) + "/" + count, x + 120, y + 112));
        String[] keys = {"addrow", "removerow", "addcolumn", "removecolumn"};
        for (int i = 0; i < keys.length; i++) {
            self.addButton(new GuiNpcButton(114 + i, x + i % 2 * 77, y + 148 + i / 2 * 21, 73, 20, "cnpcplus.trader." + keys[i]));
        }
        self.getButton(114).enabled = TraderPager.getRows(role) < TraderGrid.MAX_ROWS;
        self.getButton(116).enabled = TraderPager.getColumns(role) < TraderGrid.MAX_COLUMNS;
        if (page > 0) self.addButton(new GuiNpcButton(110, x, y + 194, 73, 20, "cnpcplus.trader.prev"));
        if (page + 1 < count) self.addButton(new GuiNpcButton(111, x + 77, y + 194, 73, 20, "cnpcplus.trader.next"));
        self.addButton(new GuiNpcButton(113, x, y + 216, 73, 20, "cnpcplus.trader.addpage"));
        if (page > 0) self.addButton(new GuiNpcButton(112, x + 77, y + 216, 73, 20, "cnpcplus.trader.remove"));
    }

    @Inject(method = "save", at = @At("HEAD"), cancellable = true, remap = false, require = 1)
    private void cnpcplus$saveTitle(CallbackInfo ci) {
        TraderGridClient.send((GuiNpcTraderSetup) (Object) this, PacketTraderPage.SAVE, TraderPager.getPage(role));
        ci.cancel();
    }

    @Inject(method = "func_73863_a", at = @At("HEAD"), remap = false, require = 1)
    private void cnpcplus$refreshEdges(int x, int y, float partial, CallbackInfo ci) {
        GuiNpcTraderSetup self = (GuiNpcTraderSetup) (Object) this;
        self.getButton(115).enabled = TraderPager.getRows(role) > TraderGrid.BASE_ROWS && TraderGrid.edgeEmpty(role, true);
        self.getButton(117).enabled = TraderPager.getColumns(role) > TraderGrid.BASE_COLUMNS && TraderGrid.edgeEmpty(role, false);
    }

    @Inject(method = "func_146284_a", at = @At("HEAD"), cancellable = true, remap = false)
    private void cnpcplus$onPage(GuiButton button, CallbackInfo ci) {
        if (button.id < 110 || button.id > 117) return;
        GuiNpcTraderSetup self = (GuiNpcTraderSetup) (Object) this;
        int action;
        switch (button.id) {
            case 112: action = PacketTraderPage.DELETE; break;
            case 113: action = PacketTraderPage.ADD; break;
            case 114: action = PacketTraderPage.ROW_ADD; break;
            case 115: action = PacketTraderPage.ROW_REMOVE; break;
            case 116: action = PacketTraderPage.COLUMN_ADD; break;
            case 117: action = PacketTraderPage.COLUMN_REMOVE; break;
            default: action = PacketTraderPage.SWITCH;
        }
        if (!TraderGridClient.waiting(this)) TraderGridClient.send(self, action,
                TraderPager.getPage(role) + (button.id == 110 ? -1 : 1));
        ci.cancel();
    }

    @Inject(method = "unFocused", at = @At("HEAD"), cancellable = true, remap = false)
    private void cnpcplus$onUnfocused(GuiNpcTextField textField, CallbackInfo ci) {
        GuiNpcTraderSetup self = (GuiNpcTraderSetup) (Object) this;
        if (self.getTextField(11) == textField) {
            this.cnpcplus$applyTitle();
            ci.cancel();
        }
    }

    @Unique
    private void cnpcplus$applyTitle() {
        GuiNpcTraderSetup self = (GuiNpcTraderSetup) (Object) this;
        GuiNpcTextField tf = self.getTextField(11);
        if (tf != null) {
            TraderPager.setPageTitle(role, TraderPager.getPage(role), tf.getText());
        }
    }
}
