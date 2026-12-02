package top.cnpcplus.client.gui;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.ResourceLocation;
import noppes.npcs.shared.client.gui.components.GuiBasic;
import noppes.npcs.shared.client.gui.components.GuiButtonNop;
import noppes.npcs.shared.client.gui.components.GuiLabel;
import noppes.npcs.shared.client.gui.components.GuiTextFieldNop;
import noppes.npcs.shared.client.gui.listeners.ITextfieldListener;
import top.cnpcplus.bossbar.BossBarSettings;
import java.util.function.IntConsumer;

/** Edits a private draft; the existing display save packet remains the authority. */
public class SubGuiColorWheel extends GuiBasic implements ITextfieldListener {
    private static final int RADIUS = 56;
    private final IntConsumer accept;
    protected int rgb;
    private float hue, saturation, value;
    private boolean updatingFields;
    private boolean hexValid = true;
    private int dragging; // 1 = wheel, 2 = brightness
    private ResourceLocation wheel;

    public SubGuiColorWheel(int color, IntConsumer accept) {
        this.accept = accept;
        rgb = color & 0xFFFFFF;
        fromRgb();
        imageWidth = 296;
        imageHeight = 216;
        setBackground("menubg.png");
    }

    @Override
    public void m_7856_() {
        super.m_7856_();
        String[] names = {"R", "G", "B"};
        for (int i = 0; i < 3; i++) {
            int channel = i, y = guiTop + 72 + i * 23;
            addLabel(new GuiLabel(10 + i, names[i], guiLeft + 154, y + 5));
            GuiTextFieldNop field = new GuiTextFieldNop(10 + i, this, guiLeft + 170, y, 48, 20,
                    Integer.toString((rgb >> (16 - i * 8)) & 255));
            field.setNumbersOnly().setMinMaxDefault(0, 255, (rgb >> (16 - i * 8)) & 255);
            field.setMaxLength(3);
            field.setResponder(text -> editChannel(channel, text));
            addTextField(field);
        }
        GuiTextFieldNop hex = new GuiTextFieldNop(13, this, guiLeft + 154, guiTop + 150, 82, 20,
                String.format("#%06X", rgb)) {
            @Override public int getTextColor() { return hexValid ? 0xE0E0E0 : 0xFF7777; }
        };
        hex.setMaxLength(7);
        hex.setResponder(this::editHex);
        addTextField(hex);
        addButton(new GuiButtonNop(this, 1, guiLeft + 98, guiTop + 188, 100, 20, "gui.done"));
        if (wheel == null) createWheel();
    }

    private void editChannel(int channel, String text) {
        if (updatingFields) return;
        try {
            int number = Integer.parseInt(text);
            if (number < 0 || number > 255) return;
            int shift = 16 - channel * 8;
            rgb = (rgb & ~(255 << shift)) | (number << shift);
            fromRgb();
            syncFields(10 + channel);
        } catch (NumberFormatException ignored) { /* An empty draft must not reset the other channels. */ }
    }

    private void editHex(String text) {
        if (updatingFields) return;
        String digits = text.startsWith("#") ? text.substring(1) : text;
        hexValid = digits.matches("[0-9a-fA-F]{6}");
        if (!hexValid) return;
        rgb = Integer.parseInt(digits, 16);
        fromRgb();
        syncFields(13);
    }

    private void fromRgb() {
        float[] hsv = BossBarSettings.rgbToHsv(rgb);
        // Retain the chosen hue at grey/black so the brightness control is reversible.
        if (hsv[1] > 0) hue = hsv[0];
        if (hsv[2] > 0) saturation = hsv[1];
        value = hsv[2];
    }

    private void fromHsv() {
        rgb = BossBarSettings.hsvToRgb(hue, saturation, value);
        syncFields(-1);
    }

    private void syncFields(int editing) {
        updatingFields = true;
        try {
            for (int i = 0; i < 3; i++) if (editing != 10 + i)
                getTextField(10 + i).setValue(Integer.toString((rgb >> (16 - i * 8)) & 255));
            if (editing != 13) {
                hexValid = true;
                getTextField(13).setValue(String.format("#%06X", rgb));
            }
        } finally {
            updatingFields = false;
        }
    }

