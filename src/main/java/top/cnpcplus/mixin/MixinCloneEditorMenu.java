package top.cnpcplus.mixin;

import net.minecraft.client.gui.screens.Screen;
import noppes.npcs.client.gui.util.GuiNPCInterface;
import noppes.npcs.client.gui.util.GuiNpcMenu;
import noppes.npcs.shared.client.gui.components.GuiMenuTopButton;
import noppes.npcs.shared.client.gui.listeners.IGuiInterface;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpcplus.clone.client.CloneEditorClient;

@Mixin(value = GuiNpcMenu.class, remap = false)
public abstract class MixinCloneEditorMenu {
    @Shadow private IGuiInterface parent;
    @Shadow private GuiMenuTopButton[] topButtons;

    @Inject(method = "initGui", at = @At("TAIL"), require = 1)
    private void cnpcplus$backupMenu(int left, int top, int width, CallbackInfo ci) {
        if (parent instanceof GuiNPCInterface page && CloneEditorClient.isEditing(page.npc)) {
            // The native tab handler checks visibility, but ignores the active flag.
            for (var button : topButtons) if (button.id == 66) button.visible = false;
        }
    }
    @Inject(method = "close", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$closeBackup(CallbackInfo ci) {
        if (CloneEditorClient.close((Screen)parent)) ci.cancel();
    }
}
