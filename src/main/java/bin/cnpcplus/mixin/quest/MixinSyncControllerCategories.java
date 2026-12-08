package bin.cnpcplus.mixin.quest;

import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.NBTTagCompound;
import noppes.npcs.controllers.DialogController;
import noppes.npcs.controllers.QuestController;
import noppes.npcs.controllers.SyncController;
import noppes.npcs.controllers.data.DialogCategory;
import noppes.npcs.controllers.data.QuestCategory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SyncController.class, remap = false)
public abstract class MixinSyncControllerCategories {
    @Inject(method = "clientSyncUpdate", at = @At("TAIL"), require = 1)
    private static void cnpcplus$indexCategorySnapshot(int type, NBTTagCompound tag, ByteBuf buffer, CallbackInfo ci) {
        if (type == 3) {
            QuestController controller = QuestController.instance;
            QuestCategory category = controller.categories.get(tag.getInteger("Slot"));
            controller.quests.values().removeIf(quest -> quest.category.id == category.id);
            controller.quests.putAll(category.quests);
        } else if (type == 5) {
            DialogController controller = DialogController.instance;
            DialogCategory category = controller.categories.get(tag.getInteger("Slot"));
            controller.dialogs.values().removeIf(dialog -> dialog.category.id == category.id);
            controller.dialogs.putAll(category.dialogs);
        }
    }
}
