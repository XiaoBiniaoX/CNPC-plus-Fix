package bin.cnpcplus.bard;

import net.minecraft.entity.player.EntityPlayer;
import noppes.npcs.roles.JobBard;

/** Shared stop-distance check for loaded bards and the client-wide loop keeper. */
public final class BardRangeGuard {

    private BardRangeGuard() {
    }

    public static boolean outsideStopRange(JobBard bard, EntityPlayer player) {
        if (bard == null || !bard.hasOffRange || player == null) return false;
        return !bard.npc.world.getEntitiesWithinAABB(EntityPlayer.class,
                bard.npc.getEntityBoundingBox().grow(bard.maxRange, bard.maxRange / 2, bard.maxRange))
                .contains(player);
    }
}
