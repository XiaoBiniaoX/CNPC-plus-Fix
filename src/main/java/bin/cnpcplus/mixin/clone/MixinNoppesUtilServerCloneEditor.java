package bin.cnpcplus.mixin.clone;

import bin.cnpcplus.clone.CloneEditorNetwork;
import net.minecraft.entity.player.EntityPlayer;
import noppes.npcs.constants.EnumGuiType;
import noppes.npcs.NoppesUtilServer;
import noppes.npcs.entity.EntityNPCInterface;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = NoppesUtilServer.class, remap = false)
public abstract class MixinNoppesUtilServerCloneEditor {
    @Inject(method = "setEditingNpc", at = @At("HEAD"), cancellable = true, require = 1)
    private static void cnpcplus$retainDetached(EntityPlayer player, EntityNPCInterface npc, CallbackInfo ci) {
        if (npc != null && CloneEditorNetwork.retainEditing(player, npc)) ci.cancel();
    }

    @Inject(method = "sendOpenGui(Lnet/minecraft/entity/player/EntityPlayer;Lnoppes/npcs/constants/EnumGuiType;Lnoppes/npcs/entity/EntityNPCInterface;III)V",
            at = @At("HEAD"), cancellable = true, require = 1)
    private static void cnpcplus$openDetached(EntityPlayer player, EnumGuiType gui, EntityNPCInterface npc,
                                               int x, int y, int z, CallbackInfo ci) {
        if (player instanceof net.minecraft.entity.player.EntityPlayerMP
                && CloneEditorNetwork.openPage((net.minecraft.entity.player.EntityPlayerMP) player, npc, gui, x, y, z)) ci.cancel();
    }
}