    private void createWheel() {
        int size = RADIUS * 2;
        NativeImage image = new NativeImage(size, size, false);
        DynamicTexture texture = null;
        try {
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                double dx = x + 0.5 - RADIUS, dy = y + 0.5 - RADIUS;
                float distance = (float) Math.hypot(dx, dy);
                float h = (float) (Math.atan2(dy, dx) / (Math.PI * 2));
                int color = BossBarSettings.hsvToRgb(h, distance / RADIUS, 1);
                int alpha = Math.round(Math.max(0, Math.min(1, RADIUS - distance)) * 255);
                // NativeImage stores ABGR, not Java's ARGB.
                image.setPixelRGBA(x, y, alpha << 24 | (color & 255) << 16 | (color & 0xFF00) | (color >> 16));
            }
        }
            texture = new DynamicTexture(image);
            wheel = minecraft.getTextureManager().register("cnpcplus_color_wheel", texture);
        } catch (RuntimeException | Error e) {
            if (texture == null) image.close();
            else texture.close();
            throw e;
        }
    }

    @Override
    public boolean m_6375_(double x, double y, int button) {
        if (button == 0) {
            if (Math.hypot(x - (guiLeft + 72), y - (guiTop + 118)) <= RADIUS) dragging = 1;
            else if (x >= guiLeft + 244 && x < guiLeft + 264 && y >= guiTop + 72 && y <= guiTop + 138) dragging = 2;
            if (dragging != 0) {
                pick(x, y);
                return true; // Before GuiWrapper: do not unfocus RGB fields or rebuild controls.
            }
        }
        return super.m_6375_(x, y, button);
    }

    @Override
    public boolean m_7979_(double x, double y, int button, double dx, double dy) {
        if (button == 0 && dragging != 0) {
            pick(x, y);
            return true;
        }
        return super.m_7979_(x, y, button, dx, dy);
    }

    @Override
    public boolean m_6348_(double x, double y, int button) {
        if (button == 0 && dragging != 0) {
            pick(x, y);
            dragging = 0;
            return true;
        }
        return super.m_6348_(x, y, button);
    }

    private void pick(double x, double y) {
        if (dragging == 1) {
            double dx = x - (guiLeft + 72), dy = y - (guiTop + 118);
            hue = (float) (Math.atan2(dy, dx) / (Math.PI * 2));
            saturation = (float) Math.min(1, Math.hypot(dx, dy) / RADIUS);
        } else {
            value = (float) Math.max(0, Math.min(1, 1 - (y - (guiTop + 72)) / 66));
        }
        fromHsv();
    }

    @Override
    public void unFocused(GuiTextFieldNop field) {
        if (field.id == 13) editHex(field.getValue());
        else editChannel(field.id - 10, field.getValue());
        syncFields(-1);
    }

    @Override
    public void buttonEvent(GuiButtonNop button) {
        if (button.id == 1) close();
    }

    @Override
    public void save() {
        try { if (accept != null) accept.accept(rgb); }
        finally { releaseWheel(); }
    }

    private void releaseWheel() {
        dragging = 0;
        if (wheel != null) {
            ResourceLocation released = wheel;
            wheel = null;
            minecraft.getTextureManager().release(released);
        }
    }

    @Override public void removed() {
        releaseWheel();
        super.removed();
    }

    @Override
    public void m_88315_(GuiGraphics g, int mx, int my, float partialTicks) {
        super.m_88315_(g, mx, my, partialTicks);
        if (hasSubGui()) return;
        g.drawString(font, I18n.get("gui.color"), guiLeft + 12, guiTop + 12, 0x202020, false);
        g.drawString(font, I18n.get("gui.color"), guiLeft + 16, guiTop + 42, 0x202020, false);
        if (wheel != null) {
            RenderSystem.enableBlend();
            RenderSystem.setShaderColor(value, value, value, 1);
            try { g.blit(wheel, guiLeft + 16, guiTop + 62, 0, 0, RADIUS * 2, RADIUS * 2, RADIUS * 2, RADIUS * 2); }
            finally { RenderSystem.setShaderColor(1, 1, 1, 1); }
        }
        double angle = hue * Math.PI * 2;
        int px = guiLeft + 72 + Math.round((float) Math.cos(angle) * saturation * RADIUS);
        int py = guiTop + 118 + Math.round((float) Math.sin(angle) * saturation * RADIUS);
        g.fill(px - 3, py - 3, px + 4, py + 4, 0xFF101010);
        g.fill(px - 2, py - 2, px + 3, py + 3, 0xFFFFFFFF);
        g.fill(px - 1, py - 1, px + 2, py + 2, 0xFF000000 | rgb);
        g.drawString(font, I18n.get("cnpcplus.bossbar.brightness"), guiLeft + 232, guiTop + 58, 0x202020, false);
        for (int row = 0; row <= 66; row++) {
            g.fill(guiLeft + 246, guiTop + 72 + row, guiLeft + 262, guiTop + 73 + row,
                    0xFF000000 | BossBarSettings.hsvToRgb(hue, saturation, 1 - row / 66f));
        }
        int vy = guiTop + 72 + Math.round((1 - value) * 66);
        g.fill(guiLeft + 243, vy - 1, guiLeft + 265, vy + 2, 0xFFFFFFFF);
        g.fill(guiLeft + 57, guiTop + 178, guiLeft + 239, guiTop + 186, 0xFF000000 | rgb);
    }
}
