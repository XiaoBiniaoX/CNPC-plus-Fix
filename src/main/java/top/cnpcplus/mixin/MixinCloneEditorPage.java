package top.cnpcplus.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import noppes.npcs.constants.EnumGuiType;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.packets.server.SPacketGuiOpen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.cnpcplus.clone.CloneEditorPacket;

@Mixin(value = SPacketGuiOpen.class, remap = false)
public abstract class MixinCloneEditorPage {
    @Inject(method = "sendOpenGui", at = @At("HEAD"), cancellable = true, require = 1)
    private static void cnpcplus$sessionPage(Player player, EnumGuiType type, EntityNPCInterface npc, BlockPos pos, CallbackInfo ci) {
        if (CloneEditorPacket.openPage(player, npc, type, pos)) ci.cancel();
    }
}
