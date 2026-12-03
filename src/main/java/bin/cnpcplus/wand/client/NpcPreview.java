package bin.cnpcplus.wand.client;

import bin.cnpcplus.craftingview.network.CraftingViewNetwork;
import bin.cnpcplus.wand.PacketWandNpc;
import bin.cnpcplus.clone.CloneMounts;
import bin.cnpcplus.api.preview.ClonePreviewApi;
import bin.cnpcplus.api.preview.ClientClonePreviewApi;
import bin.cnpcplus.shader.client.PostRenderState;
import java.util.Objects;
import java.util.function.Supplier;
import java.nio.IntBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.nbt.NBTTagCompound;
import noppes.npcs.client.gui.util.GuiNPCInterface;
import noppes.npcs.entity.EntityNPCInterface;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

/** One detached preview per list; selection identity and request token isolate delayed replies. */
public final class NpcPreview {
    private int mode = -1, tab, id;
    private String name;
    private long request, opened;
    private EntityLivingBase entity;
    private ClientClonePreviewApi.Preview model;
    private boolean riders, riderStateKnown;
    public void clear() {
        if (model != null) model.close();
        model = null; mode = -1; name = null; request = 0; entity = null; riders = riderStateKnown = false;
    }
    public void select(int mode, int id, int tab, String name, Supplier<NBTTagCompound> local) {
        if (this.mode == mode && this.id == id && this.tab == tab && Objects.equals(this.name, name)) return;
        clear();
        this.mode = mode; this.id = id; this.tab = tab; this.name = name;
        opened = request = System.nanoTime();
        if (name == null) return;
        if (mode == 2 || mode == 3)
            CraftingViewNetwork.CHANNEL.sendToServer(new PacketWandNpc(id, mode, request, tab, name));
        else {
            NBTTagCompound tag = local.get();
            if (tag != null && ClonePreviewApi.hasProviders()) {
                tag = tag.copy();
                tag.setTag(ClonePreviewApi.EXTENSIONS, ClonePreviewApi.snapshot(tag, null));
            }
            load(tag);
        }
    }
    private void load(NBTTagCompound tag) {
        if (model != null) model.close();
        model = null;
        riderStateKnown = tag != null;
        riders = tag != null && (tag.getBoolean("CNPCPlusHasRiders")
                || !tag.getTagList("Passengers", 10).isEmpty()
                || tag.getCompoundTag(CloneMounts.SOURCE).getBoolean("HasRiders"));
        Entity value = tag == null ? null : EntityList.createEntityFromNBT(tag.copy(), Minecraft.getMinecraft().world);
        entity = value instanceof EntityLivingBase ? (EntityLivingBase) value : null;
        if (entity instanceof EntityNPCInterface) model = ClientClonePreviewApi.prepare((EntityNPCInterface)entity, tag);
    }
    public void receive(PacketWandNpc packet) {
        if (packet.action == mode && packet.id == id && packet.tab == tab && packet.request == request && Objects.equals(packet.name, name))
            load(packet.snapshot);
    }
    public void render(GuiNPCInterface gui, int x, int y, int width, int height) {
        int left = gui.guiLeft + x, top = gui.guiTop + y;
        GuiNPCInterface.drawRect(left, top, left + width, top + height, 0xFF000000);
        int modelHeight = height;
        if (riderStateKnown) {
            modelHeight -= Minecraft.getMinecraft().fontRenderer.FONT_HEIGHT + 4;
            Minecraft.getMinecraft().fontRenderer.drawString(
                    net.minecraft.client.resources.I18n.format(riders ? "cnpcplus.clone.ridersYes" : "cnpcplus.clone.ridersNo"),
                    left + 3, top + modelHeight + 2, 0x35D6E8);
        }
        if (entity == null || width <= 0 || modelHeight <= 0) return;
        int rotation = (int)((System.nanoTime() - opened) / 1_000_000_000.0 * 12) % 360;
        EntityNPCInterface npc = entity instanceof EntityNPCInterface ? (EntityNPCInterface) entity : null;
        int showName = npc == null ? 1 : npc.display.getShowName();
        if (npc != null) npc.display.setShowName(1);
        try {
            ClientClonePreviewApi.View view = new ClientClonePreviewApi.View(gui, left, top, width, modelHeight, rotation);
            if (model != null) {
                model.render(view);
                return;
            }
            Minecraft mc = Minecraft.getMinecraft();
            double fx = mc.displayWidth / (double) gui.width, fy = mc.displayHeight / (double) gui.height;
            int clipLeft = (int)Math.floor(left * fx), clipBottom = (int)Math.floor(mc.displayHeight - (top + modelHeight) * fy);
            int clipRight = (int)Math.ceil((left + width) * fx), clipTop = (int)Math.ceil(mc.displayHeight - top * fy);
            if (GL11.glIsEnabled(GL11.GL_SCISSOR_TEST)) {
                IntBuffer old = BufferUtils.createIntBuffer(16);
                GL11.glGetInteger(GL11.GL_SCISSOR_BOX, old);
                clipLeft = Math.max(clipLeft, old.get(0)); clipBottom = Math.max(clipBottom, old.get(1));
                clipRight = Math.min(clipRight, old.get(0) + old.get(2)); clipTop = Math.min(clipTop, old.get(1) + old.get(3));
            }
            try (PostRenderState state = new PostRenderState()) {
                GL11.glEnable(GL11.GL_SCISSOR_TEST);
                GL11.glScissor(clipLeft, clipBottom, Math.max(0, clipRight - clipLeft), Math.max(0, clipTop - clipBottom));
                view.renderNative(entity);
            }
        } finally {
            if (npc != null) npc.display.setShowName(showName);
        }
    }
}
