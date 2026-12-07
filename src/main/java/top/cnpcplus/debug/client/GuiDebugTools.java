package top.cnpcplus.debug.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import noppes.npcs.shared.client.gui.components.*;
import noppes.npcs.shared.client.gui.listeners.ICustomScrollListener;
import top.cnpcplus.debug.DebugToolPacket;
import top.cnpcplus.mixin.WandScrollAccess;
import top.cnpcplus.wand.WandTools;

/** Native catalogs beside server-backed quest/faction details and repeatable debug actions. */
public final class GuiDebugTools extends GuiBasic implements ICustomScrollListener {
    final long session;
    private final boolean quests;
    private boolean dialogs;
    private final InteractionHand hand;
    private final List<CompoundTag> entries = new ArrayList<>(), players = new ArrayList<>();
    private String target;
    private int category = -1, selected = -1;
    private CatalogScroll left, right;
    private GuiCustomScrollNop objectives;
    private CompoundTag detail = new CompoundTag();
    private String search = "", result = "", error = "";
    private int objective = -1, detailX, detailWidth;

    GuiDebugTools(DebugToolPacket.Snapshot packet) {
        session = packet.session(); quests = packet.quests(); hand = packet.hand();
        target = packet.data().getString("Target");
        receive(packet.data());
    }

    void receive(CompoundTag data) {
        if (quests && data.getBoolean("Dialogs") != dialogs) return;
        if (!quests && !target.equals(data.getString("Target"))) return;
        detail = data.getCompound("Detail");
        result = data.getString("Result"); error = data.getString("Error");
        entries.clear(); players.clear();
        for (Tag tag : data.getList("Entries", Tag.TAG_COMPOUND)) entries.add((CompoundTag)tag);
        entries.sort(Comparator.comparing((CompoundTag entry) -> quests && activeCategory(entry) ? 0 : 1)
                .thenComparing(entry -> entry.getString("Title"), String.CASE_INSENSITIVE_ORDER).thenComparingInt(entry -> entry.getInt("Id")));
        for (Tag tag : data.getList("Players", Tag.TAG_COMPOUND)) players.add((CompoundTag)tag);
        players.sort(Comparator.comparing(entry -> entry.getString("Title"), String.CASE_INSENSITIVE_ORDER));
        if (quests && entries.stream().noneMatch(entry -> entry.getInt("Id") == category))
            category = entries.isEmpty() ? -1 : entries.get(0).getInt("Id");
        if (width > 0) init();
    }

    private boolean activeCategory(CompoundTag category) {
        for (Tag tag : category.getList(dialogs ? "Dialogs" : "Quests", Tag.TAG_COMPOUND))
            if (((CompoundTag)tag).getBoolean(dialogs ? "Read" : "Active")) return true;
        return false;
    }

    private static String label(CompoundTag entry) { return entry.getString("Title") + " [" + entry.getInt("Id") + "]"; }

