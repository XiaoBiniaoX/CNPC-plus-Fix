package top.cnpcplus.mixin;

import net.minecraft.nbt.CompoundTag;
import noppes.npcs.items.ItemSoulstoneFilled;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Each spawn owns its NBT instead of retaining the soulstone's mutable template. */
@Mixin(value = ItemSoulstoneFilled.class, remap = false)
public abstract class MixinItemSoulstoneFilledStoredData {
    @Redirect(method = "Spawn", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/nbt/CompoundTag;getCompound(Ljava/lang/String;)Lnet/minecraft/nbt/CompoundTag;",
            remap = true), require = 1)
    private static CompoundTag cnpcplus$copyEntityData(CompoundTag soulstoneData, String key) {
        return soulstoneData.getCompound(key).copy();
    }
}
