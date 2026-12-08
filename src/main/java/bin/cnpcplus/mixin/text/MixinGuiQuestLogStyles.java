package bin.cnpcplus.mixin.text;

import bin.cnpcplus.client.gui.QuestObjectiveList;
import bin.cnpcplus.text.TextStyles;
import bin.cnpcplus.text.client.StyledTextBlock;
import bin.cnpcplus.text.client.TextScrollbar;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.text.translation.I18n;
import noppes.npcs.client.CustomNpcResourceListener;
import noppes.npcs.client.TextBlockClient;
import noppes.npcs.client.gui.player.GuiQuestLog;
import noppes.npcs.client.gui.util.GuiNPCInterface;
import noppes.npcs.controllers.data.Quest;
import noppes.npcs.api.handler.data.IQuestObjective;
import noppes.npcs.quests.QuestInterface;
import noppes.npcs.quests.QuestItem;
import bin.cnpcplus.text.client.PlayerTextPreview;
import java.util.HashMap;
import java.util.List;
import noppes.npcs.client.gui.util.GuiCustomScroll;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GuiQuestLog.class, remap = false)
public abstract class MixinGuiQuestLogStyles extends GuiNPCInterface {
    @Shadow public Quest selectedQuest;
    @Shadow public String selectedCategory;
    @Shadow public HashMap<String, List<Quest>> activeQuests;
    @Shadow private HashMap<String, Quest> categoryQuests;
    @Shadow private GuiCustomScroll scroll;
    @Shadow private EntityPlayer player;
    @Shadow private int currentPage;
    @Shadow private int maxPages;
    @Shadow TextBlockClient textblock;
    @Unique private Quest cnpcplus$objectiveQuest;
    @Unique private QuestObjectiveList cnpcplus$objectiveList;

    @Inject(method = "func_73866_w_", at = @At("HEAD"), require = 1)
    private void cnpcplus$rebuildActiveQuests(CallbackInfo ci) {
        activeQuests.clear();
        categoryQuests.clear();
    }

    @Inject(method = "func_73866_w_", at = @At(value = "INVOKE",
            target = "Ljava/util/HashMap;clear()V", ordinal = 0), require = 1)
    private void cnpcplus$validateSelection(CallbackInfo ci) {
        List<Quest> quests = activeQuests.get(selectedCategory);
        if (quests == null) selectedCategory = "";
        if (quests == null || selectedQuest != null && !quests.contains(selectedQuest)) {
            selectedQuest = null;
            textblock = null;
            currentPage = 0;
            maxPages = 1;
            if (scroll != null) scroll.selected = -1;
        }
    }

    @Inject(method = "func_73866_w_", at = @At(value = "INVOKE",
            target = "Lnoppes/npcs/client/gui/util/GuiNPCInterface;func_73866_w_()V", shift = At.Shift.AFTER), require = 1)
    private void cnpcplus$fitObjectivePanel(CallbackInfo ci) {
        // The native background is 319px wide although xSize is only 280.
        guiLeft = Math.max(0, Math.min(guiLeft, width - 319));
    }

    @Inject(method = "func_73866_w_", at = @At("RETURN"), require = 1)
    private void cnpcplus$initObjectives(CallbackInfo ci) {
        if (selectedQuest == null || !(selectedQuest.questInterface instanceof QuestItem)
                || (Object) this instanceof PlayerTextPreview.LogPage) {
            cnpcplus$objectiveQuest = null;
            cnpcplus$objectiveList = null;
            return;
        }
        if (cnpcplus$objectiveQuest != selectedQuest) {
            cnpcplus$objectiveQuest = selectedQuest;
            cnpcplus$objectiveList = new QuestObjectiveList(guiLeft + 142, guiTop + 140,
                    selectedQuest.questInterface.getObjectives(player));
        }
        cnpcplus$objectiveList.x = guiLeft + 142;
        cnpcplus$objectiveList.y = guiTop + 140;
        cnpcplus$objectiveList.mouseReleased(0, 0);
        buttonList.add(cnpcplus$objectiveList);
    }

    @Redirect(method = "drawProgress", at = @At(value = "INVOKE",
            target = "Lnoppes/npcs/quests/QuestInterface;getObjectives(Lnet/minecraft/entity/player/EntityPlayer;)[Lnoppes/npcs/api/handler/data/IQuestObjective;"), require = 1)
    private IQuestObjective[] cnpcplus$previewProgress(QuestInterface quest, EntityPlayer player) {
        return (Object) this instanceof PlayerTextPreview.LogPage
                ? new IQuestObjective[0] : quest.getObjectives(player);
    }

    @Inject(method = "drawProgress", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$drawItemObjectives(CallbackInfo ci) {
        if (cnpcplus$objectiveList == null) return;
        int left = guiLeft + 142;
        int color = CustomNpcResourceListener.DefaultTextColor;
        Minecraft.getMinecraft().fontRenderer.drawString(I18n.translateToLocal("quest.objectives") + ":",
                left, guiTop + 130, color);
        String complete = selectedQuest.getNpcName();
        if (complete != null && !complete.isEmpty()) {
            Minecraft.getMinecraft().fontRenderer.drawString(I18n.translateToLocalFormatted("quest.completewith", complete),
                    left, guiTop + 182, color);
        }
        ci.cancel();
    }

    @Redirect(method = "scrollClicked", at = @At(value = "NEW", target = "noppes/npcs/client/TextBlockClient"), require = 1)
    private TextBlockClient cnpcplus$block(String text, int width, boolean mcFont, Object[] context) {
        StyledTextBlock block = new StyledTextBlock(null, TextStyles.get(selectedQuest, TextStyles.LOG, text), width - 12,
                CustomNpcResourceListener.DefaultTextColor, mcFont, context);
        maxPages = Math.max(1, (block.lines.size() + 9) / 10); return block;
    }
    @Inject(method = "drawQuestText", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$draw(CallbackInfo ci) {
        if (!(textblock instanceof StyledTextBlock)) return;
        GuiNPCInterface gui = (GuiNPCInterface) (Object) this; int height = Minecraft.getMinecraft().fontRenderer.FONT_HEIGHT;
        for (int row = 0; row < 10 && currentPage * 10 + row < textblock.lines.size(); row++)
            ((StyledTextBlock) textblock).draw(currentPage * 10 + row, gui.guiLeft + 142, gui.guiTop + 20 + row * height,
                    height, CustomNpcResourceListener.DefaultTextColor);
        TextScrollbar.draw(gui.guiLeft + 309, gui.guiTop + 20, 10 * height, currentPage, 1, maxPages);
        ci.cancel();
    }
}
