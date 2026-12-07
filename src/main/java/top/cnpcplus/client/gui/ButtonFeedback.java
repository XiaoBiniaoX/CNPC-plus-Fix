package top.cnpcplus.client.gui;

import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import noppes.npcs.shared.client.gui.components.GuiButtonNop;
import noppes.npcs.shared.client.gui.components.GuiWrapper;

/** Execute accepted presses before rendering, or before the owning editor saves. */
public final class ButtonFeedback {
    private static final class Press {
        final Screen screen = Minecraft.getInstance().screen;
        final Object generation;
        final Runnable action;
        final long until = Util.getMillis() + 40;
        int renderDepth;
        Press(AbstractWidget button, Runnable action) {
            generation = button instanceof GuiButtonNop b ? b.gui.getWrapper().npcbuttons : null;
            this.action = action;
        }
    }
    private static final Map<AbstractWidget, Press> presses = new IdentityHashMap<>();
    private static AbstractWidget executing;
    private ButtonFeedback() {}

    public static boolean ownClass(Object object) {
        String name = object.getClass().getName();
        return name.startsWith("noppes.npcs.") || name.startsWith("top.cnpcplus.") || name.startsWith("bin.cnpcplus.");
    }

    public static boolean owns(GuiButtonNop button) {
        return ownClass(button) && button.gui != null && ownClass(button.gui);
    }

    public static boolean defer(AbstractWidget button, Runnable action) {
        if (button == executing || !ownClass(button) || button instanceof GuiButtonNop b && !owns(b)) return false;
        Screen screen = Minecraft.getInstance().screen;
        if (screen == null || !ownClass(screen)) return false;
        if (button.active && button.visible && (!(button instanceof GuiButtonNop b) || b.shown && !b.gui.hasSubGui()))
            presses.putIfAbsent(button, new Press(button, action));
        return true;
    }

    public static void tick() { finish(null); }

    public static void finish(GuiWrapper closing) {
        long now = Util.getMillis();
        for (var entry : java.util.List.copyOf(presses.entrySet())) {
            AbstractWidget button = entry.getKey();
            if (closing != null && (!(button instanceof GuiButtonNop b) || b.gui.getWrapper() != closing)) continue;
            Press press = entry.getValue();
            boolean present = Minecraft.getInstance().screen == press.screen && button.active && button.visible;
            if (button instanceof GuiButtonNop b) {
                present &= !b.gui.hasSubGui() && b.gui.getWrapper().npcbuttons == press.generation;
            } else if (button instanceof PressButton) {
                present &= press.screen.children().contains(button);
            }
            if (!present) { presses.remove(button); continue; }
            if (closing == null && now < press.until) continue;
            presses.remove(button);
            executing = button;
            try { press.action.run(); }
            finally { executing = null; }
        }
    }

    public static boolean pressed(AbstractWidget button) { return presses.containsKey(button); }

    public static void begin(AbstractWidget button, GuiGraphics graphics) {
        Press press = presses.get(button);
        if (press == null || press.renderDepth++ != 0) return;
        graphics.pose().pushPose();
        graphics.pose().translate(0, 1, 0);
    }

    public static void end(AbstractWidget button, GuiGraphics graphics) {
        Press press = presses.get(button);
        if (press == null || --press.renderDepth != 0) return;
        graphics.pose().popPose();
        int x = button.getX(), y = button.getY(), w = button.getWidth(), h = button.getHeight();
        graphics.hLine(x, x + w - 1, y, 0xff373737);
        graphics.vLine(x, y, y + h - 1, 0xff373737);
        graphics.hLine(x + 1, x + w - 2, y + 1, 0xff666666);
        graphics.hLine(x + 1, x + w - 1, y + h - 1, 0xffeeeeee);
        graphics.vLine(x + w - 1, y + 1, y + h - 1, 0xffeeeeee);
    }
}
