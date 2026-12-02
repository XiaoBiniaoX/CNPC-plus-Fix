package top.cnpcplus.mixin;

import net.minecraft.client.gui.screens.Screen;
import noppes.npcs.client.gui.global.GuiNPCManageFactions;
import noppes.npcs.controllers.data.Faction;
import noppes.npcs.shared.client.gui.components.GuiButtonNop;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpcplus.client.gui.SubGuiColorWheel;

@Mixin(value = GuiNPCManageFactions.class, remap = false)
public abstract class MixinGuiFactionColorWheel {
    @Shadow private Faction faction;

    @Inject(method = "init", at = @At("TAIL"), require = 1)
    private void cnpcplus$colorLabel(CallbackInfo ci) {
        GuiButtonNop button = ((GuiNPCManageFactions)(Object)this).getButton(10);
        if (button != null) button.setFGColor(faction.color & 0xFFFFFF);
    }

    @Inject(method = "buttonEvent", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$color(GuiButtonNop button, CallbackInfo ci) {
        if (button.id != 10) return;
        ((GuiNPCManageFactions)(Object)this).setSubGui(new SubGuiColorWheel(faction.color, color -> faction.color = color));
        ci.cancel();
    }

    @Inject(method = "subGuiClosed", at = @At("TAIL"), require = 1)
    private void cnpcplus$refreshColor(Screen screen, CallbackInfo ci) {
        if (screen instanceof SubGuiColorWheel) ((GuiNPCManageFactions)(Object)this).init();
    }
}
