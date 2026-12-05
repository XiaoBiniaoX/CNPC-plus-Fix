package top.cnpcplus.debug;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;
import noppes.npcs.CustomNpcs;
import noppes.npcs.CustomNpcsPermissions;
import noppes.npcs.controllers.FactionController;
import noppes.npcs.controllers.PlayerQuestController;
import noppes.npcs.controllers.QuestController;
import noppes.npcs.controllers.data.PlayerData;
import top.cnpcplus.questtrigger.ModRegistry;

/** Only IDs/points cross C2S; catalogs and all changes are resolved on the server thread. */
public record DebugToolPacket(boolean quests, int action, int id, int points, int objective, String target,
                              long session, InteractionHand hand) {
    public static final int REFRESH = 0, ACCEPT = 1, ABANDON = 2, CLEAR = 3, RESTART = 4, FINISH = 5, PROGRESS = 6,
            REWARD = 7, DIALOGS = 8;
    public static final int SET_POINTS = 1, SET_DEFAULT = 2, ADD_POINTS = 3, RESET_POINTS = 4, HOSTILE = 5, NEUTRAL = 6, FRIENDLY = 7;
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation("cnpcplus", "debug_tools"), () -> "3", "3"::equals, "3"::equals);

    public static void init() {
        CHANNEL.registerMessage(0, DebugToolPacket.class, DebugToolPacket::encode, DebugToolPacket::decode,
                DebugToolPacket::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1, Snapshot.class, Snapshot::encode, Snapshot::decode,
                Snapshot::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public static void send(boolean quests, int action, int id, int points, int objective, String target, long session, InteractionHand hand) {
        CHANNEL.sendToServer(new DebugToolPacket(quests, action, id, points, objective, target, session, hand));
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
        reply(player, quests, player, System.nanoTime(), hand, true, -1, "", "");
    }

    private void encode(FriendlyByteBuf b) {
        b.writeBoolean(quests); b.writeByte(action); b.writeInt(id); b.writeInt(points); b.writeInt(objective);
        b.writeUtf(target, 36); b.writeLong(session); b.writeEnum(hand);
    }
    private static DebugToolPacket decode(FriendlyByteBuf b) {
        return new DebugToolPacket(b.readBoolean(), b.readUnsignedByte(), b.readInt(), b.readInt(), b.readInt(), b.readUtf(36), b.readLong(), b.readEnum(InteractionHand.class));
    }
    private void handle(Supplier<NetworkEvent.Context> ctx) {
        var context = ctx.get();
        context.enqueueWork(() -> {
            ServerPlayer sender = context.getSender();
            if (sender == null || action < 0 || action > (quests ? DIALOGS : FRIENDLY) || !allowed(sender, hand, quests)) return;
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
                CHANNEL.send(PacketDistributor.PLAYER.with(() -> sender), new Snapshot(true, session, hand, false, snapshot));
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
                        else values.put(id, (int)value); // Native /noppes faction set semantics.
                        data.save(true);
                    }
                    result = "cnpcplus.debug.saved";
                }
            }
            reply(sender, quests, selected, session, hand, false, id, result, error);
        });
        context.setPacketHandled(true);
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
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> sender), new Snapshot(quests, session, hand, open, data));
    }

    public record Snapshot(boolean quests, long session, InteractionHand hand, boolean open, CompoundTag data) {
        private void encode(FriendlyByteBuf b) { b.writeBoolean(quests); b.writeLong(session); b.writeEnum(hand); b.writeBoolean(open); b.writeNbt(data); }
        private static Snapshot decode(FriendlyByteBuf b) { return new Snapshot(b.readBoolean(), b.readLong(), b.readEnum(InteractionHand.class), b.readBoolean(), b.readNbt()); }
        private void handle(Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> top.cnpcplus.debug.client.DebugToolsClient.accept(this)));
            ctx.get().setPacketHandled(true);
        }
    }
}
