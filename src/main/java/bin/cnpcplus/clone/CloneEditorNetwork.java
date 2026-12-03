package bin.cnpcplus.clone;

import bin.cnpcplus.CnpcPlus;
import bin.cnpcplus.data.NpcExternalData;
import io.netty.buffer.ByteBuf;
import java.io.File;
import java.io.IOException;
import java.util.*;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import noppes.npcs.CustomItems;
import noppes.npcs.CustomNpcs;
import noppes.npcs.CustomNpcsPermissions;
import noppes.npcs.NoppesUtilServer;
import noppes.npcs.constants.EnumGuiType;
import noppes.npcs.controllers.ServerCloneController;
import noppes.npcs.controllers.data.PlayerData;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.constants.EnumPacketServer;

/** Detached, per-player server NPCs back the native editor without entering the world. */
@Mod.EventBusSubscriber(modid = CnpcPlus.MODID)
public final class CloneEditorNetwork {
    private static final Map<UUID, Session> SESSIONS = new HashMap<>();
    private static SimpleNetworkWrapper channel;
    private static final ThreadLocal<Boolean> NATIVE_EDIT = new ThreadLocal<>();
    private static final class Session {
        final long request; final boolean serverSide; final int tab; final String name;
        final NBTTagCompound clone, member; final EntityNPCInterface npc;
        Session(long request, boolean serverSide, int tab, String name, NBTTagCompound clone,
                NBTTagCompound member, EntityNPCInterface npc) {
            this.request=request; this.serverSide=serverSide; this.tab=tab; this.name=name;
            this.clone=clone; this.member=member; this.npc=npc;
        }
    }
    private CloneEditorNetwork() {}

    public static void register(SimpleNetworkWrapper wrapper, int id) {
        channel = wrapper;
        wrapper.registerMessage(RequestHandler.class, Request.class, id++, Side.SERVER);
        wrapper.registerMessage(PageHandler.class, Page.class, id++, Side.CLIENT);
        wrapper.registerMessage(CloseHandler.class, Close.class, id++, Side.SERVER);
    }
    public static void send(long request, boolean serverSide, int tab, String name, NBTTagCompound local) {
        channel.sendToServer(new Request(request, serverSide, tab, name, local));
    }
    public static void close(long request) { channel.sendToServer(new Close(request)); }

    private static boolean allowed(EntityPlayerMP player) {
        return player.getHeldItemMainhand().getItem() == CustomItems.cloner
                && (!CustomNpcs.OpsOnly || NoppesUtilServer.isOp(player))
                && CustomNpcsPermissions.hasPermission(player, CustomNpcsPermissions.NPC_GUI)
                && CustomNpcsPermissions.hasPermission(player, CustomNpcsPermissions.NPC_CLONE);
    }
    private static void start(EntityPlayerMP player, Request request) {
        if (!allowed(player) || request.tab < 1 || request.tab > 9 || !validName(request.name)) {
            sendPage(player, new Page(request.request, false, false, 0, 0, 0, 0, null));
            return;
        }
        try {
            ServerCloneController controller = ServerCloneController.Instance;
            NBTTagCompound clone = request.serverSide
                    ? controller.getCloneData(player, request.name, request.tab)
                    : request.clone == null ? null : request.clone.copy();
            if (clone == null || !NpcExternalData.makePortable(clone)) throw new IOException("克隆数据不可用");
            controller.cleanTags(clone);
            clone.removeTag(CloneMounts.SOURCE);
            List<NBTTagCompound> members = CloneMounts.members(clone);
            NBTTagCompound member = null;
            for (NBTTagCompound candidate : members) {
                String id = candidate.getString("id");
                if (id.startsWith("customnpcs:") || id.startsWith("customnpcs.")) {
                    Entity entity = EntityList.createEntityFromNBT(candidate.copy(), player.world);
                    if (entity instanceof EntityNPCInterface) { member = candidate; break; }
                }
            }
            if (member == null) throw new IOException("克隆中没有可编辑NPC");
            String backup = request.name;
            if (request.serverSide) {
                backup = uniqueName(controller, request.tab, request.name);
                controller.addClone(clone.copy(), backup, request.tab);
                if (controller.getCloneData(null, backup, request.tab) == null) throw new IOException("备份写入失败");
            }
            Entity entity = EntityList.createEntityFromNBT(member.copy(), player.world);
            if (!(entity instanceof EntityNPCInterface)) throw new IOException("NPC无法创建");
            Session session = new Session(request.request, request.serverSide, request.tab, backup,
                    clone, member, (EntityNPCInterface) entity);
            SESSIONS.put(player.getUniqueID(), session);
            PlayerData.get(player).editingNpc = session.npc;
            NoppesUtilServer.sendOpenGui(player, EnumGuiType.MainMenuDisplay, session.npc);
        } catch (IOException | RuntimeException error) {
            CnpcPlus.LOGGER.warn("Cannot open clone editor: {}", error.toString());
            sendPage(player, new Page(request.request, false, false, 0, 0, 0, 0, null));
        }
    }
    private static String uniqueName(ServerCloneController controller, int tab, String original) throws IOException {
        String candidate = original + "+";
        File dir = new File(controller.getDir(), Integer.toString(tab));
        while (new File(dir, candidate + ".json").exists()) candidate += "+";
        if (!validName(candidate)) throw new IOException("备份名称无效");
        return candidate;
    }
    private static boolean validName(String name) {
        return name != null && !name.trim().isEmpty() && name.length() <= 128
                && name.indexOf('/') < 0 && name.indexOf('\\') < 0;
    }

