package top.cnpcplus.mixin;

import net.minecraft.server.level.ServerLevel;
import noppes.npcs.CustomItems;
import noppes.npcs.CustomNpcs;
import noppes.npcs.controllers.VisibilityController;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.entity.data.DataDisplay;
import noppes.npcs.util.ValueUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

/** Synchronize script visibility changes, including restoring a client-removed NPC. */
@Mixin(value = DataDisplay.class, remap = false)
public class MixinDataDisplayVisibilitySync {

    @Shadow(remap = false)
    private int visible;

    @Shadow(remap = false)
    EntityNPCInterface npc;

    /**
     * @author cnpcplus
     * @reason synchronize changed visibility without losing the final show notification
     */
    @Overwrite
    public void setVisible(int type) {
        int corrected = ValueUtil.CorrectInt(type, 0, 2);
        if (corrected != this.visible) {
            this.visible = corrected;
            this.npc.updateClient = true;
            if (this.npc.level() instanceof ServerLevel level
                    && level.getEntity(this.npc.getId()) == this.npc) {
                VisibilityController.instance.trackNpc(this.npc);
                if (CustomNpcs.EnableInvisibleNpcs && CustomNpcs.InvisibilityAlgorithm == 1) {
                    double range = this.npc.getType().clientTrackingRange() * 16.0;
                    for (var player : level.getChunkSource().chunkMap.getPlayers(this.npc.chunkPosition(), false)) {
                        if (player.distanceToSqr(this.npc) > range * range) continue;
                        // GBPort's checkIsVisible is gated on algorithm 0, while these
                        // entity methods use algorithm 1. Apply its native predicate here.
                        if (!this.npc.display.isVisibleTo(player) && !player.isSpectator()
                                && player.getMainHandItem().getItem() != CustomItems.wand) {
                            this.npc.setInvisible(player);
                        } else {
                            this.npc.setVisible(player);
                        }
                    }
                }
            }
        }
    }

    /**
     * @author cnpcplus
     * @reason sync visibility to client
     */
    @Overwrite
    public int getVisible() {
        return this.visible;
    }
}
