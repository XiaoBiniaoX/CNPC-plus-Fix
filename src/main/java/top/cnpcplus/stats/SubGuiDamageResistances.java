package top.cnpcplus.stats;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import noppes.npcs.Resistances;
import noppes.npcs.shared.client.gui.components.*;
import noppes.npcs.shared.client.gui.listeners.ISliderListener;
import noppes.npcs.shared.client.gui.listeners.ITextfieldListener;

public final class SubGuiDamageResistances extends GuiBasic implements ISliderListener, ITextfieldListener {
    private final Resistances resistance;
    private int offset;
    private int rows = 7;
    private boolean dragging;
    private boolean advanced;
    private int panelLeft, panelWidth;
    private static final int NATIVE_TAB = 100, ADVANCED_TAB = 101;
    private static final String[] NATIVE_NAMES = {"cnpcplus.resistance.knockback", "item.minecraft.arrow", "stats.melee", "stats.explosion"};
    private static final ItemStack[] NATIVE_ICONS = {new ItemStack(Items.IRON_CHESTPLATE), new ItemStack(Items.ARROW), new ItemStack(Items.IRON_SWORD), new ItemStack(Items.TNT)};
    private static final String[] ICONS = {
        "flint_and_steel", "lightning_rod", "fire_charge", "lava_bucket", "magma_block", "stone", "pig_spawn_egg", "water_bucket",
        "bread", "cactus", "feather", "elytra", "bedrock", "barrier", "potion", "wither_rose", "dragon_breath", "cod_bucket",
        "sweet_berries", "powder_snow_bucket", "pointed_dripstone", "sand", "anvil", "pointed_dripstone", "bee_spawn_egg",
        "zombie_spawn_egg", "wolf_spawn_egg", "iron_sword", "arrow", "trident", "bow", "firework_rocket", "fire_charge",
        "fire_charge", "wither_skeleton_skull", "snowball", "splash_potion", "enchanted_book", "tnt", "tnt", "sculk_shrieker",
        "respawn_anchor", "barrier", "command_block", "wind_charge", "campfire", "llama_spawn_egg"
    };

