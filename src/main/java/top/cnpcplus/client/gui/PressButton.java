package top.cnpcplus.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** Explicit opt-in; vanilla and other mods' widgets are untouched. */
public final class PressButton extends Button {
    private PressButton(Builder builder) { super(builder); }

    public static Builder builder(Component label, OnPress action) {
        return new Builder(label, action) {
            @Override public Button build() { return new PressButton(this); }
        };
    }

    @Override public void onPress() {
        if (!ButtonFeedback.defer(this, this::onPress)) super.onPress();
    }

    @Override public void renderWidget(GuiGraphics graphics, int x, int y, float partial) {
        ButtonFeedback.begin(this, graphics);
        super.renderWidget(graphics, x, y, partial);
        ButtonFeedback.end(this, graphics);
    }
}