    @Override public void init() {
        imageWidth = Math.min(640, width - 16);
        imageHeight = Math.min(340, height - 16);
        super.init();
        int column = (imageWidth - 32) / 4;
        detailX = guiLeft + column * 2 + 24;
        detailWidth = imageWidth - column * 2 - 32;
        addLabel(new GuiLabel(0, quests ? "item.cnpcplus.quest_wand" : "item.cnpcplus.faction_wand", guiLeft + 8, guiTop + 10));
        addButton(new GuiButtonNop(this, 100, guiLeft + imageWidth - 68, guiTop + 5, 60, 20, "cnpcplus.wand.refresh"));
        if (quests) addButton(new GuiButtonNop(this, 101, guiLeft + 120, guiTop + 5, 120, 20,
                new String[]{"cnpcplus.debug.questMode", "cnpcplus.debug.dialogMode"}, dialogs ? 1 : 0));
        addTextField(new GuiTextFieldNop(0, this, guiLeft + 8, guiTop + 29, column * 2 + 8, 18, search));
        getTextField(0).setHint(Component.translatable("cnpcplus.debug.search"));
        getTextField(0).setResponder(value -> {
            search = value;
            if (quests) refreshQuests(); else refreshFactions();
            if (selected >= 0 && !right.getList().contains(label(selectedEntry()))) {
                selected = -1; objective = -1; detail = new CompoundTag(); right.clearSelection();
                if (quests && !dialogs) objectives.setUnsortedList(List.of());
                if (dialogs) ((GuiTextArea)get(3)).setText("");
            }
            updateButtons();
        });
        addLabel(new GuiLabel(1, quests ? dialogs ? "cnpcplus.debug.dialogCategories" : "cnpcplus.debug.categories" : "cnpcplus.debug.onlinePlayers", guiLeft + 8, guiTop + 53));
        addLabel(new GuiLabel(2, quests ? dialogs ? "cnpcplus.debug.dialogs" : "cnpcplus.debug.quests" : "cnpcplus.debug.factions", guiLeft + column + 16, guiTop + 53));
        left = new CatalogScroll(0);
        left.setSize(column, imageHeight - 95); left.guiLeft = guiLeft + 8; left.guiTop = guiTop + 66;
        right = new CatalogScroll(1);
        right.setSize(column, imageHeight - 95); right.guiLeft = guiLeft + column + 16; right.guiTop = guiTop + 66;
        addScroll(left); addScroll(right);
        if (quests) {
            List<String> labels = new ArrayList<>();
            for (var entry : entries) {
                String label = label(entry); labels.add(label);
                if (activeCategory(entry)) left.active.add(label);
            }
            left.setUnsortedList(labels);
            for (var entry : entries) if (entry.getInt("Id") == category) left.setSelected(label(entry));
            refreshQuests();
            if (dialogs) {
                GuiTextArea text = new GuiTextArea(3, detailX, guiTop + 72, detailWidth, imageHeight - 104, detail.getString("Text"));
                text.enabled = false; add(text);
                return;
            }
            objectives = new GuiCustomScrollNop(this, 2); objectives.disabledSearch();
            objectives.setSize(detailWidth, Math.max(14, imageHeight - 198));
            objectives.guiLeft = detailX; objectives.guiTop = guiTop + 72; addScroll(objectives);
            var goals = detail.getList("Objectives", Tag.TAG_COMPOUND);
            List<String> goalLabels = new ArrayList<>();
            for (int i = 0; i < goals.size(); i++) goalLabels.add((i + 1) + ". " + goals.getCompound(i).getString("Text"));
            objectives.setUnsortedList(goalLabels);
            if (objective >= 0 && objective < goalLabels.size()) objectives.setSelected(goalLabels.get(objective));
            else objective = -1;
            addTextField(new GuiTextFieldNop(1, this, detailX, guiTop + imageHeight - 120, detailWidth / 2 - 2, 18,
                    objective < 0 ? "0" : Integer.toString(goals.getCompound(objective).getInt("Progress"))));
            addButton(new GuiButtonNop(this, DebugToolPacket.PROGRESS, detailX + detailWidth / 2 + 2, guiTop + imageHeight - 120,
                    detailWidth / 2 - 2, 18, "cnpcplus.debug.setProgress"));
            String[] keys = {"acceptQuest", "abandon", "clearHistory", "restart", "markFinished"};
            for (int i = 0; i < keys.length; i++) addButton(new GuiButtonNop(this, i + 1,
                    detailX + i % 2 * (detailWidth / 2 + 2), guiTop + imageHeight - 96 + i / 2 * 22,
                     detailWidth / 2 - 2, 20, "cnpcplus.debug." + keys[i]));
            addButton(new GuiButtonNop(this, DebugToolPacket.REWARD, detailX + detailWidth / 2 + 2,
                    guiTop + imageHeight - 52, detailWidth / 2 - 2, 20, "cnpcplus.debug.reward"));
        } else {
            left.setUnsortedList(players.stream().map(entry -> entry.getString("Title")).toList());
            for (var entry : players) if (entry.getString("Id").equals(target)) left.setSelected(entry.getString("Title"));
            refreshFactions();
            int half = detailWidth / 2, y = guiTop + imageHeight - 136;
            addTextField(new GuiTextFieldNop(1, this, detailX, y, half - 2, 18, "0"));
            addButton(new GuiButtonNop(this, DebugToolPacket.SET_POINTS, detailX + half + 2, y, half - 2, 18, "cnpcplus.debug.setPlayer"));
            addTextField(new GuiTextFieldNop(3, this, detailX, y + 24, half - 2, 18, "100"));
            addButton(new GuiButtonNop(this, 8, detailX + half + 2, y + 24, (half - 4) / 2, 18, "−"));
            addButton(new GuiButtonNop(this, DebugToolPacket.ADD_POINTS, detailX + half + 4 + (half - 4) / 2, y + 24, (half - 4) / 2, 18, "+"));
            String[] keys = {"hostile", "neutral", "friendly"};
            for (int i = 0; i < 3; i++) addButton(new GuiButtonNop(this, DebugToolPacket.HOSTILE + i, detailX + i * detailWidth / 3,
                    y + 48, detailWidth / 3 - 2, 18, "cnpcplus.debug." + keys[i]));
            addTextField(new GuiTextFieldNop(2, this, detailX, y + 72, half - 2, 18, "0"));
            addButton(new GuiButtonNop(this, DebugToolPacket.SET_DEFAULT, detailX + half + 2, y + 72, half - 2, 18, "cnpcplus.debug.setDefault"));
            addButton(new GuiButtonNop(this, DebugToolPacket.RESET_POINTS, detailX, y + 96, detailWidth, 18, "cnpcplus.debug.resetDefault"));
            refreshPoints();
        }
        for (int id : quests ? new int[]{1} : new int[]{1, 2, 3}) {
            getTextField(id).setMaxLength(11); getTextField(id).setResponder(value -> updateButtons());
        }
        updateButtons();
    }

