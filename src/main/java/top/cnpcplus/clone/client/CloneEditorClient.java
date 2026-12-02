package top.cnpcplus.clone.client;

import java.io.IOException;
import java.util.HashSet;
import java.util.Set;
import io.netty.buffer.Unpooled;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import noppes.npcs.client.ClientProxy;
import noppes.npcs.client.NoppesUtil;
import noppes.npcs.client.controllers.ClientCloneController;
import noppes.npcs.client.gui.mainmenu.GuiNpcDisplay;
import noppes.npcs.client.gui.util.GuiNPCInterface;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.shared.client.gui.components.GuiTextFieldNop;
import noppes.npcs.shared.client.gui.components.GuiBasic;
import noppes.npcs.shared.client.gui.listeners.IGuiInterface;
import top.cnpcplus.clone.CloneEditorPacket;
import top.cnpcplus.clone.CloneMounts;
import top.cnpcplus.clone.ClonePreviewData;

/** Opening replies are bound to their source screen; closing never waits for a server entity or reply. */
@Mod.EventBusSubscriber(modid = "cnpcplus", value = Dist.CLIENT)
public final class CloneEditorClient {
    private static Screen source, editor;
    private static long pending, session;
    private static final Set<Long> SAVING = new HashSet<>();
    private static EntityNPCInterface editing;
    private CloneEditorClient() {}

    public static boolean isEditing(EntityNPCInterface npc) { return editing != null && editing == npc; }
    public static boolean isPending(Screen screen) { return pending != 0 && source == screen; }
    public static void begin(Screen screen, boolean serverSide, boolean captured, int tab, String name, CompoundTag local) {
        if (pending != 0) return;
        try {
            if (!ClonePreviewData.validSelection(tab, name)) throw new IOException("invalid clone name");
            if (!serverSide) {
                var controller = ClientCloneController.Instance;
                CompoundTag saved = local == null ? controller.getCloneData(null, name, tab) : local.copy();
                CloneMounts.members(saved);
                name = CloneEditorPacket.uniqueName(controller, tab, name);
                saved = saved.copy(); saved.remove(CloneMounts.SOURCE);
                long before = controller.lastLoaded;
                controller.addClone(saved.copy(), name, tab);
                if (before == controller.lastLoaded) throw new IOException("local backup save failed");
                local = saved;
            }
            pending = System.nanoTime(); source = screen;
            CloneEditorPacket.send(pending, serverSide, captured, tab, name, serverSide ? null : local);
        } catch (IOException | RuntimeException error) { message("cnpcplus.clone.editFailed"); }
    }
    public static void accept(CloneEditorPacket.Reply reply) {
        Minecraft mc = Minecraft.getInstance();
        if (!reply.opening()) {
            if (!SAVING.remove(reply.request()) && reply.request() != session) return;
            if (reply.data() == null) { message("cnpcplus.clone.editor.saveFailed"); return; }
            if (!reply.serverSide()) {
                var controller = ClientCloneController.Instance;
                long before = controller.lastLoaded;
                controller.addClone(reply.data().copy(), reply.name(), reply.tab());
                if (before == controller.lastLoaded) { message("cnpcplus.clone.editor.saveFailed"); return; }
            }
            message("cnpcplus.clone.backupSaved", reply.name());
            return;
        }
        if (reply.request() != pending || mc.screen != source) {
            if (mc.getConnection() != null) CloneEditorPacket.close(reply.request());
            if (reply.request() == pending) { pending = 0; source = null; }
            return;
        }
        if (source instanceof GuiBasic gui && gui.getButton(91) != null) gui.getButton(91).setEnabled(true);
        pending = 0; source = null;
        if (reply.data() == null) { message("cnpcplus.clone.editFailed"); return; }
        var type = EntityType.byString(reply.data().getString("CNPCPlusPreviewType")).orElse(null);
        EntityNPCInterface npc = mc.level != null && type != null && type.create(mc.level) instanceof EntityNPCInterface copy ? copy : null;
        if (npc == null) { CloneEditorPacket.close(reply.request()); message("cnpcplus.clone.editFailed"); return; }
        npc.readSpawnData(reply.data());
        editing = npc; session = reply.request();
        NoppesUtil.setLastNpc(npc);
        editor = new GuiNpcDisplay(npc);
        mc.setScreen(editor);
        message("cnpcplus.clone.editingBackup", reply.name());
    }
    /** Only root pages use this path; native subpages still return to their parent. */
    public static boolean close(Screen screen) {
        boolean waiting = isPending(screen);
        if (!waiting && (session == 0 || screen != editor)) return false;
        if (((IGuiInterface)screen).getWrapper().parent != null) return false;
        Minecraft mc = Minecraft.getInstance();
        long request = waiting ? pending : session;
        try {
            if (!waiting) { GuiTextFieldNop.unfocus(); ((IGuiInterface)screen).save(); }
        } catch (RuntimeException error) {
            org.slf4j.LoggerFactory.getLogger("cnpcplus").error("[clone] Closing backup editor after save failure", error);
            message("cnpcplus.clone.editor.saveFailed");
        } finally {
            pending = 0; source = null; session = 0; editing = null; editor = null; SAVING.add(request);
            NoppesUtil.setLastNpc(null);
            mc.setScreen(null);
            if (mc.getConnection() != null) CloneEditorPacket.close(request);
        }
        return true;
    }
    public static void page(CloneEditorPacket.Page reply) {
        var mc = Minecraft.getInstance();
        if (reply.request() != session || session == 0 || mc.screen != editor) return;
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        buf.writeBlockPos(reply.pos());
        // Native getGui owns and releases the buffer, including its failure path.
        Screen next = ClientProxy.getGui(reply.type(), editing, buf);
        if (next != null) { editor = next; mc.setScreen(next); }
    }
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        if (pending != 0 && mc.screen != source) {
            long request = pending; pending = 0; source = null;
            if (mc.getConnection() != null) CloneEditorPacket.close(request);
        }
        if (session != 0 && mc.screen != editor) {
            // Some native pages replace themselves locally rather than asking the server.
            if (mc.screen instanceof GuiNPCInterface page && isEditing(page.npc)) editor = mc.screen;
            else {
                long request = session; session = 0; editing = null; editor = null; SAVING.add(request);
                NoppesUtil.setLastNpc(null);
                if (mc.getConnection() != null) CloneEditorPacket.close(request);
            }
        }
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        pending = 0; session = 0; source = null; editor = null; editing = null; SAVING.clear();
    }
    private static void message(String key, Object... args) {
        var player = Minecraft.getInstance().player;
        if (player != null) player.displayClientMessage(Component.translatable(key, args), false);
    }
}
