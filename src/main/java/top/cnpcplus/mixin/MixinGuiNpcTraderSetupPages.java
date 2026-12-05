package top.cnpcplus.mixin;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import noppes.npcs.client.gui.roles.GuiNpcTraderSetup;
import noppes.npcs.roles.RoleTrader;
import noppes.npcs.shared.client.gui.components.GuiButtonNop;
import noppes.npcs.shared.client.gui.components.GuiLabel;
import noppes.npcs.shared.client.gui.components.GuiTextFieldNop;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpcplus.trader.TraderGrid;
import top.cnpcplus.trader.TraderPager;
import top.cnpcplus.trader.client.TraderGridClient;
import top.cnpcplus.trader.client.TraderGridButton;
import top.cnpcplus.trader.network.PacketTraderPage;

@Mixin(value = GuiNpcTraderSetup.class, remap = false)
public class MixinGuiNpcTraderSetupPages {
    @Shadow private RoleTrader role;

    @ModifyConstant(method = "m_7856_", constant = {@Constant(intValue = 260), @Constant(intValue = 340)})
    private int cnpcplus$moveOptions(int value) { return value + (TraderPager.getColumns(role) - 3) * 94; }

    @ModifyConstant(method = "m_7286_", constant = @Constant(intValue = 18, ordinal = 0))
    private int cnpcplus$tradeCount(int value) { return TraderGrid.count(role); }

    @ModifyConstant(method = "m_7286_", constant = @Constant(intValue = 3))
    private int cnpcplus$columns(int value) { return TraderPager.getColumns(role); }

    @Inject(method = "m_7856_", at = @At("TAIL"))
    private void cnpcplus$pageControls(CallbackInfo ci) {
        GuiNpcTraderSetup self = (GuiNpcTraderSetup) (Object) this;
        self.wrapper.labels.remove(0);
        self.wrapper.textfields.remove(0);
        int page = TraderPager.getPage(role), count = TraderPager.getPageCount(role);
        int x = self.guiLeft + 260 + (TraderPager.getColumns(role) - 3) * 94, y = self.guiTop;
        self.addLabel(new GuiLabel(8, "cnpcplus.trader.pagetitle", x, y + 112));
        GuiTextFieldNop title = new GuiTextFieldNop(11, (Screen) self, x, y + 122, 150, 20, TraderPager.getPageTitle(role));
        title.setMaxLength(256);
        self.addTextField(title);
        self.addLabel(new GuiLabel(9, (page + 1) + "/" + count, x + 120, y + 112));
        String[] keys = {"addrow", "removerow", "addcolumn", "removecolumn"};
        for (int i = 0; i < 4; i++) {
            TraderGridButton button = new TraderGridButton(self, 114 + i, x + i % 2 * 77, y + 148 + i / 2 * 21, 73, keys[i]);
            button.active = switch (i) {
                case 0 -> TraderPager.getRows(role) < TraderGrid.MAX_ROWS;
                case 1 -> TraderPager.getRows(role) > TraderGrid.BASE_ROWS && TraderGrid.edgeEmpty(role, true);
                case 2 -> TraderPager.getColumns(role) < TraderGrid.MAX_COLUMNS;
                default -> TraderPager.getColumns(role) > TraderGrid.BASE_COLUMNS && TraderGrid.edgeEmpty(role, false);
            };
            self.addButton(button);
        }
        if (page > 0) self.addButton(new GuiButtonNop(self, 110, x, y + 194, 73, 20, I18n.get("cnpcplus.trader.prev")));
        if (page + 1 < count) self.addButton(new GuiButtonNop(self, 111, x + 77, y + 194, 73, 20, I18n.get("cnpcplus.trader.next")));
        self.addButton(new GuiButtonNop(self, 113, x, y + 216, 73, 20, I18n.get("cnpcplus.trader.addpage")));
        if (page > 0) self.addButton(new GuiButtonNop(self, 112, x + 77, y + 216, 73, 20, I18n.get("cnpcplus.trader.remove")));
    }

    @Inject(method = "save", at = @At("HEAD"), cancellable = true)
    private void cnpcplus$saveTitle(CallbackInfo ci) {
        TraderGridClient.send((GuiNpcTraderSetup) (Object) this, PacketTraderPage.SAVE, TraderPager.getPage(role));
        ci.cancel();
    }

    @Inject(method = "m_88315_", at = @At("HEAD"))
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
        if (!TraderGridClient.waiting(this)) TraderGridClient.send((GuiNpcTraderSetup) (Object) this,
                action, TraderPager.getPage(role) + (button.id == 110 ? -1 : 1));
        ci.cancel();
    }

    @Inject(method = "unFocused", at = @At("HEAD"), cancellable = true)
    private void cnpcplus$onUnfocused(GuiTextFieldNop field, CallbackInfo ci) {
        if (field.id == 11) {
            TraderPager.setPageTitle(role, TraderPager.getPage(role), field.getValue());
            ci.cancel();
        }
    }
}
