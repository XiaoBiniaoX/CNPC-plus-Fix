package bin.cnpcplus.client.gui;

import bin.cnpcplus.mixin.gui.GuiScreenButtonsAccess;
import bin.cnpcplus.mixin.gui.GuiButtonHoverAccess;
import bin.cnpcplus.trader.client.TraderGridClient;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import noppes.npcs.client.gui.util.GuiContainerNPCInterface;
import noppes.npcs.client.gui.util.GuiMenuSideButton;
import noppes.npcs.client.gui.util.GuiMenuTopButton;
import noppes.npcs.client.gui.util.GuiNPCInterface;

/** Replay the accepted native click before drawing, with its original mouse coordinates. */
@Mod.EventBusSubscriber(modid = "cnpcplus", value = Side.CLIENT)
public final class ButtonFeedback {
    private static final class Press {
        final GuiScreen screen;
        final Runnable action;
        final long until = System.nanoTime() + 40_000_000L;
        Press(GuiScreen screen, Runnable action) { this.screen = screen; this.action = action; }
    }
    private static final Map<GuiButton, Press> presses = new LinkedHashMap<>();
    private ButtonFeedback() {}

    private static boolean owned(Object object) {
        if (object == null) return false;
        String name = object.getClass().getName();
        return name.startsWith("noppes.npcs.") || name.startsWith("bin.cnpcplus.");
    }

    public static boolean applies(GuiScreen screen, GuiButton button) {
        String name = button.getClass().getSimpleName();
        return owned(screen) && (owned(button) || button.getClass() == GuiButton.class)
                && !name.contains("Slider") && !(button instanceof QuestObjectiveList);
    }

    private static boolean active(GuiScreen screen) {
        GuiScreen current = Minecraft.getMinecraft().currentScreen;
        if (current instanceof GuiNPCInterface && ((GuiNPCInterface) current).hasSubGui())
            return ((GuiNPCInterface) current).getSubGui() == screen;
        if (current instanceof GuiContainerNPCInterface && ((GuiContainerNPCInterface) current).hasSubGui())
            return ((GuiContainerNPCInterface) current).getSubGui() == screen;
        return current == screen;
    }

    public static void queue(GuiScreen screen, GuiButton button, Runnable action) {
        if (presses.containsKey(button) || TraderGridClient.waiting(screen)) return;
        presses.put(button, new Press(screen, action));
        button.playPressSound(Minecraft.getMinecraft().getSoundHandler());
    }

    public static boolean click(GuiScreen screen, GuiButton button, Minecraft mc, int x, int y, Runnable action) {
        if (!applies(screen, button)) return button.mousePressed(mc, x, y);
        if (button.enabled && button.visible && x >= button.x && x < button.x + button.width
                && y >= button.y && y < button.y + button.height
                && (!(button instanceof GuiMenuTopButton) || !((GuiMenuTopButton) button).active)
                && (!(button instanceof GuiMenuSideButton) || !((GuiMenuSideButton) button).active)) {
            queue(screen, button, () -> {
                // Native tabs test cached hover; replay the accepted click after pointer movement.
                if (button instanceof GuiMenuTopButton) ((GuiMenuTopButton) button).hover = true;
                if (button instanceof GuiMenuSideButton) ((GuiButtonHoverAccess) button).cnpcplus$hovered(true);
                if (button.mousePressed(mc, x, y)) action.run();
            });
        }
        return false;
    }

    public static void dispatch(GuiScreen screen, GuiButton button) {
        GuiScreenButtonsAccess access = (GuiScreenButtonsAccess) screen;
        GuiScreenEvent.ActionPerformedEvent.Pre event = new GuiScreenEvent.ActionPerformedEvent.Pre(screen, button, access.cnpcplus$buttons());
        if (MinecraftForge.EVENT_BUS.post(event)) return;
        try { access.cnpcplus$action(event.getButton()); }
        catch (IOException e) { throw new IllegalStateException("Button action failed", e); }
        if (active(screen)) MinecraftForge.EVENT_BUS.post(new GuiScreenEvent.ActionPerformedEvent.Post(screen, event.getButton(), access.cnpcplus$buttons()));
    }

    public static void cancel(GuiScreen screen) { presses.values().removeIf(press -> press.screen == screen); }

    public static void flush(GuiScreen screen) { run(screen); }

    private static void run(GuiScreen closing) {
        long now = System.nanoTime();
        for (Map.Entry<GuiButton, Press> entry : new ArrayList<>(presses.entrySet())) {
            Press press = entry.getValue();
            if (presses.get(entry.getKey()) != press) continue;
            if (!active(press.screen)) { presses.remove(entry.getKey()); continue; }
            if (closing == null ? now < press.until : press.screen != closing) continue;
            presses.remove(entry.getKey());
            press.action.run();
        }
    }

    @SubscribeEvent public static void frame(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.START) run(null);
    }

    public static boolean pressed(GuiButton button) { return presses.containsKey(button); }

    public static void draw(GuiButton button, Minecraft mc, int x, int y, float partial) {
        if (!pressed(button)) { button.drawButton(mc, x, y, partial); return; }
        GlStateManager.pushMatrix();
        GlStateManager.translate(0, 1, 0);
        button.drawButton(mc, x, y, partial);
        GlStateManager.popMatrix();
    }
}
