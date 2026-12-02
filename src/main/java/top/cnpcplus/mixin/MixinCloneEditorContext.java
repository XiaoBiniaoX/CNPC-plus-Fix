package top.cnpcplus.mixin;

import net.minecraft.world.entity.player.Player;
import noppes.npcs.NoppesUtilServer;
import noppes.npcs.entity.EntityNPCInterface;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpcplus.clone.CloneEditorPacket;

@Mixin(value = NoppesUtilServer.class, remap = false)
public abstract class MixinCloneEditorContext {
    @Inject(method = "setEditingNpc", at = @At("HEAD"), cancellable = true, require = 1)
    private static void cnpcplus$detachedContext(Player player, EntityNPCInterface npc, CallbackInfo ci) {
        if (CloneEditorPacket.retainEditing(player, npc)) ci.cancel();
    }
}
