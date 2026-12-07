package top.cnpcplus.debug;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import noppes.npcs.CustomNpcs;
import noppes.npcs.CustomNpcsPermissions;
import noppes.npcs.controllers.FactionController;
import noppes.npcs.controllers.PlayerQuestController;
import noppes.npcs.controllers.QuestController;
import noppes.npcs.controllers.data.PlayerData;
import top.cnpcplus.questtrigger.ModRegistry;

/** Only IDs/points cross C2S; catalogs and all changes are resolved on the server thread. */
public record DebugToolPacket(boolean quests, int action, int id, int points, int objective, String target,
                              long session, InteractionHand hand) implements CustomPacketPayload {
    public static final int REFRESH = 0, ACCEPT = 1, ABANDON = 2, CLEAR = 3, RESTART = 4, FINISH = 5, PROGRESS = 6,
            REWARD = 7, DIALOGS = 8;
    public static final int SET_POINTS = 1, SET_DEFAULT = 2, ADD_POINTS = 3, RESET_POINTS = 4, HOSTILE = 5, NEUTRAL = 6, FRIENDLY = 7;
    // Distinct versioned IDs keep the new snapshot layout separate from earlier peers.
    public static final Type<DebugToolPacket> TYPE = new Type<>(ResourceLocation.parse("cnpcplus:debug_tools_v3"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DebugToolPacket> STREAM_CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeBoolean(p.quests); b.writeByte(p.action); b.writeInt(p.id); b.writeInt(p.points); b.writeInt(p.objective);
                b.writeUtf(p.target, 36); b.writeLong(p.session); b.writeEnum(p.hand);
            }, b -> new DebugToolPacket(b.readBoolean(), b.readUnsignedByte(), b.readInt(), b.readInt(), b.readInt(),
                    b.readUtf(36), b.readLong(), b.readEnum(InteractionHand.class)));
    @Override public Type<DebugToolPacket> type() { return TYPE; }

    public static void send(boolean quests, int action, int id, int points, int objective, String target, long session, InteractionHand hand) {
        PacketDistributor.sendToServer(new DebugToolPacket(quests, action, id, points, objective, target, session, hand));
    }

    public static boolean allowed(ServerPlayer player, InteractionHand hand, boolean quests) {
        return player.getItemInHand(hand).is((quests ? ModRegistry.QUEST_WAND : ModRegistry.FACTION_WAND).get())
                && (!CustomNpcs.OpsOnly || player.server.getPlayerList().isOp(player.getGameProfile()))
                && CustomNpcsPermissions.hasPermission(player, CustomNpcsPermissions.NPC_GUI)
                && CustomNpcsPermissions.hasPermission(player, quests ? CustomNpcsPermissions.GLOBAL_QUEST : CustomNpcsPermissions.GLOBAL_FACTION);
    }

    public static void open(ServerPlayer player, InteractionHand hand, boolean quests) {
        if (!allowed(player, hand, quests)) {
            player.sendSystemMessage(Component.translatable("availability.permission"));
            return;
        }
        if (NetworkRegistry.hasChannel(player.connection, Snapshot.TYPE.id()))
            reply(player, quests, player, System.nanoTime(), hand, true, -1, "", "");
    }

    public static void handle(DebugToolPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) packet.handle(player);
        });
    }

    private void handle(ServerPlayer sender) {
        if (action < 0 || action > (quests ? DIALOGS : FRIENDLY) || !allowed(sender, hand, quests)) return;
        if (quests && action == DIALOGS) {
            if (!CustomNpcsPermissions.hasPermission(sender, CustomNpcsPermissions.GLOBAL_DIALOG)) return;
            CompoundTag snapshot = new CompoundTag();
            snapshot.putBoolean("Dialogs", true);
            ListTag categories = new ListTag();
            var read = PlayerData.get(sender).dialogData.dialogsRead;
            for (var category : noppes.npcs.controllers.DialogController.instance.categories.values()) {
                CompoundTag cat = new CompoundTag();
                cat.putInt("Id", category.id); cat.putString("Title", category.title);
                ListTag dialogs = new ListTag();
                for (var dialog : category.dialogs.values()) {
                    CompoundTag item = new CompoundTag();
                    item.putInt("Id", dialog.id); item.putString("Title", dialog.title);
                    item.putBoolean("Read", read.contains(dialog.id)); dialogs.add(item);
                    if (dialog.id == id) {
                        CompoundTag detail = item.copy(); detail.putString("Text", dialog.text);
                        snapshot.put("Detail", detail);
                    }
                }
                cat.put("Dialogs", dialogs); categories.add(cat);
            }
            snapshot.put("Entries", categories);
            PacketDistributor.sendToPlayer(sender, new Snapshot(true, session, hand, false, snapshot));
            return;
        }
        ServerPlayer selected = sender;
        if (!quests) {
            try { selected = sender.server.getPlayerList().getPlayer(UUID.fromString(target)); }
            catch (IllegalArgumentException e) { return; }
            // A disconnected target is never silently replaced with the operator.
            if (selected == null) {
                sender.sendSystemMessage(Component.translatable("cnpcplus.debug.playerOffline"));
                return;
            }
        }
        String result = "", error = "";
        if (action != REFRESH) {
            if (quests) {
                try { result = changeQuest(sender); }
                catch (noppes.npcs.api.CustomNPCsException failure) {
                    result = "cnpcplus.debug.operationFailed"; error = failure.getMessage();
                }
                var data = PlayerData.get(sender); data.updateClient = true; data.save(true);
            } else {
                var faction = FactionController.instance.getFaction(id);
                if (faction == null) { reply(sender, false, selected, session, hand, false, id, "cnpcplus.debug.missing", ""); return; }
                if (action == SET_DEFAULT) {
                    faction.defaultPoints = points;
                    FactionController.instance.saveFaction(faction);
                } else {
                    var data = PlayerData.get(selected);
                    var values = data.factionData.factionData;
                    long value = switch (action) {
                        case ADD_POINTS -> (long)values.getOrDefault(id, faction.defaultPoints) + points;
                        case HOSTILE -> (long)Math.min(faction.neutralPoints, faction.friendlyPoints) - 1;
                        case NEUTRAL -> faction.neutralPoints;
                        case FRIENDLY -> faction.friendlyPoints;
                        default -> points;
                    };
                    if (action == NEUTRAL && faction.neutralPoints >= faction.friendlyPoints || value < Integer.MIN_VALUE || value > Integer.MAX_VALUE) {
                        reply(sender, false, selected, session, hand, false, id, "cnpcplus.debug.invalidRange", ""); return;
                    }
                    if (action == RESET_POINTS) values.remove(id);
                    else values.put(id, (int)value);
                    data.save(true);
                }
                result = "cnpcplus.debug.saved";
            }
        }
        reply(sender, quests, selected, session, hand, false, id, result, error);
    }

    private String changeQuest(ServerPlayer player) {
        var quest = QuestController.instance.quests.get(id);
        if (quest == null) return "cnpcplus.debug.missing";
        var data = PlayerData.get(player).questData;
        switch (action) {
            case ACCEPT -> PlayerQuestController.addActiveQuest(quest, player);
            case ABANDON -> data.activeQuests.remove(id);
            case CLEAR -> { data.activeQuests.remove(id); data.finishedQuests.remove(id); }
            case RESTART -> {
                data.activeQuests.remove(id); data.finishedQuests.remove(id);
                PlayerQuestController.addActiveQuest(quest, player);
            }
            case FINISH -> PlayerQuestController.setQuestFinished(quest, player);
            case REWARD -> {
                if (!data.activeQuests.containsKey(id)) return "cnpcplus.debug.notActive";
                var packet = new noppes.npcs.packets.server.SPacketQuestCompletionCheck(id);
                packet.player = player;
                ((top.cnpcplus.mixin.QuestCompletionAccess)packet).cnpcplus$complete();
                return data.activeQuests.containsKey(id) ? "cnpcplus.debug.notCompleted" : "cnpcplus.debug.rewardReceived";
            }
            case PROGRESS -> {
                if (!data.activeQuests.containsKey(id)) return "cnpcplus.debug.notActive";
                if (quest.questInterface instanceof noppes.npcs.quests.QuestItem
                        && !(quest.questInterface instanceof top.cnpcplus.quest.QuestCraft)) return "cnpcplus.debug.inventoryProgress";
                if (quest.questInterface instanceof top.cnpcplus.quest.QuestExplore) return "cnpcplus.debug.readOnlyProgress";
                var goals = quest.questInterface.getObjectives(player);
                if (objective < 0 || objective >= goals.length || points < 0 || points > goals[objective].getMaxProgress()) return "cnpcplus.debug.invalidRange";
                goals[objective].setProgress(points);
            }
            default -> throw new IllegalStateException("Unknown quest action");
        }
        if ((action == ACCEPT || action == RESTART) && !data.activeQuests.containsKey(id)) return "cnpcplus.debug.questRejected";
        return action == FINISH ? "cnpcplus.debug.finishedNoReward" : "cnpcplus.debug.saved";
    }

    private static void reply(ServerPlayer sender, boolean quests, ServerPlayer target, long session, InteractionHand hand, boolean open,
                              int selected, String result, String error) {
        CompoundTag data = new CompoundTag();
        data.putString("Result", result); data.putString("Error", error);
        ListTag entries = new ListTag();
        if (quests) {
            var questData = PlayerData.get(sender).questData;
            var active = questData.activeQuests;
            for (var category : QuestController.instance.categories.values()) {
                CompoundTag cat = new CompoundTag();
                cat.putInt("Id", category.id); cat.putString("Title", category.title);
                ListTag tasks = new ListTag();
                for (var quest : category.quests.values()) {
                    CompoundTag task = new CompoundTag();
                    task.putInt("Id", quest.id); task.putString("Title", quest.title);
                    task.putBoolean("Active", active.containsKey(quest.id));
                    task.putBoolean("Finished", questData.finishedQuests.containsKey(quest.id));
                    task.putBoolean("Completed", active.containsKey(quest.id) && active.get(quest.id).isCompleted);
                    tasks.add(task);
                }
                cat.put("Quests", tasks); entries.add(cat);
            }
            var quest = QuestController.instance.quests.get(selected);
            if (quest != null) {
                CompoundTag detail = new CompoundTag(); detail.putInt("Id", quest.id);
                detail.putInt("Type", quest.type); detail.putString("Completer", quest.completerNpc);
                detail.putBoolean("Editable", (!(quest.questInterface instanceof noppes.npcs.quests.QuestItem)
                        || quest.questInterface instanceof top.cnpcplus.quest.QuestCraft)
                        && !(quest.questInterface instanceof top.cnpcplus.quest.QuestExplore));
                ListTag goals = new ListTag();
                if (active.containsKey(selected)) {
                    var objectives = quest.questInterface.getObjectives(sender);
                    for (int i = 0; i < objectives.length; i++) {
                        var goal = objectives[i]; CompoundTag entry = new CompoundTag();
                        entry.putInt("Id", i); entry.putString("Text", goal.getText());
                        entry.putInt("Progress", goal.getProgress()); entry.putInt("Max", goal.getMaxProgress()); goals.add(entry);
                    }
                }
                detail.put("Objectives", goals); data.put("Detail", detail);
            }
        } else {
            data.putString("Target", target.getUUID().toString());
            ListTag players = new ListTag();
            for (ServerPlayer player : sender.server.getPlayerList().getPlayers()) {
                CompoundTag entry = new CompoundTag();
                entry.putString("Id", player.getUUID().toString()); entry.putString("Title", player.getGameProfile().getName());
                players.add(entry);
            }
            data.put("Players", players);
            var points = PlayerData.get(target).factionData.factionData;
            for (var faction : FactionController.instance.factions.values()) {
                CompoundTag entry = new CompoundTag();
                entry.putInt("Id", faction.id); entry.putString("Title", faction.name);
                entry.putInt("Points", points.getOrDefault(faction.id, faction.defaultPoints));
                entry.putInt("Default", faction.defaultPoints);
                entry.putInt("Neutral", faction.neutralPoints); entry.putInt("Friendly", faction.friendlyPoints);
                entry.putBoolean("Inherited", !points.containsKey(faction.id));
                entries.add(entry);
            }
        }
        data.put("Entries", entries);
        PacketDistributor.sendToPlayer(sender, new Snapshot(quests, session, hand, open, data));
    }

    public record Snapshot(boolean quests, long session, InteractionHand hand, boolean open, CompoundTag data) implements CustomPacketPayload {
        public static final Type<Snapshot> TYPE = new Type<>(ResourceLocation.parse("cnpcplus:debug_tools_snapshot_v3"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Snapshot> STREAM_CODEC = StreamCodec.of(
                (b, p) -> { b.writeBoolean(p.quests); b.writeLong(p.session); b.writeEnum(p.hand); b.writeBoolean(p.open); b.writeNbt(p.data); },
                b -> new Snapshot(b.readBoolean(), b.readLong(), b.readEnum(InteractionHand.class), b.readBoolean(), b.readNbt()));
        @Override public Type<Snapshot> type() { return TYPE; }
        public static void handle(Snapshot packet, IPayloadContext context) {
            context.enqueueWork(() -> top.cnpcplus.debug.client.DebugToolsClient.accept(packet));
        }
    }
}
