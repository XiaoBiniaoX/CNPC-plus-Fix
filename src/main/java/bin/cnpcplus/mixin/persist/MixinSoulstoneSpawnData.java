package bin.cnpcplus.mixin.persist;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import noppes.npcs.items.ItemSoulstoneFilled;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Entity.readFromNBT retains ForgeData, so each spawn must own its complete NBT. */
@Mixin(value = ItemSoulstoneFilled.class, remap = false)
public abstract class MixinSoulstoneSpawnData {
    @Redirect(method = "Spawn", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/EntityList;func_75615_a(Lnet/minecraft/nbt/NBTTagCompound;Lnet/minecraft/world/World;)Lnet/minecraft/entity/Entity;"), require = 1)
    private static Entity cnpcplus$copySpawnData(NBTTagCompound tag, World world) {
        return EntityList.createEntityFromNBT(tag.copy(), world);
    }
}