    private List<CompoundTag> tasks() {
        for (var entry : entries) if (entry.getInt("Id") == category) {
            List<CompoundTag> tasks = new ArrayList<>();
            for (Tag tag : entry.getList(dialogs ? "Dialogs" : "Quests", Tag.TAG_COMPOUND)) tasks.add((CompoundTag)tag);
            tasks.sort(Comparator.comparing(task -> task.getString("Title"), String.CASE_INSENSITIVE_ORDER));
            return tasks;
        }
        return List.of();
    }

    private void refreshQuests() {
        right.active.clear();
        List<CompoundTag> tasks = tasks().stream().filter(entry -> WandTools.matches(search, label(entry))).toList();
        right.setUnsortedList(tasks.stream().map(GuiDebugTools::label).toList());
        for (var task : tasks) {
            if (task.getBoolean(dialogs ? "Read" : "Active")) right.active.add(label(task));
            if (task.getInt("Id") == selected) right.setSelected(label(task));
        }
    }

    private void refreshFactions() {
        right.setUnsortedList(entries.stream().filter(entry -> WandTools.matches(search, label(entry))).map(GuiDebugTools::label).toList());
        for (var entry : entries) if (entry.getInt("Id") == selected) right.setSelected(label(entry));
    }

    private void refreshPoints() {
        for (var entry : entries) if (entry.getInt("Id") == selected) {
            getTextField(1).setValue(Integer.toString(entry.getInt("Points")));
            getTextField(2).setValue(Integer.toString(entry.getInt("Default")));
            return;
        }
    }

    private void updateButtons() {
        if (getButton(1) == null) return;
        CompoundTag entry = selectedEntry();
        if (quests) {
            boolean active = entry.getBoolean("Active");
            for (int id = 1; id <= DebugToolPacket.PROGRESS; id++) getButton(id).setEnabled(selected >= 0);
            getButton(DebugToolPacket.ACCEPT).setEnabled(selected >= 0 && !active);
            getButton(DebugToolPacket.ABANDON).setEnabled(active);
            getButton(DebugToolPacket.REWARD).setEnabled(active);
            getButton(DebugToolPacket.PROGRESS).setEnabled(active && detail.getInt("Id") == selected && detail.getBoolean("Editable")
                    && objective >= 0 && number(1) != null && number(1) >= 0
                    && number(1) <= detail.getList("Objectives", Tag.TAG_COMPOUND).getCompound(objective).getInt("Max"));
        } else {
            for (int id = 1; id <= 8; id++) getButton(id).setEnabled(selected >= 0);
            getButton(1).setEnabled(selected >= 0 && number(1) != null);
            getButton(2).setEnabled(selected >= 0 && number(2) != null);
            boolean delta = number(3) != null && number(3) >= 0;
            getButton(3).setEnabled(selected >= 0 && delta); getButton(8).setEnabled(selected >= 0 && delta);
            getButton(DebugToolPacket.HOSTILE).setEnabled(selected >= 0 && Math.min(entry.getInt("Neutral"), entry.getInt("Friendly")) > Integer.MIN_VALUE);
            getButton(DebugToolPacket.NEUTRAL).setEnabled(selected >= 0 && entry.getInt("Neutral") < entry.getInt("Friendly"));
        }
    }

