package bin.cnpcplus.mixin.gui;

import net.minecraft.client.gui.GuiButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(GuiButton.class)
public interface GuiButtonHoverAccess {
    @Accessor("hovered") void cnpcplus$hovered(boolean hovered);
}
