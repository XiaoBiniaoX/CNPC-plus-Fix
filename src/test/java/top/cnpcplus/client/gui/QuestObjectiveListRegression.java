package top.cnpcplus.client.gui;

import java.lang.reflect.Field;
import java.util.List;
import net.minecraft.client.gui.components.events.AbstractContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import noppes.npcs.api.handler.data.IQuestObjective;

/** Exercises the real widget through Minecraft's input routing, without a game or renderer. */
public final class QuestObjectiveListRegression {
    public static void main(String[] args) throws Exception {
        Field offset = QuestObjectiveList.class.getDeclaredField("offset");
        offset.setAccessible(true);
        for (int count = 0; count <= 9; count++) {
            var list = new QuestObjectiveList(100, 200, new IQuestObjective[count]);
            var parent = new Parent(list);
            check(!parent.mouseScrolled(99, 210, -1), "wheel outside panel was consumed");
            check(!parent.mouseScrolled(110, 210, 0), "zero wheel delta was consumed");
            for (int i = 0; i < 12; i++) parent.mouseScrolled(110, 210, -1);
            check(offset.getInt(list) == Math.max(0, count - 3), "wheel could not reach last requirements: " + count);
            for (int i = 0; i < 12; i++) parent.mouseScrolled(110, 210, 1);
            check(offset.getInt(list) == 0, "wheel escaped first requirement: " + count);
            check(!parent.mouseClicked(110, 210, 0), "text started a scrollbar drag");
            if (count <= 3) {
                check(!parent.mouseScrolled(110, 210, -1), "short list consumed wheel");
                check(!parent.mouseClicked(263, 210, 0), "short list exposed a scrollbar");
                continue;
            }
            check(!parent.mouseClicked(263, 205, 1), "right click started a drag");
            check(parent.mouseClicked(263, 205, 0), "thumb did not accept left click");
            check(offset.getInt(list) == 0, "grabbing the thumb made it jump");
            check(parent.mouseDragged(400, 400, 0, 137, 195), "drag outside panel lost capture");
            check(offset.getInt(list) == count - 3, "drag did not reach last requirements");
            parent.mouseReleased(400, 400, 0);
            check(!parent.mouseDragged(263, 205, 0, -137, -195), "released scrollbar kept dragging");
            check(offset.getInt(list) == count - 3, "release changed scroll position");
            check(parent.mouseClicked(263, 203, 0), "track click was ignored");
            check(offset.getInt(list) == 0, "track click did not reach first requirements");
            parent.mouseReleased(263, 203, 0);
            parent.mouseScrolled(110, 210, -1);
            list.setPosition(300, 400);
            check(offset.getInt(list) == 1, "relayout discarded scroll position");
            check(!parent.mouseScrolled(110, 210, -1), "old panel bounds remained active");
            check(parent.mouseScrolled(310, 410, 1) && offset.getInt(list) == 0,
                    "relocated panel did not receive wheel");
        }
        System.out.println("QUEST_OBJECTIVE_LIST_REGRESSION=PASS (0..9 requirements, wheel/drag/track/release/relayout)");
    }

    private static final class Parent extends AbstractContainerEventHandler {
        private final List<GuiEventListener> children;
        Parent(QuestObjectiveList list) { children = List.of(list); }
        @Override public List<? extends GuiEventListener> children() { return children; }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
