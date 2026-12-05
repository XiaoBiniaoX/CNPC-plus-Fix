package bin.cnpcplus.mixin.visibility;

import bin.cnpcplus.data.NpcVisibility;
import net.minecraft.nbt.NBTTagCompound;
import noppes.npcs.entity.data.DataDisplay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = DataDisplay.class, remap = false)
public class MixinDataDisplayVisibility {
    @Inject(method = "readToNBT", at = @At("RETURN"), require = 1)
    private void cnpcplus$readVisibility(NBTTagCompound tag, CallbackInfo ci) {
        NpcVisibility.read((DataDisplay) (Object) this, tag);
    }

    @Inject(method = "writeToNBT", at = @At("RETURN"), require = 1)
    private void cnpcplus$writeVisibility(NBTTagCompound tag, CallbackInfoReturnable<NBTTagCompound> cir) {
        NpcVisibility.write((DataDisplay) (Object) this, cir.getReturnValue());
    }
}
