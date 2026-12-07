package bin.cnpcplus.mixin.script;

import net.minecraft.nbt.NBTTagCompound;
import noppes.npcs.PacketHandlerServer;
import noppes.npcs.controllers.data.ForgeScriptData;
import noppes.npcs.controllers.data.PlayerScriptData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** 1.12.2 has distinct ScriptPlayerGet/ScriptForgeGet packets, not a numeric type. */
@Mixin(value = PacketHandlerServer.class, remap = false)
public abstract class MixinScriptGetType {
    @Redirect(method = "handlePacket", at = @At(value = "INVOKE", target = "Lnoppes/npcs/controllers/data/PlayerScriptData;writeToNBT(Lnet/minecraft/nbt/NBTTagCompound;)Lnet/minecraft/nbt/NBTTagCompound;"), require = 1)
    private NBTTagCompound cnpcplus$playersSnapshot(PlayerScriptData scripts, NBTTagCompound data) {
        scripts.writeToNBT(data);
        data.setString("CNPCPlusScriptType", "Players");
        return data;
    }

    @Redirect(method = "handlePacket", at = @At(value = "INVOKE", target = "Lnoppes/npcs/controllers/data/ForgeScriptData;writeToNBT(Lnet/minecraft/nbt/NBTTagCompound;)Lnet/minecraft/nbt/NBTTagCompound;"), require = 1)
    private NBTTagCompound cnpcplus$forgeSnapshot(ForgeScriptData scripts, NBTTagCompound data) {
        scripts.writeToNBT(data);
        data.setString("CNPCPlusScriptType", "Forge");
        return data;
    }
}
