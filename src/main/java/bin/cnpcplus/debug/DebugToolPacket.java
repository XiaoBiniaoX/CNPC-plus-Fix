package bin.cnpcplus.debug;

import bin.cnpcplus.quest.QuestCraft;
import bin.cnpcplus.quest.QuestExplore;
import io.netty.buffer.ByteBuf;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.EnumHand;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.*;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import noppes.npcs.CustomNpcs;
import noppes.npcs.CustomNpcsPermissions;
import noppes.npcs.NoppesUtilPlayer;
import noppes.npcs.api.handler.data.IQuestObjective;
import noppes.npcs.controllers.*;
import noppes.npcs.controllers.data.*;

/** Protocol 3, native server catalogs and actions, bound to the opened wand instance. */
public final class DebugToolPacket implements IMessage {
    public static final int REFRESH = 0, ACCEPT = 1, ABANDON = 2, CLEAR = 3, RESTART = 4, FINISH = 5,
            PROGRESS = 6, REWARD = 7, DIALOGS = 8, CLOSE = 9;
    public static final int SET_POINTS = 1, SET_DEFAULT = 2, ADD_POINTS = 3, RESET_POINTS = 4,
            HOSTILE = 5, NEUTRAL = 6, FRIENDLY = 7;
    private static final SimpleNetworkWrapper CHANNEL = NetworkRegistry.INSTANCE.newSimpleChannel("cnpcplus_debug3");
    private static final Map<EntityPlayerMP, Session> sessions = new WeakHashMap<>();
    private static final class Session {
        final long id = System.nanoTime();
        final boolean quests;
        final EnumHand hand;
        final ItemStack wand;
        Session(EntityPlayerMP player, EnumHand hand, boolean quests) {
            this.hand = hand; this.quests = quests; wand = player.getHeldItem(hand);
        }
    }
    public boolean quests, open;
    public long session;
    public EnumHand hand;
    public NBTTagCompound data = new NBTTagCompound();
    private int action, id, points, objective;
    private String target = "";
    public DebugToolPacket() {}
    public static void init() {
        CHANNEL.registerMessage(Handler.class, DebugToolPacket.class, 0, Side.SERVER);
        CHANNEL.registerMessage(ClientHandler.class, DebugToolPacket.class, 1, Side.CLIENT);
    }
    public static void clearSessions() { sessions.clear(); }
    public static void send(boolean quests, int action, int id, int points, int objective, String target, long session, EnumHand hand) {
        DebugToolPacket packet = new DebugToolPacket();
        packet.quests = quests; packet.action = action; packet.id = id; packet.points = points;
        packet.objective = objective; packet.target = target; packet.session = session; packet.hand = hand;
        CHANNEL.sendToServer(packet);
    }
    public static boolean allowed(EntityPlayerMP player, EnumHand hand, boolean quests) {
        return player.getHeldItem(hand).getItem() == (quests ? DebugToolItem.QUEST_WAND : DebugToolItem.FACTION_WAND)
                && (!CustomNpcs.OpsOnly || player.getServer().getPlayerList().canSendCommands(player.getGameProfile()))
                && CustomNpcsPermissions.hasPermission(player, CustomNpcsPermissions.NPC_GUI)
                && CustomNpcsPermissions.hasPermission(player, quests ? CustomNpcsPermissions.GLOBAL_QUEST : CustomNpcsPermissions.GLOBAL_FACTION);
    }
    public static void open(EntityPlayerMP player, EnumHand hand, boolean quests) {
        if (!allowed(player, hand, quests)) { player.sendMessage(new TextComponentTranslation("availability.permission")); return; }
        Session session = new Session(player, hand, quests); sessions.put(player, session);
        reply(player, session, player, true, -1, "", "");
    }
    @Override public void toBytes(ByteBuf b) {
        b.writeBoolean(quests); b.writeByte(action); b.writeInt(id); b.writeInt(points); b.writeInt(objective);
        ByteBufUtils.writeUTF8String(b, target); b.writeLong(session); b.writeBoolean(hand == EnumHand.OFF_HAND);
        b.writeBoolean(open); ByteBufUtils.writeTag(b, data);
    }
    @Override public void fromBytes(ByteBuf b) {
        quests = b.readBoolean(); action = b.readUnsignedByte(); id = b.readInt(); points = b.readInt(); objective = b.readInt();
        target = ByteBufUtils.readUTF8String(b); session = b.readLong(); hand = b.readBoolean() ? EnumHand.OFF_HAND : EnumHand.MAIN_HAND;
        open = b.readBoolean(); data = ByteBufUtils.readTag(b);
    }
    public static final class Handler implements IMessageHandler<DebugToolPacket, IMessage> {
        @Override public IMessage onMessage(DebugToolPacket packet, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> packet.handle(player));
            return null;
        }
    }
    public static final class ClientHandler implements IMessageHandler<DebugToolPacket, IMessage> {
        @SideOnly(Side.CLIENT) @Override public IMessage onMessage(DebugToolPacket packet, MessageContext ctx) {
            net.minecraft.client.Minecraft.getMinecraft().addScheduledTask(() -> bin.cnpcplus.debug.client.DebugToolsClient.accept(packet));
            return null;
        }
    }
    private void handle(EntityPlayerMP sender) {
        Session current = sessions.get(sender);
        if (current == null || current.id != session || current.quests != quests || current.hand != hand) return;
        if (action == CLOSE) { sessions.remove(sender); return; }
        if (action < REFRESH || action > (quests ? DIALOGS : FRIENDLY) || !allowed(sender, hand, quests)
                || sender.getHeldItem(hand) != current.wand) return;
        if (quests && action == DIALOGS) {
            if (!CustomNpcsPermissions.hasPermission(sender, CustomNpcsPermissions.GLOBAL_DIALOG)) {
                sender.sendMessage(new TextComponentTranslation("availability.permission")); return;
            }
            NBTTagCompound snapshot = new NBTTagCompound(); snapshot.setBoolean("Dialogs", true);
            NBTTagList categories = new NBTTagList();
            for (DialogCategory category : DialogController.instance.categories.values()) {
                NBTTagCompound cat = entry(category.id, category.title); NBTTagList dialogs = new NBTTagList();
                for (Dialog dialog : category.dialogs.values()) {
                    NBTTagCompound item = entry(dialog.id, dialog.title);
                    item.setBoolean("Read", PlayerData.get(sender).dialogData.dialogsRead.contains(dialog.id));
                    dialogs.appendTag(item);
                    if (dialog.id == id) { NBTTagCompound detail = item.copy(); detail.setString("Text", dialog.text); snapshot.setTag("Detail", detail); }
                }
                cat.setTag("Dialogs", dialogs); categories.appendTag(cat);
            }
            snapshot.setTag("Entries", categories); deliver(sender, current, false, snapshot); return;
        }
        EntityPlayerMP selected = sender;
        if (!quests) {
            try { selected = sender.getServer().getPlayerList().getPlayerByUUID(UUID.fromString(target)); }
            catch (IllegalArgumentException invalid) { return; }
            if (selected == null) { sender.sendMessage(new TextComponentTranslation("cnpcplus.debug.playerOffline")); return; }
        }
        String result = "", error = "";
        if (action != REFRESH) {
            if (quests) {
                try { result = changeQuest(sender); }
                catch (noppes.npcs.api.CustomNPCsException failure) { result = "cnpcplus.debug.operationFailed"; error = failure.getMessage(); }
                PlayerData playerData = PlayerData.get(sender); playerData.updateClient = true; playerData.save(true);
            } else {
                Faction faction = FactionController.instance.getFaction(id);
                if (faction == null) { reply(sender, current, selected, false, id, "cnpcplus.debug.missing", ""); return; }
                if (action == SET_DEFAULT) {
                    faction.defaultPoints = points; FactionController.instance.saveFaction(faction);
                } else {
                    PlayerData playerData = PlayerData.get(selected); Map<Integer, Integer> values = playerData.factionData.factionData;
                    long value = points;
                    if (action == ADD_POINTS) value += values.getOrDefault(id, faction.defaultPoints);
                    else if (action == HOSTILE) value = (long)Math.min(faction.neutralPoints, faction.friendlyPoints) - 1;
                    else if (action == NEUTRAL) value = faction.neutralPoints;
                    else if (action == FRIENDLY) value = faction.friendlyPoints;
                    if (action == NEUTRAL && faction.neutralPoints >= faction.friendlyPoints || value < Integer.MIN_VALUE || value > Integer.MAX_VALUE) {
                        reply(sender, current, selected, false, id, "cnpcplus.debug.invalidRange", ""); return;
                    }
                    if (action == RESET_POINTS) values.remove(id); else values.put(id, (int)value);
                    playerData.save(true);
                }
                result = "cnpcplus.debug.saved";
            }
        }
        reply(sender, current, selected, false, id, result, error);
    }
    private String changeQuest(EntityPlayerMP player) {
        Quest quest = QuestController.instance.quests.get(id);
        if (quest == null) return "cnpcplus.debug.missing";
        PlayerQuestData quests = PlayerData.get(player).questData;
        switch (action) {
            case ACCEPT: PlayerQuestController.addActiveQuest(quest, player); break;
            case ABANDON: quests.activeQuests.remove(id); break;
            case CLEAR: quests.activeQuests.remove(id); quests.finishedQuests.remove(id); break;
            case RESTART:
                quests.activeQuests.remove(id); quests.finishedQuests.remove(id); PlayerQuestController.addActiveQuest(quest, player); break;
            case FINISH: PlayerQuestController.setQuestFinished(quest, player); break;
            case REWARD:
                if (!quests.activeQuests.containsKey(id)) return "cnpcplus.debug.notActive";
                NoppesUtilPlayer.questCompletion(player, id);
                return quests.activeQuests.containsKey(id) ? "cnpcplus.debug.notCompleted" : "cnpcplus.debug.rewardReceived";
            case PROGRESS:
                if (!quests.activeQuests.containsKey(id)) return "cnpcplus.debug.notActive";
                if (quest.questInterface instanceof noppes.npcs.quests.QuestItem && !(quest.questInterface instanceof QuestCraft)) return "cnpcplus.debug.inventoryProgress";
                if (quest.questInterface instanceof QuestExplore) return "cnpcplus.debug.readOnlyProgress";
                IQuestObjective[] goals = quest.questInterface.getObjectives(player);
                if (objective < 0 || objective >= goals.length || points < 0 || points > goals[objective].getMaxProgress()) return "cnpcplus.debug.invalidRange";
                goals[objective].setProgress(points); break;
            default: throw new IllegalStateException("Unknown quest action");
        }
        if ((action == ACCEPT || action == RESTART) && !quests.activeQuests.containsKey(id)) return "cnpcplus.debug.questRejected";
        return action == FINISH ? "cnpcplus.debug.finishedNoReward" : "cnpcplus.debug.saved";
    }
    private static NBTTagCompound entry(int id, String title) {
        NBTTagCompound tag = new NBTTagCompound(); tag.setInteger("Id", id); tag.setString("Title", title); return tag;
    }
    private static void reply(EntityPlayerMP sender, Session session, EntityPlayerMP target, boolean open, int selected, String result, String error) {
        NBTTagCompound data = new NBTTagCompound(); data.setString("Result", result); data.setString("Error", error);
        NBTTagList entries = new NBTTagList();
        if (session.quests) {
            PlayerQuestData questData = PlayerData.get(sender).questData;
            for (QuestCategory category : QuestController.instance.categories.values()) {
                NBTTagCompound cat = entry(category.id, category.title); NBTTagList tasks = new NBTTagList();
                for (Quest quest : category.quests.values()) {
                    NBTTagCompound task = entry(quest.id, quest.title);
                    task.setBoolean("Active", questData.activeQuests.containsKey(quest.id));
                    task.setBoolean("Finished", questData.finishedQuests.containsKey(quest.id));
                    task.setBoolean("Completed", questData.activeQuests.containsKey(quest.id) && quest.questInterface.isCompleted(sender));
                    tasks.appendTag(task);
                }
                cat.setTag("Quests", tasks); entries.appendTag(cat);
            }
            Quest quest = QuestController.instance.quests.get(selected);
            if (quest != null) {
                NBTTagCompound detail = entry(quest.id, quest.title); detail.setInteger("Type", quest.type); detail.setString("Completer", quest.completerNpc);
                detail.setBoolean("Editable", (!(quest.questInterface instanceof noppes.npcs.quests.QuestItem) || quest.questInterface instanceof QuestCraft)
                        && !(quest.questInterface instanceof QuestExplore));
                NBTTagList goals = new NBTTagList();
                if (questData.activeQuests.containsKey(selected)) {
                    IQuestObjective[] objectives = quest.questInterface.getObjectives(sender);
                    for (int i = 0; i < objectives.length; i++) {
                        IQuestObjective goal = objectives[i]; NBTTagCompound item = entry(i, "");
                        item.setString("Text", goal.getText()); item.setInteger("Progress", goal.getProgress()); item.setInteger("Max", goal.getMaxProgress()); goals.appendTag(item);
                    }
                }
                detail.setTag("Objectives", goals); data.setTag("Detail", detail);
            }
        } else {
            data.setString("Target", target.getUniqueID().toString()); NBTTagList players = new NBTTagList();
            for (EntityPlayerMP player : sender.getServer().getPlayerList().getPlayers()) {
                NBTTagCompound item = new NBTTagCompound(); item.setString("Id", player.getUniqueID().toString()); item.setString("Title", player.getName()); players.appendTag(item);
            }
            data.setTag("Players", players); Map<Integer, Integer> points = PlayerData.get(target).factionData.factionData;
            for (Faction faction : FactionController.instance.factions.values()) {
                NBTTagCompound item = entry(faction.id, faction.name);
                item.setInteger("Points", points.getOrDefault(faction.id, faction.defaultPoints)); item.setInteger("Default", faction.defaultPoints);
                item.setInteger("Neutral", faction.neutralPoints); item.setInteger("Friendly", faction.friendlyPoints);
                item.setBoolean("Inherited", !points.containsKey(faction.id)); entries.appendTag(item);
            }
        }
        data.setTag("Entries", entries); deliver(sender, session, open, data);
    }
    private static void deliver(EntityPlayerMP player, Session session, boolean open, NBTTagCompound data) {
        DebugToolPacket reply = new DebugToolPacket(); reply.quests = session.quests; reply.session = session.id;
        reply.hand = session.hand; reply.open = open; reply.data = data; CHANNEL.sendTo(reply, player);
    }
}
