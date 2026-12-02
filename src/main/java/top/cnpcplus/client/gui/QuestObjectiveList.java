package top.cnpcplus.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import noppes.npcs.api.handler.data.IQuestObjective;
import noppes.npcs.client.CustomNpcResourceListener;

/** Three visible requirements; objective handles stay live as inventory/progress changes. */
public final class QuestObjectiveList extends AbstractWidget {
    private final IQuestObjective[] objectives;
    private final int maxOffset;
    private final int thumbHeight;
    private int offset;
    private double grabY;
    private boolean dragging;

    public QuestObjectiveList(int x, int y, IQuestObjective[] objectives) {
        super(x, y, 170, 38, Component.translatable("quest.objectives"));
        this.objectives = objectives;
        maxOffset = Math.max(0, objectives.length - 3);
        thumbHeight = maxOffset > 0 ? Math.max(8, 32 * 3 / objectives.length) : 32;
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        int x = getX(), y = getY();
        // Minecraft slot bevel: dark top/left, light bottom/right.
        graphics.fill(x, y, x + width, y + height, 0xff555555);
        graphics.fill(x + 1, y + 1, x + width, y + height, 0xffffffff);
        graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, 0xffa0a0a0);
        var font = Minecraft.getInstance().font;
        int color = CustomNpcResourceListener.DefaultTextColor;
        graphics.enableScissor(x + 3, y + 3, x + width - (maxOffset > 0 ? 10 : 3), y + height - 3);
        for (int row = 0; row < 3 && offset + row < objectives.length; row++) {
            graphics.drawString(font, Component.literal("- ").append(objectives[offset + row].getMCText()),
                    x + 3, y + 4 + row * 10, color, false);
        }
        graphics.disableScissor();
        if (maxOffset > 0) {
            int thumbY = y + 3 + (32 - thumbHeight) * offset / maxOffset;
            graphics.fill(x + 161, y + 3, x + 167, y + 35, 0xff555555);
            graphics.fill(x + 161, thumbY, x + 167, thumbY + thumbHeight, 0xffeeeeee);
            graphics.fill(x + 162, thumbY + 1, x + 167, thumbY + thumbHeight, 0xff555555);
            graphics.fill(x + 162, thumbY + 1, x + 166, thumbY + thumbHeight - 1, 0xffb0b0b0);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        double delta = vertical != 0 ? vertical : horizontal;
        if (maxOffset == 0 || delta == 0 || !isMouseOver(mouseX, mouseY)) return false;
        offset = Math.max(0, Math.min(maxOffset, offset + (delta > 0 ? -1 : 1)));
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0 || maxOffset == 0 || mouseX < getX() + 161 || mouseX >= getX() + 167
                || mouseY < getY() + 3 || mouseY >= getY() + 35) return false;
        int thumbY = getY() + 3 + (32 - thumbHeight) * offset / maxOffset;
        grabY = mouseY >= thumbY && mouseY < thumbY + thumbHeight ? mouseY - thumbY : thumbHeight / 2.0;
        dragging = true;
        onDrag(mouseX, mouseY, 0, 0);
        return true;
    }

    @Override
    protected void onDrag(double mouseX, double mouseY, double dragX, double dragY) {
        if (dragging) {
            double fraction = (mouseY - getY() - 3 - grabY) / (32 - thumbHeight);
            offset = (int)Math.round(Math.max(0, Math.min(1, fraction)) * maxOffset);
        }
    }

    @Override
    public void onRelease(double mouseX, double mouseY) {
        dragging = false;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
