package top.cnpcplus.mixin;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import noppes.npcs.client.gui.script.GuiScriptForge;
import noppes.npcs.client.gui.script.GuiScriptInterface;
import noppes.npcs.client.gui.script.GuiScriptPlayers;
import noppes.npcs.shared.client.gui.components.GuiLabel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** An unopened server snapshot is not an empty document the user chose to save. */
@Mixin(value = {GuiScriptPlayers.class, GuiScriptForge.class}, remap = false)
public abstract class MixinGlobalScriptLoad extends GuiScriptInterface {
    @Unique private boolean cnpcplus$loaded;

    @Inject(method = "setGuiData", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$receiveScripts(CompoundTag data, CallbackInfo ci) {
        int type = (Object)this instanceof GuiScriptPlayers ? 4 : 3;
        if (cnpcplus$loaded || data.getInt("CNPCPlusScriptType") != type || !data.contains("Scripts", Tag.TAG_LIST)) {
            ci.cancel();
            return;
        }
        cnpcplus$loaded = true;
    }

    @Inject(method = "save", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$saveLoadedOnly(CallbackInfo ci) {
        if (!cnpcplus$loaded) ci.cancel();
    }

    @Override public void m_7856_() {
        super.m_7856_();
        if (cnpcplus$loaded) return;
        wrapper.npcbuttons.values().forEach(button -> button.setEnabled(false));
        wrapper.topbuttons.values().forEach(button -> button.visible = false);
        addLabel(new GuiLabel(420, "cnpcplus.script.loading", guiLeft + 8, guiTop - 12));
    }
}
