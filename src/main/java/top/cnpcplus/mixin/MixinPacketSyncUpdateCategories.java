package top.cnpcplus.mixin;

import java.util.HashMap;
import noppes.npcs.controllers.DialogController;
import noppes.npcs.controllers.QuestController;
import noppes.npcs.controllers.data.Dialog;
import noppes.npcs.controllers.data.DialogCategory;
import noppes.npcs.controllers.data.Quest;
import noppes.npcs.controllers.data.QuestCategory;
import noppes.npcs.packets.client.PacketSyncUpdate;
import top.cnpcplus.quest.QuestSyncFix;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = PacketSyncUpdate.class, remap = false)
public abstract class MixinPacketSyncUpdateCategories {
    @Shadow @Final private int type;

    @Inject(method = "handle", at = @At("TAIL"), remap = false, require = 1)
    private void cnpcplus$refreshCategoryEntries(CallbackInfo ci) {
        if (type == 3) {
            QuestController controller = QuestController.instance;
            HashMap<Integer, Quest> quests = new HashMap<>();
            for (QuestCategory category : controller.categories.values()) quests.putAll(category.quests);
            controller.quests = quests;
            QuestSyncFix.refreshActiveQuestDefinitions();
        } else if (type == 2) {
            QuestSyncFix.refreshActiveQuestDefinitions();
        } else if (type == 5) {
            DialogController controller = DialogController.instance;
            HashMap<Integer, Dialog> dialogs = new HashMap<>();
            for (DialogCategory category : controller.categories.values()) dialogs.putAll(category.dialogs);
            controller.dialogs = dialogs;
        }
    }
}
