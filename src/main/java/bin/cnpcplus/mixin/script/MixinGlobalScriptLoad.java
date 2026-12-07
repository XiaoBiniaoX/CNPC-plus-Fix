package bin.cnpcplus.mixin.script;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.nbt.NBTTagCompound;
import noppes.npcs.client.gui.script.GuiScriptForge;
import noppes.npcs.client.gui.script.GuiScriptInterface;
import noppes.npcs.client.gui.script.GuiScriptPlayers;
import noppes.npcs.client.gui.util.GuiNpcLabel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A window awaiting its server snapshot is not an intentionally empty script. */
@Mixin(value = {GuiScriptPlayers.class, GuiScriptForge.class}, remap = false)
public abstract class MixinGlobalScriptLoad extends GuiScriptInterface {
    @Unique private boolean cnpcplus$loaded;

    @Inject(method = "setGuiData", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$receiveScripts(NBTTagCompound data, CallbackInfo ci) {
        String type = (Object) this instanceof GuiScriptPlayers ? "Players" : "Forge";
        if (cnpcplus$loaded || !type.equals(data.getString("CNPCPlusScriptType")) || !data.hasKey("Scripts", 9)) {
            ci.cancel();
            return;
        }
        cnpcplus$loaded = true;
    }

    @Inject(method = "save", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$saveLoadedOnly(CallbackInfo ci) {
        if (!cnpcplus$loaded) ci.cancel();
    }

    @Override public void func_73866_w_() {
        super.func_73866_w_();
        if (cnpcplus$loaded) return;
        for (GuiButton button : buttonList) button.enabled = false;
        addLabel(new GuiNpcLabel(420, "cnpcplus.script.loading", guiLeft + 8, guiTop - 12));
    }
}
