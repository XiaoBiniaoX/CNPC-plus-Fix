package top.cnpcplus.mixin;

import net.minecraft.nbt.CompoundTag;
import noppes.npcs.items.ItemSoulstoneFilled;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Give each spawned entity its own mutable NBT, including persistent StoredData. */
@Mixin(value = ItemSoulstoneFilled.class, remap = false)
public abstract class MixinItemSoulstoneFilledStoredData {
    @Redirect(method = "Spawn", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/nbt/CompoundTag;getCompound(Ljava/lang/String;)Lnet/minecraft/nbt/CompoundTag;"), require = 1)
    private static CompoundTag cnpcplus$copyEntityData(CompoundTag soulstoneData, String key) {
        return soulstoneData.getCompound(key).copy();
    }
}
