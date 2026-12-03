package bin.cnpcplus.mixin.wand;

import bin.cnpcplus.clone.CloneMounts;
import bin.cnpcplus.clone.CloneEditorClient;
import bin.cnpcplus.craftingview.network.CraftingViewNetwork;
import bin.cnpcplus.wand.PacketWandNpc;
import bin.cnpcplus.wand.client.PreviewReceiver;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.nbt.NBTTagCompound;
import noppes.npcs.client.gui.GuiNpcMobSpawnerAdd;
import noppes.npcs.client.controllers.ClientCloneController;
import noppes.npcs.client.gui.util.GuiNPCInterface;
import noppes.npcs.client.gui.util.GuiNpcButton;
import noppes.npcs.client.gui.util.GuiNpcLabel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GuiNpcMobSpawnerAdd.class, remap = false)
public abstract class MixinGuiNpcMobSpawnerAddRiders extends GuiNPCInterface implements PreviewReceiver {
    @Shadow private NBTTagCompound compound;
    @Shadow private static boolean serverSide;
    @Shadow private static int tab;
    @Unique private long cnpcplus$request;
    @Unique private boolean cnpcplus$failed;

    @Inject(method = "func_73866_w_", at = @At("TAIL"), require = 1)
    private void cnpcplus$riderControls(CallbackInfo ci) {
        closeOnEsc = true;
        NBTTagCompound source = compound.getCompoundTag(CloneMounts.SOURCE);
        addLabel(new GuiNpcLabel(90, "cnpcplus.clone.copyRiders", guiLeft + 4, guiTop + 124));
        addButton(new GuiNpcButton(90, guiLeft + 100, guiTop + 119, 66, 20,
                new String[]{"gui.no", "gui.yes"}, source.getBoolean("Riders") ? 1 : 0));
        getButton(90).setEnabled(source.hasUniqueId("UUID"));
        addLabel(new GuiNpcLabel(91, hasRiders()
                ? "cnpcplus.clone.ridersYes" : "cnpcplus.clone.ridersNo", guiLeft + 4, guiTop + 148));
        addLabel(new GuiNpcLabel(92, "", guiLeft + 4, guiTop + 168));
        addButton(new GuiNpcButton(91, guiLeft + 170, guiTop + 70, 82, 20,
                "cnpcplus.clone.copyAndEdit"));
    }

    @Inject(method = "buttonEvent", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$toggleRiders(GuiButton raw, CallbackInfo ci) {
        if (raw.id == 91) {
            String original = getTextField(0).getText().trim();
            if (original.isEmpty()) { ci.cancel(); return; }
            if (serverSide) CloneEditorClient.begin(true, tab, original, null);
            else {
                String backup = original + "+";
                java.util.List<String> names = ClientCloneController.Instance.getClones(tab);
                while (names.contains(backup)) backup += "+";
                NBTTagCompound copy = compound.copy();
                ClientCloneController.Instance.addClone(copy.copy(), backup, tab);
                if (ClientCloneController.Instance.getCloneData(null, backup, tab) == null) {
                    ci.cancel(); return;
                }
                CloneEditorClient.begin(false, tab, backup, copy);
            }
            ci.cancel(); return;
        }
        if (raw.id != 90) return;
        GuiNpcButton button = (GuiNpcButton) raw;
        NBTTagCompound settings = new NBTTagCompound();
        settings.setBoolean(CloneMounts.COPY_RIDERS, button.getValue() == 1);
        CloneMounts.setCopyRiders(player.getHeldItemMainhand(), settings.getBoolean(CloneMounts.COPY_RIDERS));
        cnpcplus$request = System.nanoTime(); cnpcplus$failed = false;
        getButton(90).setEnabled(false); getLabel(92).label = "";
        PacketWandNpc packet = new PacketWandNpc(-1, 5, cnpcplus$request, 0, ""); packet.snapshot = settings;
        CraftingViewNetwork.CHANNEL.sendToServer(packet);
        ci.cancel();
    }

    @Override public void cnpcplus$receive(PacketWandNpc packet) {
        if (packet.action != 5 || cnpcplus$request == 0 || packet.request != cnpcplus$request) return;
        cnpcplus$request = 0; cnpcplus$failed = packet.snapshot == null;
        if (!cnpcplus$failed) {
            compound = packet.snapshot.copy();
            getLabel(91).label = net.minecraft.util.text.translation.I18n.translateToLocal(
                    hasRiders() ? "cnpcplus.clone.ridersYes" : "cnpcplus.clone.ridersNo");
        }
        getButton(0).setEnabled(true); getButton(90).setEnabled(true);
        getLabel(92).label = cnpcplus$failed
                ? net.minecraft.util.text.translation.I18n.translateToLocal("cnpcplus.clone.recaptureFailed") : "";
    }

    @Unique private boolean hasRiders() {
        NBTTagCompound source = compound.getCompoundTag(CloneMounts.SOURCE);
        return source.getBoolean("HasRiders") || !compound.getTagList("Passengers", 10).isEmpty();
    }
}
