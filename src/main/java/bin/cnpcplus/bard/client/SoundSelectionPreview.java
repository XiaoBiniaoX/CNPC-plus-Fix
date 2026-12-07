package bin.cnpcplus.bard.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import noppes.npcs.client.gui.select.GuiSoundSelection;
import noppes.npcs.client.gui.util.GuiContainerNPCInterface;
import noppes.npcs.client.gui.util.GuiNPCInterface;

/** Automatic bard playback yields to the shared sound picker, including nested pickers. */
public final class SoundSelectionPreview {
    private SoundSelectionPreview() {}

    public static boolean isOpen() {
        GuiScreen screen = Minecraft.getMinecraft().currentScreen;
        if (screen instanceof GuiNPCInterface && ((GuiNPCInterface) screen).hasSubGui())
            screen = ((GuiNPCInterface) screen).getSubGui();
        else if (screen instanceof GuiContainerNPCInterface && ((GuiContainerNPCInterface) screen).hasSubGui())
            screen = ((GuiContainerNPCInterface) screen).getSubGui();
        return screen instanceof GuiSoundSelection;
    }
}
