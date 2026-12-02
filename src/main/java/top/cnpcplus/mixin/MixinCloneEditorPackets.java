package top.cnpcplus.mixin;

import net.minecraft.world.item.ItemStack;
import noppes.npcs.packets.PacketServerBasic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import top.cnpcplus.clone.CloneEditorPacket;

@Mixin(value = PacketServerBasic.class, remap = false)
public abstract class MixinCloneEditorPackets {
    @Redirect(method = "lambda$handle$0", at = @At(value = "INVOKE",
            target = "Lnoppes/npcs/packets/PacketServerBasic;toolAllowed(Lnet/minecraft/world/item/ItemStack;)Z"), require = 1)
    private static boolean cnpcplus$backupTool(PacketServerBasic packet, ItemStack tool) {
        return CloneEditorPacket.toolAllowed(packet, tool);
    }
}
