package bin.cnpcplus.clone;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.nbt.NBTTagCompound;
import noppes.npcs.client.NoppesUtil;
import noppes.npcs.client.controllers.ClientCloneController;

/** Client half of the detached clone editor. */
public final class CloneEditorClient {
    private static long request;
    private static boolean serverSide;
    private static int tab;
    private static String name;
    private CloneEditorClient() {}

    public static boolean active() { return request != 0; }

    public static boolean begin(boolean remote, int cloneTab, String cloneName, NBTTagCompound local) {
        if (active()) return false;
        request = System.nanoTime(); serverSide = remote; tab = cloneTab; name = cloneName;
        CloneEditorNetwork.send(request, remote, cloneTab, cloneName, local);
        return true;
    }

    static void page(CloneEditorNetwork.Page page) {
        if (page.request != request) return;
        if (!page.open) {
            if (page.data != null && !serverSide) ClientCloneController.Instance.addClone(page.data, name, tab);
            clear();
            return;
        }
        if (!page.success || Minecraft.getMinecraft().world == null) {
            clear(); return;
        }
        if (page.gui < 0 || page.gui >= noppes.npcs.constants.EnumGuiType.values().length) { clear(); return; }
        Entity entity = EntityList.createEntityFromNBT(page.data, Minecraft.getMinecraft().world);
        if (!(entity instanceof noppes.npcs.entity.EntityNPCInterface)) { clear(); return; }
        noppes.npcs.client.NoppesUtil.setLastNpc((noppes.npcs.entity.EntityNPCInterface) entity);
        noppes.npcs.CustomNpcs.proxy.openGui((noppes.npcs.entity.EntityNPCInterface) entity,
                noppes.npcs.constants.EnumGuiType.values()[page.gui], page.x, page.y, page.z);
    }

    public static void close() {
        if (!active()) return;
        CloneEditorNetwork.close(request);
        clear();
    }

    public static void closeFrom(noppes.npcs.client.gui.util.GuiNPCInterface parent) {
        try { parent.save(); }
        catch (RuntimeException error) { noppes.npcs.LogWriter.error("Clone editor page save failed", error); }
        finally {
            try { parent.displayGuiScreen(null); }
            finally { try { parent.player.closeScreen(); } finally { close(); } }
        }
    }

    private static void clear() {
        request = 0; name = null; tab = 0; serverSide = false;
        NoppesUtil.setLastNpc(null);
    }
}
