package bin.cnpcplus.debug.client;

import bin.cnpcplus.client.gui.DragSearchField;
import bin.cnpcplus.debug.DebugToolPacket;
import bin.cnpcplus.mixin.wand.IScrollPosition;
import bin.cnpcplus.transport.client.Pinyin;
import java.util.*;
import java.util.stream.Collectors;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.nbt.*;
import net.minecraft.util.EnumHand;
import noppes.npcs.client.gui.util.*;

/** Version-specific native controls; all editable state is returned by the server. */
public final class GuiDebugTools extends GuiNPCInterface implements ICustomScrollListener {
    final long session;
    private final boolean quests;
    private final EnumHand hand;
    private boolean dialogs;
    private final List<NBTTagCompound> entries = new ArrayList<>(), players = new ArrayList<>();
    private String target, search = "", result = "", error = "";
    private int category = -1, selected = -1, objective = -1, detailX, detailWidth;
    private CatalogScroll left, right;
    private GuiCustomScroll objectives;
    private NBTTagCompound detail = new NBTTagCompound();
    private float scale = 1, offsetX, offsetY;
    GuiDebugTools(DebugToolPacket packet) {
        session = packet.session; quests = packet.quests; hand = packet.hand;
        target = packet.data.getString("Target"); closeOnEsc = true; receive(packet.data);
    }
    void receive(NBTTagCompound data) {
        if (quests && data.getBoolean("Dialogs") != dialogs || !quests && !target.equals(data.getString("Target"))) return;
        detail = data.getCompoundTag("Detail");
        if (selected < 0 || detail.getInteger("Id") != selected) detail = new NBTTagCompound();
        result = data.getString("Result"); error = data.getString("Error");
        entries.clear(); players.clear();
        for (NBTBase tag : data.getTagList("Entries", 10)) entries.add((NBTTagCompound)tag);
        entries.sort(Comparator.comparing((NBTTagCompound entry) -> quests && activeCategory(entry) ? 0 : 1)
                .thenComparing(entry -> entry.getString("Title"), String.CASE_INSENSITIVE_ORDER).thenComparingInt(entry -> entry.getInteger("Id")));
        for (NBTBase tag : data.getTagList("Players", 10)) players.add((NBTTagCompound)tag);
        players.sort(Comparator.comparing(entry -> entry.getString("Title"), String.CASE_INSENSITIVE_ORDER));
        if (quests && entries.stream().noneMatch(entry -> entry.getInteger("Id") == category)) category = entries.isEmpty() ? -1 : entries.get(0).getInteger("Id");
        if (width > 0) initGui();
    }
    private boolean activeCategory(NBTTagCompound category) {
        for (NBTBase tag : category.getTagList(dialogs ? "Dialogs" : "Quests", 10)) if (((NBTTagCompound)tag).getBoolean(dialogs ? "Read" : "Active")) return true;
        return false;
    }
    private static String label(NBTTagCompound entry) { return entry.getString("Title") + " [" + entry.getInteger("Id") + "]"; }
    @Override public void initGui() {
        xSize = 640; ySize = 340; super.initGui();
        scale = Math.min(1, Math.min((width - 16F) / xSize, (height - 16F) / ySize));
        offsetX = (width - xSize * scale) / 2 - guiLeft * scale;
        offsetY = (height - ySize * scale) / 2 - guiTop * scale;
        int column = (xSize - 32) / 4; detailX = guiLeft + column * 2 + 24; detailWidth = xSize - column * 2 - 32;
        addLabel(new GuiNpcLabel(0, quests ? "item.cnpcplus.quest_wand.name" : "item.cnpcplus.faction_wand.name", guiLeft + 8, guiTop + 10));
        addButton(new GuiNpcButton(100, guiLeft + xSize - 68, guiTop + 5, 60, 20, "cnpcplus.wand.refresh"));
        if (quests) addButton(new GuiNpcButton(101, guiLeft + Math.min(120, xSize - 192), guiTop + 5, 120, 20,
                new String[]{"cnpcplus.debug.questMode", "cnpcplus.debug.dialogMode"}, dialogs ? 1 : 0));
        addTextField(new DragSearchField(0, this, guiLeft + 8, guiTop + 29, column * 2 + 8, 18, search));
        addLabel(new GuiNpcLabel(1, quests ? dialogs ? "cnpcplus.debug.dialogCategories" : "cnpcplus.debug.categories" : "cnpcplus.debug.onlinePlayers", guiLeft + 8, guiTop + 53));
        addLabel(new GuiNpcLabel(2, quests ? dialogs ? "cnpcplus.debug.dialogs" : "cnpcplus.debug.quests" : "cnpcplus.debug.factions", guiLeft + column + 16, guiTop + 53));
        left = new CatalogScroll(0); left.setSize(column, ySize - 95); left.guiLeft = guiLeft + 8; left.guiTop = guiTop + 66;
        right = new CatalogScroll(1); right.setSize(column, ySize - 95); right.guiLeft = guiLeft + column + 16; right.guiTop = guiTop + 66;
        addScroll(left); addScroll(right);
        if (quests) {
            List<String> labels = new ArrayList<>();
            for (NBTTagCompound entry : entries) { labels.add(label(entry)); if (activeCategory(entry)) left.active.add(label(entry)); }
            left.setUnsortedList(labels);
            for (NBTTagCompound entry : entries) if (entry.getInteger("Id") == category) left.setSelected(label(entry));
            filter();
            if (dialogs) {
                GuiTextArea text = new GuiTextArea(3, detailX, guiTop + 72, detailWidth, ySize - 104, detail.getString("Text")); text.enabled = false; add(text); return;
            }
            objectives = new GuiCustomScroll(this, 2); objectives.setSize(detailWidth, Math.max(14, ySize - 198));
            objectives.guiLeft = detailX; objectives.guiTop = guiTop + 72; addScroll(objectives);
            NBTTagList goals = detail.getTagList("Objectives", 10); List<String> labelsGoals = new ArrayList<>();
            for (int i = 0; i < goals.tagCount(); i++) labelsGoals.add((i + 1) + ". " + goals.getCompoundTagAt(i).getString("Text"));
            objectives.setUnsortedList(labelsGoals);
            if (objective >= 0 && objective < labelsGoals.size()) objectives.setSelected(labelsGoals.get(objective)); else objective = -1;
            addTextField(new GuiNpcTextField(1, this, detailX, guiTop + ySize - 120, detailWidth / 2 - 2, 18,
                    objective < 0 ? "0" : Integer.toString(goals.getCompoundTagAt(objective).getInteger("Progress"))));
            addButton(new GuiNpcButton(DebugToolPacket.PROGRESS, detailX + detailWidth / 2 + 2, guiTop + ySize - 120, detailWidth / 2 - 2, 18, "cnpcplus.debug.setProgress"));
            String[] keys = {"acceptQuest", "abandon", "clearHistory", "restart", "markFinished"};
            for (int i = 0; i < keys.length; i++) addButton(new GuiNpcButton(i + 1, detailX + i % 2 * (detailWidth / 2 + 2), guiTop + ySize - 96 + i / 2 * 22,
                    detailWidth / 2 - 2, 20, "cnpcplus.debug." + keys[i]));
            addButton(new GuiNpcButton(DebugToolPacket.REWARD, detailX + detailWidth / 2 + 2, guiTop + ySize - 52, detailWidth / 2 - 2, 20, "cnpcplus.debug.reward"));
        } else {
            left.setUnsortedList(players.stream().map(entry -> entry.getString("Title")).collect(Collectors.toList()));
            for (NBTTagCompound entry : players) if (entry.getString("Id").equals(target)) left.setSelected(entry.getString("Title"));
            filter(); int half = detailWidth / 2, y = guiTop + ySize - 136;
            addTextField(new GuiNpcTextField(1, this, detailX, y, half - 2, 18, "0"));
            addButton(new GuiNpcButton(1, detailX + half + 2, y, half - 2, 18, "cnpcplus.debug.setPlayer"));
            addTextField(new GuiNpcTextField(3, this, detailX, y + 24, half - 2, 18, "100"));
            addButton(new GuiNpcButton(8, detailX + half + 2, y + 24, (half - 4) / 2, 18, "−"));
            addButton(new GuiNpcButton(3, detailX + half + 4 + (half - 4) / 2, y + 24, (half - 4) / 2, 18, "+"));
            String[] keys = {"hostile", "neutral", "friendly"};
            for (int i = 0; i < 3; i++) addButton(new GuiNpcButton(5 + i, detailX + i * detailWidth / 3, y + 48, detailWidth / 3 - 2, 18, "cnpcplus.debug." + keys[i]));
            addTextField(new GuiNpcTextField(2, this, detailX, y + 72, half - 2, 18, "0"));
            addButton(new GuiNpcButton(2, detailX + half + 2, y + 72, half - 2, 18, "cnpcplus.debug.setDefault"));
            addButton(new GuiNpcButton(4, detailX, y + 96, detailWidth, 18, "cnpcplus.debug.resetDefault")); refreshPoints();
        }
        for (int id : quests ? new int[]{1} : new int[]{1, 2, 3}) getTextField(id).setMaxStringLength(11);
        updateButtons();
    }
    private List<NBTTagCompound> tasks() {
        for (NBTTagCompound entry : entries) if (entry.getInteger("Id") == category) {
            List<NBTTagCompound> tasks = new ArrayList<>();
            for (NBTBase tag : entry.getTagList(dialogs ? "Dialogs" : "Quests", 10)) tasks.add((NBTTagCompound)tag);
            tasks.sort(Comparator.comparing(task -> task.getString("Title"), String.CASE_INSENSITIVE_ORDER)); return tasks;
        }
        return Collections.emptyList();
    }
    private void filter() {
        right.active.clear(); List<String> labels = new ArrayList<>(); String selection = null;
        for (NBTTagCompound entry : quests ? tasks() : entries) if (Pinyin.matches(search, label(entry))) {
            labels.add(label(entry));
            if (entry.getBoolean(dialogs ? "Read" : "Active")) right.active.add(label(entry));
            if (entry.getInteger("Id") == selected) selection = label(entry);
        }
        right.setUnsortedList(labels); right.setSelected(selection);
        if (selection == null) {
            selected = objective = -1; detail = new NBTTagCompound();
            if (objectives != null) objectives.clear();
            if (get(3) instanceof GuiTextArea) ((GuiTextArea)get(3)).setText("");
        }
    }
    private void refreshPoints() {
        NBTTagCompound entry = selectedEntry();
        getTextField(1).setText(Integer.toString(entry.getInteger("Points"))); getTextField(2).setText(Integer.toString(entry.getInteger("Default")));
    }
    private void updateButtons() {
        if (getButton(1) == null) return; NBTTagCompound entry = selectedEntry();
        for (int id = 1; id <= (quests ? 7 : 8); id++) getButton(id).enabled = selected >= 0;
        if (quests) {
            boolean active = entry.getBoolean("Active"); getButton(1).enabled = selected >= 0 && !active;
            getButton(2).enabled = active; getButton(7).enabled = active;
            Integer value = number(1);
            getButton(6).enabled = active && detail.getInteger("Id") == selected && detail.getBoolean("Editable") && objective >= 0
                    && value != null && value >= 0 && value <= detail.getTagList("Objectives", 10).getCompoundTagAt(objective).getInteger("Max");
        } else {
            getButton(1).enabled &= number(1) != null; getButton(2).enabled &= number(2) != null;
            boolean delta = number(3) != null && number(3) >= 0; getButton(3).enabled &= delta; getButton(8).enabled &= delta;
            getButton(5).enabled &= Math.min(entry.getInteger("Neutral"), entry.getInteger("Friendly")) > Integer.MIN_VALUE;
            getButton(6).enabled &= entry.getInteger("Neutral") < entry.getInteger("Friendly");
        }
    }
    private Integer number(int field) {
        try { return Integer.valueOf(getTextField(field).getText()); } catch (NumberFormatException invalid) { return null; }
    }
    private NBTTagCompound selectedEntry() {
        for (NBTTagCompound entry : quests ? tasks() : entries) if (entry.getInteger("Id") == selected) return entry;
        return new NBTTagCompound();
    }
    private void send(int action, int value) { DebugToolPacket.send(quests, dialogs ? DebugToolPacket.DIALOGS : action, selected, value, objective, target, session, hand); }
    @Override public void buttonEvent(GuiButton button) {
        if (quests && button.id == 101) {
            dialogs = ((GuiNpcButton)button).getValue() == 1; selected = category = objective = -1;
            detail = new NBTTagCompound(); entries.clear(); search = result = error = ""; initGui(); send(0, 0); return;
        }
        if (button.id == 100) { send(0, 0); return; }
        if (selected < 0) return;
        if (quests) send(button.id, button.id == DebugToolPacket.PROGRESS ? number(1) : 0);
        else if (button.id == 8) send(DebugToolPacket.ADD_POINTS, -number(3));
        else send(button.id, button.id == 1 ? number(1) : button.id == 2 ? number(2) : button.id == 3 ? number(3) : 0);
    }
    @Override public void scrollClicked(int x, int y, int button, GuiCustomScroll scroll) {
        if (scroll.id == 2) {
            objective = objectives.getList().indexOf(scroll.getSelected());
            if (objective >= 0) getTextField(1).setText(Integer.toString(detail.getTagList("Objectives", 10).getCompoundTagAt(objective).getInteger("Progress")));
        } else if (scroll.id == 0) {
            if (quests) { for (NBTTagCompound entry : entries) if (label(entry).equals(scroll.getSelected())) category = entry.getInteger("Id"); }
            else { for (NBTTagCompound entry : players) if (entry.getString("Title").equals(scroll.getSelected())) target = entry.getString("Id"); entries.clear(); }
            selected = objective = -1; detail = new NBTTagCompound(); filter();
            if (!quests) send(0, 0);
        } else {
            for (NBTTagCompound entry : quests ? tasks() : entries) if (label(entry).equals(scroll.getSelected())) selected = entry.getInteger("Id");
            objective = -1; detail = new NBTTagCompound();
            if (objectives != null) objectives.clear(); if (get(3) instanceof GuiTextArea) ((GuiTextArea)get(3)).setText("");
            if (quests) send(0, 0); else refreshPoints();
        }
        updateButtons();
    }
    @Override public void scrollDoubleClicked(String label, GuiCustomScroll scroll) {
        if (quests && !dialogs && scroll.id == 1 && getButton(1).enabled) buttonEvent(getButton(1));
    }
    @Override public void keyTyped(char c, int key) throws java.io.IOException {
        super.keyTyped(c, key);
        if (!search.equals(getTextField(0).getText())) { search = getTextField(0).getText(); filter(); }
        updateButtons();
    }
    @Override public void save() { DebugToolPacket.send(quests, DebugToolPacket.CLOSE, -1, 0, -1, target, session, hand); }
    @Override public void mouseClicked(int x, int y, int button) throws java.io.IOException {
        mouseX = (int)((x - offsetX) / scale); mouseY = (int)((y - offsetY) / scale);
        super.mouseClicked(mouseX, mouseY, button);
    }
    @Override public void drawScreen(int mx, int my, float partial) {
        drawDefaultBackground();
        mx = (int)((mx - offsetX) / scale); my = (int)((my - offsetY) / scale);
        GlStateManager.pushMatrix(); GlStateManager.translate(offsetX, offsetY, 0); GlStateManager.scale(scale, scale, 1);
        drawRect(guiLeft, guiTop, guiLeft + xSize, guiTop + ySize, 0xFFC0C0C0);
        super.drawScreen(mx, my, partial);
        if (right.getList().isEmpty()) fontRenderer.drawString(fontRenderer.trimStringToWidth(I18n.format("cnpcplus.debug.empty"), right.getXSize() - 10), right.guiLeft + 5, right.guiTop + 5, 0xFFFFFF);
        NBTTagCompound entry = selectedEntry();
        fontRenderer.drawString(fontRenderer.trimStringToWidth(selected < 0 ? I18n.format("cnpcplus.debug.selectEntry") : label(entry), detailWidth), detailX, guiTop + 32, 0x202020);
        if (quests) {
            String state = dialogs ? entry.getBoolean("Read") ? "dialogRead" : "dialogUnread" : entry.getBoolean("Active") ? entry.getBoolean("Completed") ? "completed" : "active" : entry.getBoolean("Finished") ? "finished" : "inactive";
            fontRenderer.drawString(fontRenderer.trimStringToWidth(I18n.format("cnpcplus.debug." + state), detailWidth), detailX, guiTop + 49, 0x202020);
            if (!dialogs) {
                String hint = detail.hasKey("Editable") && !detail.getBoolean("Editable") ? "readOnlyProgress" : "finishedHint";
                fontRenderer.drawString(fontRenderer.trimStringToWidth(I18n.format("cnpcplus.debug." + hint), detailWidth), detailX, guiTop + ySize - 28, 0x555555);
                if (my >= guiTop + ySize - 30 && my < guiTop + ySize - 18 && mx >= detailX) drawHoveringText(fontRenderer.listFormattedStringToWidth(I18n.format("cnpcplus.debug." + hint), 300), mx, my);
            }
        } else if (selected >= 0) {
            int points = entry.getInteger("Points"), neutral = entry.getInteger("Neutral"), friendly = entry.getInteger("Friendly");
            String relation = points >= friendly ? "friendly" : points < neutral ? "hostile" : "neutral";
            fontRenderer.drawString(points + " · " + I18n.format("cnpcplus.debug." + relation) + (entry.getBoolean("Inherited") ? " *" : ""), detailX, guiTop + 49, 0x202020);
            if (mx >= detailX && my >= guiTop + 45 && my < guiTop + 65) drawHoveringText(fontRenderer.listFormattedStringToWidth(I18n.format("cnpcplus.debug.ranges", neutral, friendly, entry.getInteger("Default")), 300), mx, my);
        }
        String feedback = result.isEmpty() ? I18n.format("cnpcplus.debug." + (quests ? dialogs ? "dialogHint" : "activeHint" : "defaultHint")) : I18n.format(result) + (error.isEmpty() ? "" : ": " + error);
        fontRenderer.drawString(fontRenderer.trimStringToWidth(feedback, xSize - 16), guiLeft + 8, guiTop + ySize - 14, 0x202020);
        if (my >= guiTop + ySize - 16 && mx >= guiLeft && mx < guiLeft + xSize) drawHoveringText(fontRenderer.listFormattedStringToWidth(feedback, 300), mx, my);
        GlStateManager.popMatrix();
    }
    private final class CatalogScroll extends GuiCustomScroll {
        final Set<String> active = new HashSet<>();
        CatalogScroll(int id) { super(GuiDebugTools.this, id); }
        @Override protected void drawItems() {
            super.drawItems(); int offset = ((IScrollPosition)(Object)this).cnpcplus$scrollY();
            for (int i = 0; i < getList().size(); i++) {
                int y = i * 14 + 4 - offset;
                if (y < 4 || y + 12 >= getYSize() || !active.contains(getList().get(i))) continue;
                int right = getXSize() - (getList().size() * 14 > getYSize() - 8 ? 15 : 5);
                drawHorizontalLine(2, right, y - 3, 0xFF35D6E8); drawHorizontalLine(2, right, y + 10, 0xFF35D6E8);
                drawVerticalLine(2, y - 3, y + 10, 0xFF35D6E8); drawVerticalLine(right, y - 3, y + 10, 0xFF35D6E8);
            }
        }
    }
}