    public SubGuiDamageResistances(Resistances resistance) {
        this.resistance = resistance;
        imageWidth = 454;
        imageHeight = 248;
        drawDefaultBackground = false;
        setBackground("menubg.png");
    }
    @Override public void init() {
        commit();
        imageWidth = Math.min(454, width - 12);
        rows = Math.max(3, Math.min(7, (height - 104) / 24));
        offset = Math.min(offset, DamageResistanceTable.TYPES.length - rows);
        imageHeight = 68 + rows * 24;
        super.init();
        guiTop = Math.min((height - imageHeight) / 2 + 18, height - imageHeight - 6);
        panelLeft = guiLeft + 108;
        panelWidth = imageWidth - 108;
        tab(NATIVE_TAB, 0, "cnpcplus.resistance.native", Items.GRASS_BLOCK, !advanced);
        tab(ADVANCED_TAB, 28, "cnpcplus.resistance.advanced", Items.SMITHING_TABLE, advanced);
        DamageResistanceTable.values(resistance);
        row(-1, guiTop + 8);
        if (advanced) {
            for (int n = 0; n < rows && offset + n < DamageResistanceTable.TYPES.length; n++) row(offset + n, guiTop + 38 + n * 24);
        } else {
            for (int n = 0; n < 3; n++) row(n, guiTop + 38 + n * 24);
        }
        addButton(new GuiButtonNop(this, 66, guiLeft + imageWidth - 94, guiTop + imageHeight - 26, 84, 20, "gui.done"));
    }
    private void tab(int id, int dy, String label, net.minecraft.world.item.Item item, boolean selected) {
        var button = new GuiButtonNop(this, id, guiLeft, guiTop + 8 + dy, 102, 24, "") {
            @Override public void renderWidget(GuiGraphics graphics, int x, int y, float partial) {
                super.renderWidget(graphics, x, y, partial);
                graphics.renderItem(new ItemStack(item), getX() + 4, getY() + 4);
                graphics.drawString(font, I18n.get(label), getX() + 25, getY() + 8, selected ? 0xFFFFA0 : 0xFFFFFF, true);
            }
        };
        button.active = !selected;
        addButton(button);
    }
    private static int nativeGroup(int id) { return id == 1 ? 1 : id == 2 ? 0 : 2; }
    private float value(int id) {
        if (id == 0) return (resistance.knockback - 1) * 100;
        return advanced ? DamageResistanceTable.values(resistance)[id - 1]
                : (DamageResistanceTable.nativeValue(resistance, nativeGroup(id)) - 1) * 100;
    }
    private void setValue(int id, float value) {
        if (id == 0) resistance.knockback = 1 + value / 100;
        else if (advanced) DamageResistanceTable.set(resistance, DamageResistanceTable.TYPES[id - 1], value);
        else DamageResistanceTable.setGroup(resistance, nativeGroup(id), value);
    }
    private void row(int index, int y) {
        int id = index + 1;
        String name = advanced && index >= 0 ? "cnpcplus.resistance." + DamageResistanceTable.TYPES[index] : NATIVE_NAMES[id];
        String label = I18n.get(name) + (!advanced && id > 0 && DamageResistanceTable.mixed(resistance, nativeGroup(id)) ? " *" : "");
        addLabel(new GuiLabel(id, font.plainSubstrByWidth(label, panelWidth - 246), panelLeft + 27, y + 5));
        float value = value(id);
        var field = new GuiTextFieldNop(id, this, panelLeft + panelWidth - 214, y, 84, 20, Float.toString(value)) {
            @Override public int getInnerWidth() { return super.getInnerWidth() - 10; }
            @Override public void renderWidget(GuiGraphics graphics, int x, int y, float partial) {
                super.renderWidget(graphics, x, y, partial);
                graphics.drawString(font, "%", getX() + getWidth() - 11, getY() + 6, getTextColor(), false);
            }
        };
        field.floatsOnly = true;
        field.setMinMaxDefault(-DamageResistanceTable.LIMIT, DamageResistanceTable.LIMIT, 0f);
        field.setMaxLength(14);
        addTextField(field);
        var slider = new GuiSliderNop(this, id, panelLeft + panelWidth - 124, y, percent(value), (value + DamageResistanceTable.LIMIT) / (2 * DamageResistanceTable.LIMIT));
        slider.setWidth(104);
        addSlider(slider);
    }
    private void commit() {
        GuiTextFieldNop active = GuiTextFieldNop.getActive();
        if (active != null && active.listener == this) active.unFocused();
        for (var field : java.util.List.copyOf(wrapper.textfields.values())) unFocused(field);
    }
    @Override public void unFocused(GuiTextFieldNop field) {
        if (!field.isFloat() || !Float.isFinite(field.getFloat())) return;
        float value = Math.max(-DamageResistanceTable.LIMIT, Math.min(DamageResistanceTable.LIMIT, field.getFloat()));
        if (value != value(field.id)) setValue(field.id, value);
        var slider = getSlider(field.id);
        if (slider != null) {
            slider.sliderValue = (value + DamageResistanceTable.LIMIT) / (2 * DamageResistanceTable.LIMIT);
            slider.setString(percent(value));
        }
    }
    @Override public void mouseDragged(GuiSliderNop slider) {
        float value = Math.round(slider.sliderValue * 2 * DamageResistanceTable.LIMIT - DamageResistanceTable.LIMIT);
        setValue(slider.id, value);
        getTextField(slider.id).setValue(Float.toString(value));
        slider.setString(percent(value));
    }
    private static String percent(float value) { return (value == (int)value ? Integer.toString((int)value) : Float.toString(value)) + "%"; }
    @Override public void mouseReleased(GuiSliderNop slider) { mouseDragged(slider); }
    @Override public void mousePressed(GuiSliderNop slider) { mouseDragged(slider); }
    @Override public void buttonEvent(GuiButtonNop button) {
        if (button.id == 66) close();
        if (button.id == NATIVE_TAB || button.id == ADVANCED_TAB) {
            // Release the old page's focused slider before reusing its control IDs.
            setFocused(null);
            commit();
            wrapper.textfields.clear();
            advanced = button.id == ADVANCED_TAB;
            dragging = false;
            init();
        }
    }
    @Override public void save() { commit(); }
    @Override public boolean mouseScrolled(double x, double y, double horizontal, double delta) {
        if (hasSubGui() || !advanced) return super.mouseScrolled(x, y, horizontal, delta);
        commit();
        offset = Math.max(0, Math.min(DamageResistanceTable.TYPES.length - rows, offset - (int)Math.signum(delta)));
        init();
        return true;
    }
    @Override public boolean mouseClicked(double x, double y, int button) {
        if (advanced && button == 0 && x >= guiLeft + imageWidth - 17 && x < guiLeft + imageWidth - 4 && y >= guiTop + 38 && y < guiTop + 38 + rows * 24) {
            dragging = true;
            scrollTo(y);
            return true;
        }
        return super.mouseClicked(x, y, button);
    }
    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (dragging) { scrollTo(y); return true; }
        return super.mouseDragged(x, y, button, dx, dy);
    }
    @Override public boolean mouseReleased(double x, double y, int button) { dragging = false; return super.mouseReleased(x, y, button); }
    private void scrollTo(double y) {
        commit();
        offset = Math.max(0, Math.min(DamageResistanceTable.TYPES.length - rows,
                (int)Math.round((y - guiTop - 38) / (rows * 24) * (DamageResistanceTable.TYPES.length - rows))));
        init();
    }
    @Override public void render(GuiGraphics graphics, int x, int y, float partial) {
        renderBackground(graphics, x, y, partial);
        var texture = background;
        background = null;
        graphics.blit(texture, panelLeft, guiTop, panelWidth, imageHeight, 0, 0, 256, 184, 256, 256);
        super.render(graphics, x, y, partial);
        background = texture;
        graphics.renderItem(NATIVE_ICONS[0], panelLeft + 6, guiTop + 10);
        if (advanced) {
            for (int n = 0; n < rows && offset + n < ICONS.length; n++) {
                var item = BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace(ICONS[offset + n]));
                graphics.renderItem(new ItemStack(item), panelLeft + 6, guiTop + 40 + n * 24);
            }
        } else {
            for (int n = 1; n < NATIVE_ICONS.length; n++) graphics.renderItem(NATIVE_ICONS[n], panelLeft + 6, guiTop + 16 + n * 24);
        }
        if (advanced) {
            int top = guiTop + 38, track = rows * 24;
            graphics.fill(guiLeft + imageWidth - 15, top, guiLeft + imageWidth - 8, top + track, 0xFF333333);
            int thumb = Math.max(12, track * rows / DamageResistanceTable.TYPES.length);
            int sy = top + offset * (track - thumb) / (DamageResistanceTable.TYPES.length - rows);
            graphics.fill(guiLeft + imageWidth - 15, sy, guiLeft + imageWidth - 8, sy + thumb, 0xFFFFFFFF);
        }
        if (x >= panelLeft + 27 && x < panelLeft + panelWidth - 218) {
            int index = y >= guiTop + 38 ? (advanced ? offset : 0) + (y - guiTop - 38) / 24 : -1;
            if ((index == -1 && y >= guiTop + 8 && y < guiTop + 28)
                    || (advanced ? index >= offset && index < offset + rows && index < DamageResistanceTable.TYPES.length : index >= 0 && index < 3)) {
                var label = net.minecraft.network.chat.Component.translatable(advanced && index >= 0 ? "cnpcplus.resistance." + DamageResistanceTable.TYPES[index] : NATIVE_NAMES[index + 1]);
                if (!advanced && index >= 0 && DamageResistanceTable.mixed(resistance, nativeGroup(index + 1)))
                    graphics.renderComponentTooltip(font, java.util.List.of(label, net.minecraft.network.chat.Component.translatable("cnpcplus.resistance.mixed")), x, y);
                else graphics.renderTooltip(font, label, x, y);
            }
        }
    }
}
