package bin.cnpcplus.mixin.advanced;

import bin.cnpcplus.client.gui.SubGuiColorWheel;
import net.minecraft.client.gui.GuiButton;
import noppes.npcs.client.gui.global.GuiNPCManageFactions;
import noppes.npcs.client.gui.util.GuiNPCInterface;
import noppes.npcs.client.gui.util.GuiNpcButton;
import noppes.npcs.controllers.data.Faction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GuiNPCManageFactions.class, remap = false)
public abstract class MixinGuiFactionColorWheel {
    @Shadow private Faction faction;

    @Inject(method = "func_146284_a", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$colorWheel(GuiButton raw, CallbackInfo ci) {
        if (raw.id != 10) return;
        GuiNPCInterface gui = (GuiNPCInterface) (Object) this;
        gui.setSubGui(new SubGuiColorWheel(faction.color, color -> {
            faction.color = color;
            GuiNpcButton button = gui.getButton(10);
            if (button != null) { button.setDisplayText(String.format("%06X", color)); button.setTextColor(color); }
        }));
        ci.cancel();
    }
}
