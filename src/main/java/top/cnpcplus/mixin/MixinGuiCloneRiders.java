package top.cnpcplus.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import noppes.npcs.client.gui.GuiNpcMobSpawnerAdd;
import noppes.npcs.client.gui.util.GuiNPCInterface;
import noppes.npcs.shared.client.gui.components.GuiButtonNop;
import noppes.npcs.shared.client.gui.components.GuiLabel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpcplus.clone.CloneMounts;
import top.cnpcplus.wand.network.WandNpcPacket;

@Mixin(value = GuiNpcMobSpawnerAdd.class, remap = false)
public abstract class MixinGuiCloneRiders extends GuiNPCInterface {
    @Shadow private CompoundTag compound;
    @Shadow private static boolean serverSide;
    @Shadow private static int tab;
    @Unique private long cnpcplus$request;
    @Unique private boolean cnpcplus$copyFailed;

    @Inject(method = "init", at = @At("TAIL"), require = 1)
    private void cnpcplus$riders(CallbackInfo ci) {
        var source = compound.getCompound(CloneMounts.SOURCE);
        addLabel(new GuiLabel(90, "cnpcplus.clone.copyRiders", guiLeft + 4, guiTop + 124));
        addButton(new GuiButtonNop(this, 90, guiLeft + 100, guiTop + 119, 66, 20,
                new String[]{"gui.no", "gui.yes"}, source.getBoolean("Riders") ? 1 : 0));
        getButton(90).setEnabled(source.hasUUID("UUID") && cnpcplus$request == 0);
        getButton(0).setEnabled(cnpcplus$request == 0 && !cnpcplus$copyFailed);
        addButton(new GuiButtonNop(this, 91, guiLeft + 4, guiTop + 185, 162, 20, "cnpcplus.clone.copyAndEdit"));
        getButton(91).setEnabled(cnpcplus$request == 0 && !cnpcplus$copyFailed
                && !top.cnpcplus.clone.client.CloneEditorClient.isPending(this));
    }

    @Inject(method = "buttonEvent", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$toggleRiders(GuiButtonNop button, CallbackInfo ci) {
        if (button.id == 91) {
            ci.cancel();
            if (cnpcplus$request != 0 || cnpcplus$copyFailed) return;
            top.cnpcplus.clone.client.CloneEditorClient.begin(this, serverSide, true, tab, getTextField(0).getValue(), compound);
            getButton(91).setEnabled(!top.cnpcplus.clone.client.CloneEditorClient.isPending(this));
            return;
        }
        if (button.id == 0 && (cnpcplus$request != 0 || cnpcplus$copyFailed)) { ci.cancel(); return; }
        if (button.id != 90) return;
        cnpcplus$request = System.nanoTime();
        cnpcplus$copyFailed = false;
        boolean enabled = button.getValue() == 1;
        CloneMounts.setCopyRiders(player.getMainHandItem(), enabled);
        getButton(0).setEnabled(false);
        getButton(90).setEnabled(false);
        getButton(91).setEnabled(false);
        WandNpcPacket.setCopyRiders(enabled, cnpcplus$request);
        ci.cancel();
    }

    @Inject(method = "accept", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$waitForCopy(boolean confirm, CallbackInfo ci) {
        if (confirm && (cnpcplus$request != 0 || cnpcplus$copyFailed)) ci.cancel();
    }

    @Inject(method = "setGuiData", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$receiveCopy(CompoundTag reply, CallbackInfo ci) {
        if (!reply.contains("CNPCPlusCopyRequest")) return;
        ci.cancel();
        if (cnpcplus$request == 0 || reply.getLong("CNPCPlusCopyRequest") != cnpcplus$request) return;
        cnpcplus$request = 0;
        cnpcplus$copyFailed = !reply.contains("CNPCPlusClone");
        if (!cnpcplus$copyFailed) compound = reply.getCompound("CNPCPlusClone").copy();
        getButton(0).setEnabled(!cnpcplus$copyFailed);
        getButton(90).setEnabled(true);
        getButton(91).setEnabled(!cnpcplus$copyFailed);
    }

    @Override public void render(GuiGraphics g, int x, int y, float partial) {
        super.render(g, x, y, partial);
        if (hasSubGui()) return;
        if (cnpcplus$request != 0 || cnpcplus$copyFailed) g.drawWordWrap(font,
                Component.translatable(cnpcplus$copyFailed ? "cnpcplus.clone.recaptureFailed" : "cnpcplus.clone.recapturing"),
                guiLeft + 4, guiTop + 145, imageWidth - 8, cnpcplus$copyFailed ? 0xFFAA0000 : 0xFF202020);
        else g.drawWordWrap(font, Component.translatable("cnpcplus.clone.riderHelp"),
                guiLeft + 4, guiTop + 145, imageWidth - 8, 0xFF202020);
    }
}
