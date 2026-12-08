package top.cnpcplus.quest;

import noppes.npcs.client.ClientProxy;
import noppes.npcs.controllers.QuestController;
import noppes.npcs.controllers.data.Quest;

public final class QuestSyncFix {
    private QuestSyncFix() {}

    public static void refreshActiveQuestDefinitions() {
        if (ClientProxy.playerData == null) return;
        var quests = QuestController.instance.quests;
        for (var entry : ClientProxy.playerData.questData.activeQuests.entrySet()) {
            Quest current = quests.get(entry.getKey());
            if (current != null) entry.getValue().quest = current;
        }
    }
}