    private Integer number(int field) {
        try { return Integer.valueOf(getTextField(field).getValue()); }
        catch (NumberFormatException invalid) { return null; }
    }

    private CompoundTag selectedEntry() {
        for (var entry : quests ? tasks() : entries) if (entry.getInt("Id") == selected) return entry;
        return new CompoundTag();
    }

    private void send(int action, int value) {
        DebugToolPacket.send(quests, dialogs ? DebugToolPacket.DIALOGS : action, selected, value, objective, target, session, hand);
    }

    @Override public void buttonEvent(GuiButtonNop button) {
        if (quests && button.id == 101) {
            dialogs = button.getValue() == 1;
            selected = category = objective = -1;
            detail = new CompoundTag(); entries.clear(); search = result = error = "";
            init(); send(DebugToolPacket.REFRESH, 0); return;
        }
        if (button.id == 100) { send(DebugToolPacket.REFRESH, 0); return; }
        if (selected < 0) return;
        if (quests) send(button.id, button.id == DebugToolPacket.PROGRESS ? number(1) : 0);
        else if (button.id == 8) send(DebugToolPacket.ADD_POINTS, -number(3));
        else send(button.id, switch (button.id) {
            case DebugToolPacket.SET_POINTS -> number(1);
            case DebugToolPacket.SET_DEFAULT -> number(2);
            case DebugToolPacket.ADD_POINTS -> number(3);
            default -> 0;
        });
    }

    @Override public void scrollClicked(double x, double y, int button, GuiCustomScrollNop scroll) {
        if (scroll.id == 2) {
            objective = objectives.getList().indexOf(scroll.getSelected());
            if (objective >= 0) getTextField(1).setValue(Integer.toString(detail.getList("Objectives", Tag.TAG_COMPOUND).getCompound(objective).getInt("Progress")));
        } else if (quests && scroll.id == 0) {
            for (var entry : entries) if (label(entry).equals(scroll.getSelected())) category = entry.getInt("Id");
            selected = -1; objective = -1; detail = new CompoundTag(); right.clearSelection(); refreshQuests();
            if (!dialogs) objectives.setUnsortedList(List.of());
            else ((GuiTextArea)get(3)).setText("");
        } else if (!quests && scroll.id == 0) {
            for (var entry : players) if (entry.getString("Title").equals(scroll.getSelected())) target = entry.getString("Id");
            selected = -1; right.clearSelection();
            entries.clear(); right.setUnsortedList(List.of());
            send(DebugToolPacket.REFRESH, 0);
        } else {
            for (var entry : quests ? tasks() : entries) if (label(entry).equals(scroll.getSelected())) selected = entry.getInt("Id");
            objective = -1;
            if (quests) {
                detail = new CompoundTag();
                if (!dialogs) objectives.setUnsortedList(List.of());
                else ((GuiTextArea)get(3)).setText("");
                send(DebugToolPacket.REFRESH, 0);
            }
            else refreshPoints();
        }
        updateButtons();
    }

    @Override public void scrollDoubleClicked(String selected, GuiCustomScrollNop scroll) {
        if (quests && !dialogs && scroll.id == 1 && getButton(1).active) buttonEvent(getButton(1));
    }

