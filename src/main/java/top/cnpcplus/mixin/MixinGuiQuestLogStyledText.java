package top.cnpcplus.mixin;

import noppes.npcs.client.TextBlockClient;
import noppes.npcs.client.gui.player.GuiQuestLog;
import noppes.npcs.controllers.data.Quest;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import top.cnpcplus.text.TextStyles;
import top.cnpcplus.text.client.StyledTextBlock;
import top.cnpcplus.text.client.PlayerTextPreview;
import java.util.Vector;
import java.util.HashMap;
import java.util.List;
import net.minecraft.world.entity.player.Player;
import net.minecraft.network.chat.Component;
import noppes.npcs.controllers.PlayerQuestController;
import noppes.npcs.quests.QuestInterface;
import noppes.npcs.api.handler.data.IQuestObjective;
import noppes.npcs.client.CustomNpcResourceListener;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpcplus.client.gui.QuestObjectiveScrollAccess;
import top.cnpcplus.client.gui.QuestObjectiveList;
import noppes.npcs.client.gui.util.GuiNPCInterface;
import noppes.npcs.quests.QuestItem;

@Mixin(value = GuiQuestLog.class, remap = false)
public abstract class MixinGuiQuestLogStyledText extends GuiNPCInterface implements QuestObjectiveScrollAccess {
    @Shadow public Quest selectedQuest;
    @Shadow public HashMap<String, List<Quest>> activeQuests;
    @Shadow public Component selectedCategory;
    @Shadow private int maxPages;
    @Shadow private int currentPage;
    @Shadow private TextBlockClient textblock;
    @Shadow private Player player;
    @Unique private Quest cnpcplus$objectiveQuest;
    @Unique private QuestObjectiveList cnpcplus$objectiveList;

    @Override public QuestObjectiveList cnpcplus$getObjectiveList() { return cnpcplus$objectiveList; }

    @Inject(method = "m_7856_", at = @At("HEAD"), require = 1)
    private void cnpcplus$refreshActiveQuests(CallbackInfo ci) {
        activeQuests.clear();
    }

    @Redirect(method = "m_7856_", at = @At(value = "INVOKE",
            target = "Ljava/util/List;indexOf(Ljava/lang/Object;)I"), require = 1)
    private int cnpcplus$selectAvailableCategory(List<String> categories, Object selected) {
        int index = categories.indexOf(selected);
        if (index >= 0) return index;
        selectedCategory = net.minecraft.network.chat.Component.translatable(categories.get(0));
        selectedQuest = null;
        textblock = null;
        currentPage = 0;
        maxPages = 1;
        return 0;
    }

    @Inject(method = "m_7856_", at = @At("RETURN"), require = 1)
    private void cnpcplus$initObjectiveList(CallbackInfo ci) {
        if (selectedQuest == null || !(selectedQuest.questInterface instanceof QuestItem)
                || (Object)this instanceof PlayerTextPreview.QuestLog) {
            cnpcplus$objectiveQuest = null;
            cnpcplus$objectiveList = null;
            return;
        }
        if (cnpcplus$objectiveQuest != selectedQuest) {
            cnpcplus$objectiveQuest = selectedQuest;
            cnpcplus$objectiveList = new QuestObjectiveList(guiLeft + 142, guiTop + 140,
                    selectedQuest.questInterface.getObjectives(player));
        }
        cnpcplus$objectiveList.setPosition(guiLeft + 142, guiTop + 140);
        cnpcplus$objectiveList.onRelease(0, 0);
        addRenderableWidget(cnpcplus$objectiveList);
    }

    @Redirect(method = "m_7856_", at = @At(value = "INVOKE", target = "Lnoppes/npcs/controllers/PlayerQuestController;getActiveQuests(Lnet/minecraft/world/entity/player/Player;)Ljava/util/Vector;"))
    private Vector<Quest> cnpcplus$previewQuests(Player player) {
        if ((Object)this instanceof PlayerTextPreview.QuestLog preview) return new Vector<>(java.util.List.of(preview.draft));
        return PlayerQuestController.getActiveQuests(player);
    }

    @Redirect(method = "drawProgress", at = @At(value = "INVOKE", target = "Lnoppes/npcs/quests/QuestInterface;getObjectives(Lnet/minecraft/world/entity/player/Player;)[Lnoppes/npcs/api/handler/data/IQuestObjective;"))
    private IQuestObjective[] cnpcplus$previewProgress(QuestInterface quest, Player player) {
        return (Object)this instanceof PlayerTextPreview.QuestLog ? new IQuestObjective[0] : quest.getObjectives(player);
    }

    @Inject(method = "drawProgress", at = @At("HEAD"), cancellable = true, remap = false, require = 1)
    private void cnpcplus$drawItemObjectives(GuiGraphics graphics, CallbackInfo ci) {
        if (cnpcplus$objectiveList == null) return;
        int left = guiLeft + 142, top = guiTop;
        int color = CustomNpcResourceListener.getDefaultTextColor();
        var font = Minecraft.getInstance().font;
        graphics.drawString(font, net.minecraft.network.chat.Component.translatable("quest.objectives").append(":"),
                left, top + 130, color, false);
        String complete = selectedQuest.getNpcName();
        if (complete != null && !complete.isEmpty()) {
            graphics.drawString(font, net.minecraft.network.chat.Component.translatable("quest.completewith",
                     net.minecraft.network.chat.Component.translatable(complete)), left, top + 182, color, false);
        }
        ci.cancel();
    }

    @Redirect(method = "scrollClicked", at = @At(value = "NEW", target = "(Ljava/lang/String;IZ[Ljava/lang/Object;)Lnoppes/npcs/client/TextBlockClient;"), require = 1)
    private TextBlockClient cnpcplus$block(String text, int width, boolean mcFont, Object[] obs) {
        TextBlockClient block = new StyledTextBlock(TextStyles.get(selectedQuest, TextStyles.LOG, text), width, mcFont, obs);
        maxPages = Math.max(1, (block.lines.size() + 9) / 10);
        return block;
    }
}
