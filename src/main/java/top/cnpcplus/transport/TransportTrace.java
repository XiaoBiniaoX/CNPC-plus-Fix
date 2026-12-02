package top.cnpcplus.transport;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import noppes.npcs.controllers.data.PlayerData;
import noppes.npcs.controllers.data.TransportLocation;
import noppes.npcs.entity.EntityNPCInterface;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Temporary diagnostics; enabled only in jars carrying the trace marker resource. */
@Mod.EventBusSubscriber(modid = "cnpcplus")
public final class TransportTrace {
    public static final boolean ENABLED = TransportTrace.class.getResource("/META-INF/cnpcplus-transport-trace.txt") != null;
    private static final Logger LOG = LoggerFactory.getLogger("cnpcplus.transport.trace");
    private static final Map<UUID, Trace> PENDING = new HashMap<>();
    private static long sequence;

    private record Trace(long id, int tick, int targetId, Vec3 saved, ResourceKey<Level> dimension) {}

    private TransportTrace() {}

    public static void banner() {
        if (ENABLED) log("stage=BUILD format=1 version=" + TransportTrace.class.getPackage().getImplementationVersion()
                + " jar=" + TransportTrace.class.getProtectionDomain().getCodeSource().getLocation());
    }

    public static void log(String message) {
        LOG.info("[CNPCPLUS_TRANSPORT_TRACE] {}", message);
    }

    public static String state(Player player) {
        var vehicle = player.getVehicle();
        return " player=" + player.getGameProfile().getName() + " uuid=" + player.getUUID()
                + " entity=" + player.getId() + " object=" + Integer.toHexString(System.identityHashCode(player))
                + " dim=" + player.level().dimension().location() + " xyz=" + player.position()
                + " alive=" + player.isAlive() + " health=" + player.getHealth() + " deathTime=" + player.deathTime
                + " pose=" + player.getPose() + " aabb=" + player.getBoundingBox()
                + " velocity=" + player.getDeltaMovement() + " onGround=" + player.onGround()
                + " noPhysics=" + player.noPhysics + " noGravity=" + player.isNoGravity()
                + " vehicle=" + (vehicle == null ? "none" : vehicle.getType() + "/" + vehicle.getUUID() + "/" + vehicle.position());
    }

    public static void begin(ServerPlayer player, String path, String name, EntityNPCInterface npc,
                             TransportLocation source, TransportLocation target) {
        if (!ENABLED) return;
        var trace = new Trace(++sequence, player.server.getTickCount(), target == null ? -1 : target.id,
                target == null ? null : Vec3.atLowerCornerOf(target.pos), target == null ? null : target.dimension);
        PENDING.put(player.getUUID(), trace);
        log("side=SERVER trace=" + trace.id + " stage=REQUEST path=" + path + " requestedName=" + name
                + " sourceId=" + (source == null ? -1 : source.id)
                + " npc=" + npc.getUUID() + " npcXYZ=" + npc.position()
                + " targetId=" + trace.targetId + " resolvedName=" + (target == null ? "missing" : target.name)
                + " savedXYZ=" + trace.saved + " savedDim=" + (trace.dimension == null ? "missing" : trace.dimension.location())
                + " unlocked=" + (target != null && PlayerData.get(player).transportData.transports.contains(target.id))
                + " default=" + (target != null && target.isDefault())
                + " respawnDim=" + player.getRespawnDimension().location() + " respawnPos=" + player.getRespawnPosition()
                + state(player));
    }

    public static void teleport(ServerPlayer player, String stage, double x, double y, double z, ResourceKey<Level> dimension) {
        if (!ENABLED) return;
        var trace = PENDING.get(player.getUUID());
        if (trace != null) log("side=SERVER trace=" + trace.id + " stage=" + stage
                + " passedXYZ=" + new Vec3(x, y, z) + " passedDim=" + dimension.location() + result(player, trace));
    }

    private static String result(ServerPlayer player, Trace trace) {
        return " targetId=" + trace.targetId + " savedXYZ=" + trace.saved
                + " dimensionMatches=" + (trace.dimension == player.level().dimension())
                + " deltaToSaved=" + (trace.saved == null ? "missing" : player.position().subtract(trace.saved))
                + state(player);
    }

    public static void saved(ServerPlayer player, CompoundTag input, TransportLocation location) {
        if (ENABLED && location != null) log("side=SERVER stage=SAVE targetId=" + location.id + " name=" + location.name
                + " inputXYZ=" + new Vec3(input.getDouble("PosX"), input.getDouble("PosY"), input.getDouble("PosZ"))
                + " savedXYZ=" + location.pos + " savedDim=" + location.dimension.location() + state(player));
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent event) {
        if (!ENABLED || event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        var trace = PENDING.get(player.getUUID());
        if (trace == null) return;
        int age = player.server.getTickCount() - trace.tick;
        if (age == 1 || age == 20 || age == 60 || age == 100)
            log("side=SERVER trace=" + trace.id + " stage=TICK+" + age + result(player, trace));
        if (age >= 100) PENDING.remove(player.getUUID());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void death(LivingDeathEvent event) {
        if (ENABLED && event.getEntity() instanceof ServerPlayer player)
            log("side=SERVER stage=DEATH canceled=" + event.isCanceled() + " cause=" + event.getSource().getMsgId() + state(player));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void clone(PlayerEvent.Clone event) {
        if (ENABLED && event.getEntity() instanceof ServerPlayer)
            log("side=SERVER stage=CLONE wasDeath=" + event.isWasDeath() + " old={" + state(event.getOriginal())
                    + "} new={" + state(event.getEntity()) + "}");
    }

    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (ENABLED && event.getEntity() instanceof ServerPlayer player)
            log("side=SERVER stage=RESPAWN endConquered=" + event.isEndConquered() + state(player));
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) { PENDING.remove(event.getEntity().getUUID()); }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) { PENDING.clear(); }
}
