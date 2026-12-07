package bin.cnpcplus.mixin.gui;

import java.io.IOException;
import java.util.List;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(GuiScreen.class)
public interface GuiScreenButtonsAccess {
    @Accessor("buttonList") List<GuiButton> cnpcplus$buttons();
    @Invoker("actionPerformed") void cnpcplus$action(GuiButton button) throws IOException;
}
