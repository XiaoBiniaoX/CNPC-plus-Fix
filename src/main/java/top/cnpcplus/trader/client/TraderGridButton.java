package top.cnpcplus.trader.client;

import net.minecraft.client.resources.language.I18n;
import noppes.npcs.shared.client.gui.components.GuiButtonNop;
import noppes.npcs.shared.client.gui.listeners.IGuiInterface;

/** Uses the shared CNPC button feedback before the server rebuilds the layout. */
public final class TraderGridButton extends GuiButtonNop {
    public TraderGridButton(IGuiInterface gui, int id, int x, int y, int width, String key) {
        super(gui, id, x, y, width, 20, I18n.get("cnpcplus.trader." + key));
    }
}