    @Override public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g, mx, my, partial);
        g.fill(guiLeft, guiTop, guiLeft + imageWidth, guiTop + imageHeight, 0xFFC0C0C0);
        g.renderOutline(guiLeft, guiTop, imageWidth, imageHeight, 0xFF555555);
        drawDefaultBackground = false;
        super.render(g, mx, my, partial);
        if (right.getList().isEmpty()) g.drawString(font, font.plainSubstrByWidth(I18n.get("cnpcplus.debug.empty"), right.getWidth() - 10), right.guiLeft + 5, right.guiTop + 5, 0xFFFFFFFF, false);
        CompoundTag entry = selectedEntry();
        g.drawString(font, font.plainSubstrByWidth(selected < 0 ? I18n.get("cnpcplus.debug.selectEntry") : label(entry), detailWidth), detailX, guiTop + 32, 0xFF202020, false);
        if (quests && dialogs) {
            if (selected >= 0) g.drawString(font, I18n.get(entry.getBoolean("Read") ? "cnpcplus.debug.dialogRead" : "cnpcplus.debug.dialogUnread"),
                    detailX, guiTop + 49, 0xFF202020, false);
        } else if (quests) {
            String state = entry.getBoolean("Active") ? entry.getBoolean("Completed") ? "completed" : "active" : entry.getBoolean("Finished") ? "finished" : "inactive";
            g.drawString(font, I18n.get("cnpcplus.debug." + state), detailX, guiTop + 47, 0xFF202020, false);
            String info = detail.contains("Type") ? I18n.get("cnpcplus.debug.questType", detail.getInt("Type")) + " / " + detail.getString("Completer") : "";
            g.drawString(font, font.plainSubstrByWidth(info, detailWidth), detailX, guiTop + 60, 0xFF555555, false);
            String hint = detail.contains("Editable") && !detail.getBoolean("Editable") ? "readOnlyProgress" : "finishedHint";
            g.drawString(font, font.plainSubstrByWidth(I18n.get("cnpcplus.debug." + hint), detailWidth), detailX, guiTop + imageHeight - 28, 0xFF555555, false);
            if (my >= guiTop + imageHeight - 30 && my < guiTop + imageHeight - 18 && mx >= detailX) g.renderTooltip(font, Component.translatable("cnpcplus.debug." + hint), mx, my);
        } else if (selected >= 0) {
            int points = entry.getInt("Points"), neutral = entry.getInt("Neutral"), friendly = entry.getInt("Friendly");
            int state = points >= friendly ? 2 : points < neutral ? 0 : 1;
            String[] keys = {"hostile", "neutral", "friendly"}; int[] colors = {0xFFA83D3D, 0xFFB08A28, 0xFF387C45};
            String text = points + " · " + I18n.get("cnpcplus.debug." + keys[state]) + (entry.getBoolean("Inherited") ? " *" : "");
            g.drawString(font, text, detailX, guiTop + 48, colors[state], false);
            for (int i = 0; i < 3; i++) {
                int x = detailX + i * detailWidth / 3, w = detailWidth / 3;
                g.fill(x, guiTop + 64, x + w - 1, guiTop + 78, colors[i]);
                if (i == state) g.renderOutline(x, guiTop + 64, w - 1, 14, 0xFFFFFFFF);
                String range = i == 0 ? "<" + neutral : i == 1 ? Integer.toString(neutral) : "≥" + friendly;
                g.drawString(font, font.plainSubstrByWidth(range, w - 3), x + 2, guiTop + 67, 0xFFFFFFFF, false);
            }
            if (mx >= detailX && mx < detailX + detailWidth && my >= guiTop + 45 && my <= guiTop + 80)
                g.renderTooltip(font, Component.translatable("cnpcplus.debug.ranges", neutral, friendly, entry.getInt("Default")), mx, my);
        }
        String feedback = result.isEmpty() ? I18n.get(quests ? dialogs ? "cnpcplus.debug.dialogHint" : "cnpcplus.debug.activeHint" : "cnpcplus.debug.defaultHint") : I18n.get(result) + (error.isEmpty() ? "" : ": " + error);
        g.drawString(font, font.plainSubstrByWidth(feedback, imageWidth - 16), guiLeft + 8, guiTop + imageHeight - 14, 0xFF202020, false);
        if (my >= guiTop + imageHeight - 16 && mx >= guiLeft && mx < guiLeft + imageWidth) g.renderTooltip(font, Component.literal(feedback), mx, my);
    }

    private final class CatalogScroll extends GuiCustomScrollNop {
        final Set<String> active = new HashSet<>();
        CatalogScroll(int id) { super(GuiDebugTools.this, id); disabledSearch(); }
        @Override protected void drawItems(GuiGraphics g) {
            super.drawItems(g);
            var access = (WandScrollAccess)(Object)this;
            int offset = access.cnpcplus$scrollY();
            for (int i = (offset + 13) / 14; i < list.size(); i++) {
                int y = i * 14 + 4 - offset;
                if (y + 12 >= getHeight()) break;
                if (active.contains(list.get(i))) g.renderOutline(2, y - 3, getWidth() - (access.cnpcplus$maxScrollY() > 0 ? 15 : 5), 14, 0xFF35D6E8);
            }
        }
    }
}
