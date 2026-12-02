package top.cnpcplus.transport;

import java.util.UUID;
import noppes.npcs.controllers.data.TransportLocation;

/** Legacy metadata retained for NBT compatibility; it no longer changes native bindings. */
public final class TransportOwnership {
    public static final String KEY = "CNPCPlusTransportOwner";
    private TransportOwnership() {}

    public static UUID owner(TransportLocation location) {
        return location instanceof TransportVisualMeta meta ? meta.cnpcplus$getOwner() : null;
    }

    public static boolean owns(UUID owner, UUID npc) {
        return owner != null && owner.equals(npc);
    }

}
