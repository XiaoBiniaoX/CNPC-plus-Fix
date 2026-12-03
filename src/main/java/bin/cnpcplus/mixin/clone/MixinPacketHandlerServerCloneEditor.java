package bin.cnpcplus.mixin.clone;

import bin.cnpcplus.clone.CloneEditorNetwork;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import noppes.npcs.PacketHandlerServer;
import noppes.npcs.constants.EnumPacketServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = PacketHandlerServer.class, remap = false)
public abstract class MixinPacketHandlerServerCloneEditor {
    @Inject(method = "lambda$onServerPacket$0", at = @At("HEAD"), require = 1)
    private void cnpcplus$beginEditorPacket(ByteBuf buffer, EntityPlayerMP player, CallbackInfo ci) {
        CloneEditorNetwork.enterNativePacket(player);
    }
    @Inject(method = "lambda$onServerPacket$0", at = @At("RETURN"), require = 1)
    private void cnpcplus$endEditorPacket(ByteBuf buffer, EntityPlayerMP player, CallbackInfo ci) {
        CloneEditorNetwork.leaveNativePacket();
    }
    @Inject(method = "allowItem", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$allowDetachedEditor(ItemStack stack, EnumPacketServer type,
                                                CallbackInfoReturnable<Boolean> cir) {
        if (CloneEditorNetwork.allowNativeTool(type)) cir.setReturnValue(true);
    }
}
