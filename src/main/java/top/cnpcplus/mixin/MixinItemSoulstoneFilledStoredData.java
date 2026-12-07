package top.cnpcplus.mixin;

import net.minecraft.nbt.CompoundTag;
import noppes.npcs.items.ItemSoulstoneFilled;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Prevents spawned entities from retaining mutable NBT owned by the soulstone component. */
@Mixin(ItemSoulstoneFilled.class)
public abstract class MixinItemSoulstoneFilledStoredData {
    @Redirect(
            method = "Spawn",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/nbt/CompoundTag;getCompound(Ljava/lang/String;)Lnet/minecraft/nbt/CompoundTag;",
                    remap = false),
            require = 1,
            remap = false)
    private static CompoundTag cnpcplus$copyEntityData(CompoundTag soulstoneData, String key) {
        return soulstoneData.getCompound(key).copy();
    }
}
