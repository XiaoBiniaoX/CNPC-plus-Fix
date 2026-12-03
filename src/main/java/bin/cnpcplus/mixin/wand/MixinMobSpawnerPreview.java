package bin.cnpcplus.mixin.wand;

import bin.cnpcplus.wand.PacketWandNpc;
import bin.cnpcplus.clone.CloneEditorClient;
import bin.cnpcplus.wand.client.NpcPreview;
import bin.cnpcplus.wand.client.PreviewReceiver;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.client.gui.GuiButton;
import noppes.npcs.client.gui.GuiNpcMobSpawner;
import noppes.npcs.client.gui.util.GuiCustomScroll;
import noppes.npcs.client.gui.util.GuiNPCInterface;
import noppes.npcs.client.gui.util.GuiNpcButton;
import noppes.npcs.client.controllers.ClientCloneController;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GuiNpcMobSpawner.class, remap = false)
public abstract class MixinMobSpawnerPreview extends GuiNPCInterface implements PreviewReceiver {
    @Shadow private GuiCustomScroll scroll;
    @Shadow private int activeTab;
    @Shadow private static int showingClones;
    @Shadow protected abstract NBTTagCompound getCompound();
    @Unique private final NpcPreview cnpcplus$preview = new NpcPreview();
    @Inject(method = "func_73866_w_", at = @At("RETURN"), require = 1)
    private void cnpcplus$init(CallbackInfo ci) {
        cnpcplus$preview.clear();
        if (showingClones == 0 || showingClones == 2)
            addButton(new GuiNpcButton(93, guiLeft + 170, guiTop + 54, 82, 20, "cnpcplus.clone.copyAndEdit"));
    }
    @Override public void drawScreen(int x, int y, float partial) {
        super.drawScreen(x, y, partial);
        if (hasSubGui()) { cnpcplus$preview.clear(); return; }
        cnpcplus$preview.select(showingClones, 0, activeTab, scroll.getSelected(), this::getCompound);
        cnpcplus$preview.render(this, 171, 128, 80, 85);
    }
    @Override public void cnpcplus$receive(PacketWandNpc packet) { cnpcplus$preview.receive(packet); }
    @Inject(method = "save", at = @At("HEAD"), require = 1)
    private void cnpcplus$close(CallbackInfo ci) { cnpcplus$preview.clear(); }
    @Inject(method = "func_146284_a", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$copyEdit(GuiButton button, CallbackInfo ci) {
        if (button.id != 93) return;
        String selected = scroll.getSelected();
        if (selected != null) {
            if (showingClones == 2) CloneEditorClient.begin(true, activeTab, selected, null);
            else {
                NBTTagCompound source = ClientCloneController.Instance.getCloneData(player, selected, activeTab);
                if (source != null) {
                    String backup = selected + "+";
                    java.util.List<String> names = ClientCloneController.Instance.getClones(activeTab);
                    while (names.contains(backup)) backup += "+";
                    ClientCloneController.Instance.addClone(source.copy(), backup, activeTab);
                    if (ClientCloneController.Instance.getCloneData(null, backup, activeTab) != null)
                        CloneEditorClient.begin(false, activeTab, backup, source.copy());
                }
            }
        }
        ci.cancel();
    }
    @Override public void onGuiClosed() { cnpcplus$preview.clear(); super.onGuiClosed(); }
}
