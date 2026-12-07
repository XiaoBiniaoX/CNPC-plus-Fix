package bin.cnpcplus.playerdata;

import net.minecraft.world.entity.player.Player;

/** Updates the owner of cached player scripts when respawn replaces the entity. */
public interface PlayerScriptOwnerAccess {
    void cnpcplus$setPlayer(Player player);
}
