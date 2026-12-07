package top.cnpcplus.mixin;

import net.minecraft.nbt.CompoundTag;
import noppes.npcs.packets.client.PacketGuiData;
import noppes.npcs.packets.server.SPacketScriptGet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = SPacketScriptGet.class, remap = false)
public abstract class MixinScriptGetType {
    @Shadow private int type;

    @Redirect(method = "handle", at = @At(value = "NEW", target = "noppes/npcs/packets/client/PacketGuiData"), require = 1)
    private PacketGuiData cnpcplus$identifyScriptReply(CompoundTag data) {
        data.putInt("CNPCPlusScriptType", type);
        return new PacketGuiData(data);
    }
}
