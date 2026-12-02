package top.cnpcplus.mixin;

import java.util.Vector;
import net.minecraft.world.entity.player.Player;
import noppes.npcs.api.handler.data.IQuestObjective;
import noppes.npcs.client.TextBlockClient;
import noppes.npcs.client.gui.player.GuiQuestLog;
import noppes.npcs.client.gui.util.GuiNPCInterface;
import noppes.npcs.controllers.PlayerQuestController;
import noppes.npcs.controllers.data.Quest;
import noppes.npcs.quests.QuestInterface;
import noppes.npcs.quests.QuestItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpcplus.client.gui.QuestObjectiveList;
import top.cnpcplus.client.gui.QuestObjectiveScrollAccess;
import top.cnpcplus.text.TextStyles;
import top.cnpcplus.text.client.PlayerTextPreview;
import top.cnpcplus.text.client.StyledTextBlock;

@Mixin(value = GuiQuestLog.class, remap = false)
public abstract class MixinGuiQuestLogStyledText extends GuiNPCInterface implements QuestObjectiveScrollAccess {
    @Shadow public Quest selectedQuest;
    @Shadow private int maxPages;
    @Shadow private Player player;
    @Unique private Quest cnpcplus$objectiveQuest;
    @Unique private QuestObjectiveList cnpcplus$objectiveList;

    @Override public QuestObjectiveList cnpcplus$getObjectiveList() { return cnpcplus$objectiveList; }

    @Inject(method = "init", at = @At("RETURN"), require = 1)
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

    @Inject(method = "drawProgress", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$drawItemObjectives(net.minecraft.client.gui.GuiGraphics graphics, CallbackInfo ci) {
        if (cnpcplus$objectiveList == null) return;
        int left = guiLeft + 142, top = guiTop;
        int color = noppes.npcs.client.CustomNpcResourceListener.DefaultTextColor;
        var font = net.minecraft.client.Minecraft.getInstance().font;
        graphics.drawString(font, net.minecraft.network.chat.Component.translatable("quest.objectives").append(":"),
                left, top + 130, color, false);
        String complete = selectedQuest.getNpcName();
        if (complete != null && !complete.isEmpty()) graphics.drawString(font,
                net.minecraft.network.chat.Component.translatable("quest.completewith",
                        net.minecraft.network.chat.Component.translatable(complete)), left, top + 182, color, false);
        ci.cancel();
    }

    @Redirect(method = "init", at = @At(value = "INVOKE", target = "Lnoppes/npcs/controllers/PlayerQuestController;getActiveQuests(Lnet/minecraft/world/entity/player/Player;)Ljava/util/Vector;"), require = 1)
    private Vector<Quest> cnpcplus$previewQuests(Player player) {
        if ((Object) this instanceof PlayerTextPreview.QuestLog preview) return new Vector<>(java.util.List.of(preview.draft));
        return PlayerQuestController.getActiveQuests(player);
    }

    @Redirect(method = "drawProgress", at = @At(value = "INVOKE", target = "Lnoppes/npcs/quests/QuestInterface;getObjectives(Lnet/minecraft/world/entity/player/Player;)[Lnoppes/npcs/api/handler/data/IQuestObjective;"), require = 1)
    private IQuestObjective[] cnpcplus$previewProgress(QuestInterface quest, Player player) {
        return (Object) this instanceof PlayerTextPreview.QuestLog ? new IQuestObjective[0] : quest.getObjectives(player);
    }

    @Redirect(method = "scrollClicked", at = @At(value = "NEW", target = "(Ljava/lang/String;IZ[Ljava/lang/Object;)Lnoppes/npcs/client/TextBlockClient;"), require = 1)
    private TextBlockClient cnpcplus$block(String text, int width, boolean mcFont, Object[] obs) {
        TextBlockClient block = new StyledTextBlock(TextStyles.get(selectedQuest, TextStyles.LOG, text), width, mcFont, obs);
        maxPages = Math.max(1, (block.lines.size() + 9) / 10);
        return block;
    }
}
