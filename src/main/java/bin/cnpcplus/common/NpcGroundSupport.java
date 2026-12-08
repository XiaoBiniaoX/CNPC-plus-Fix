package bin.cnpcplus.common;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import noppes.npcs.entity.EntityNPCInterface;

/** Actual block collision parts used by the NPC spawn and respawn ground probes. */
public final class NpcGroundSupport {
    private NpcGroundSupport() {}

    public static AxisAlignedBB highestCollisionBox(IBlockState state, EntityNPCInterface npc, BlockPos pos) {
        List<AxisAlignedBB> boxes = new ArrayList<>();
        // Fences expose their 1.5-block collision height only through this collection.
        state.addCollisionBoxToList(npc.world, pos, new AxisAlignedBB(pos).expand(0, 1, 0), boxes, npc, false);
        AxisAlignedBB highest = null;
        for (AxisAlignedBB box : boxes) {
            if (highest == null || box.maxY > highest.maxY) highest = box;
        }
        return highest;
    }
}