    /** Called by the native GUI opener Mixin for this detached session only. */
    public static boolean openPage(EntityPlayerMP player, EntityNPCInterface npc, EnumGuiType gui, int x, int y, int z) {
        Session session = SESSIONS.get(player.getUniqueID());
        if (session == null || session.npc != npc) return false;
        NBTTagCompound data = new NBTTagCompound(); npc.writeToNBTAtomically(data);
        data.setString("id", EntityList.getKey(npc).toString());
        sendPage(player, new Page(session.request, true, true, gui.ordinal(), x, y, z, data));
        return true;
    }
    /** Keeps PlayerData.editingNpc pointed at the detached object across native page requests. */
    public static boolean retainEditing(net.minecraft.entity.player.EntityPlayer player, EntityNPCInterface npc) {
        Session session = SESSIONS.get(player.getUniqueID());
        if (session == null || session.npc != npc) return false;
        PlayerData.get(player).editingNpc = npc;
        return true;
    }
    public static void enterNativePacket(EntityPlayerMP player) {
        Session session = SESSIONS.get(player.getUniqueID());
        if (session != null && PlayerData.get(player).editingNpc == session.npc) NATIVE_EDIT.set(Boolean.TRUE);
    }
    public static void leaveNativePacket() { NATIVE_EDIT.remove(); }
    public static boolean allowNativeTool(EnumPacketServer type) {
        return Boolean.TRUE.equals(NATIVE_EDIT.get())
                && type != EnumPacketServer.Delete && type != EnumPacketServer.RemoteDelete;
    }
    private static void finish(EntityPlayerMP player, long request) {
        Session session = SESSIONS.get(player.getUniqueID());
        if (session == null || session.request != request) return;
        SESSIONS.remove(player.getUniqueID());
        if (PlayerData.get(player).editingNpc == session.npc) PlayerData.get(player).editingNpc = null;
        NBTTagCompound result = null;
        try {
            NBTTagCompound updated = new NBTTagCompound(); session.npc.writeToNBTAtomically(updated);
            updated.setString("id", EntityList.getKey(session.npc).toString());
            if (!NpcExternalData.makePortable(updated)) throw new IOException("外置数据不可用");
            NBTTagList passengers = session.member.getTagList("Passengers", 10).copy();
            for (String key : new ArrayList<>(session.member.getKeySet())) session.member.removeTag(key);
            session.member.merge(updated);
            if (!passengers.isEmpty()) session.member.setTag("Passengers", passengers);
            if (!NpcExternalData.makePortable(session.clone)) throw new IOException("克隆数据不可用");
            if (session.serverSide) {
                ServerCloneController controller = ServerCloneController.Instance;
                controller.addClone(session.clone.copy(), session.name, session.tab);
                if (controller.getCloneData(null, session.name, session.tab) == null) throw new IOException("编辑后的克隆保存失败");
            } else result = session.clone.copy();
        } catch (IOException | RuntimeException error) {
            CnpcPlus.LOGGER.error("Clone editor save failed; initial backup retained", error);
        }
        sendPage(player, new Page(session.request, false, session.serverSide || result != null, 0,
                0, 0, 0, result));
    }
    private static void sendPage(EntityPlayerMP player, Page page) { channel.sendTo(page, player); }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.player instanceof EntityPlayerMP) {
            EntityPlayerMP player = (EntityPlayerMP) event.player;
            Session session = SESSIONS.get(player.getUniqueID());
            if (session != null) finish(player, session.request);
        }
    }
    public static void clearSessions() { SESSIONS.clear(); }

    public static final class Request implements IMessage {
        long request; boolean serverSide; int tab; String name; NBTTagCompound clone;
        public Request() {}
        Request(long request, boolean serverSide, int tab, String name, NBTTagCompound clone) {
            this.request=request; this.serverSide=serverSide; this.tab=tab; this.name=name; this.clone=clone;
        }
        @Override public void fromBytes(ByteBuf buf) { request=buf.readLong(); serverSide=buf.readBoolean(); tab=buf.readInt(); name=ByteBufUtils.readUTF8String(buf); clone=ByteBufUtils.readTag(buf); }
        @Override public void toBytes(ByteBuf buf) { buf.writeLong(request); buf.writeBoolean(serverSide); buf.writeInt(tab); ByteBufUtils.writeUTF8String(buf,name); ByteBufUtils.writeTag(buf,clone); }
    }
    public static final class RequestHandler implements IMessageHandler<Request,IMessage> {
        @Override public IMessage onMessage(Request message, MessageContext context) {
            EntityPlayerMP player=context.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> start(player,message)); return null;
        }
    }
    public static final class Close implements IMessage {
        long request; public Close() {} Close(long request) { this.request=request; }
        @Override public void fromBytes(ByteBuf buf) { request=buf.readLong(); }
        @Override public void toBytes(ByteBuf buf) { buf.writeLong(request); }
    }
    public static final class CloseHandler implements IMessageHandler<Close,IMessage> {
        @Override public IMessage onMessage(Close message, MessageContext context) {
            EntityPlayerMP player=context.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> finish(player,message.request)); return null;
        }
    }
    public static final class Page implements IMessage {
        long request; boolean open, success; int gui,x,y,z; NBTTagCompound data;
        public Page() {}
        Page(long request, boolean open, boolean success, int gui, int x, int y, int z, NBTTagCompound data) {
            this.request=request; this.open=open; this.success=success; this.gui=gui; this.x=x; this.y=y; this.z=z; this.data=data;
        }
        @Override public void fromBytes(ByteBuf buf) { request=buf.readLong(); open=buf.readBoolean(); success=buf.readBoolean(); gui=buf.readInt(); x=buf.readInt(); y=buf.readInt(); z=buf.readInt(); data=ByteBufUtils.readTag(buf); }
        @Override public void toBytes(ByteBuf buf) { buf.writeLong(request); buf.writeBoolean(open); buf.writeBoolean(success); buf.writeInt(gui); buf.writeInt(x); buf.writeInt(y); buf.writeInt(z); ByteBufUtils.writeTag(buf,data); }
    }
    public static final class PageHandler implements IMessageHandler<Page,IMessage> {
        @SideOnly(Side.CLIENT) @Override public IMessage onMessage(Page message, MessageContext context) {
            net.minecraft.client.Minecraft.getMinecraft().addScheduledTask(() -> CloneEditorClient.page(message)); return null;
        }
    }
}
