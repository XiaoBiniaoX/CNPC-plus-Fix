package bin.cnpcplus.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.SoundHandler;
import net.minecraft.client.gui.GuiButton;
import noppes.npcs.api.handler.data.IQuestObjective;
import noppes.npcs.client.CustomNpcResourceListener;
import org.lwjgl.input.Mouse;

/** Three visible requirements, matching the 1.20.1 quest log. Objective handles stay live. */
public final class QuestObjectiveList extends GuiButton {
    private final IQuestObjective[] objectives;
    private final int maxOffset;
    private final int thumbHeight;
    private int offset;
    private double grabY;
    private boolean dragging;

    public QuestObjectiveList(int x, int y, IQuestObjective[] objectives) {
        super(3, x, y, 170, 38, "");
        this.objectives = objectives;
        maxOffset = Math.max(0, objectives.length - 3);
        thumbHeight = maxOffset > 0 ? Math.max(8, 32 * 3 / objectives.length) : 32;
    }

    @Override
    public void drawButton(Minecraft mc, int mouseX, int mouseY, float partialTicks) {
        if (!visible) return;
        if (isMouseOver(mouseX, mouseY)) mouseScrolled(mouseX, mouseY, Mouse.getDWheel());
        mouseDragged(mc, mouseX, mouseY);
        drawRect(x, y, x + width, y + height, 0xff555555);
        drawRect(x + 1, y + 1, x + width, y + height, 0xffffffff);
        drawRect(x + 1, y + 1, x + width - 1, y + height - 1, 0xffa0a0a0);
        for (int row = 0; row < 3 && offset + row < objectives.length; row++) {
            // The legacy font clips at a character boundary instead of wrapping into the next row.
            String text = mc.fontRenderer.trimStringToWidth("- " + objectives[offset + row].getText(),
                    width - (maxOffset > 0 ? 13 : 6));
            mc.fontRenderer.drawString(text, x + 3, y + 4 + row * 10, CustomNpcResourceListener.DefaultTextColor);
        }
        if (maxOffset > 0) {
            int thumbY = y + 3 + (32 - thumbHeight) * offset / maxOffset;
            drawRect(x + 161, y + 3, x + 167, y + 35, 0xff555555);
            drawRect(x + 161, thumbY, x + 167, thumbY + thumbHeight, 0xffeeeeee);
            drawRect(x + 162, thumbY + 1, x + 167, thumbY + thumbHeight, 0xff555555);
            drawRect(x + 162, thumbY + 1, x + 166, thumbY + thumbHeight - 1, 0xffb0b0b0);
        }
    }

    private boolean isMouseOver(int mouseX, int mouseY) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    public boolean mouseScrolled(int mouseX, int mouseY, int delta) {
        if (maxOffset == 0 || delta == 0 || !isMouseOver(mouseX, mouseY)) return false;
        offset = Math.max(0, Math.min(maxOffset, offset + (delta > 0 ? -1 : 1)));
        return true;
    }

    @Override
    public boolean mousePressed(Minecraft mc, int mouseX, int mouseY) {
        if (!visible || !enabled || maxOffset == 0 || mouseX < x + 161 || mouseX >= x + 167
                || mouseY < y + 3 || mouseY >= y + 35) return false;
        int thumbY = y + 3 + (32 - thumbHeight) * offset / maxOffset;
        grabY = mouseY >= thumbY && mouseY < thumbY + thumbHeight ? mouseY - thumbY : thumbHeight / 2.0;
        dragging = true;
        mouseDragged(mc, mouseX, mouseY);
        return true;
    }

    @Override
    protected void mouseDragged(Minecraft mc, int mouseX, int mouseY) {
        if (dragging) {
            double fraction = (mouseY - y - 3 - grabY) / (32 - thumbHeight);
            offset = (int) Math.round(Math.max(0, Math.min(1, fraction)) * maxOffset);
        }
    }

    @Override
    public void mouseReleased(int mouseX, int mouseY) {
        dragging = false;
    }

    @Override
    public void playPressSound(SoundHandler soundHandler) { }
}
