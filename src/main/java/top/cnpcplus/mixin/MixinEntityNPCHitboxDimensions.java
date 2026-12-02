package top.cnpcplus.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import noppes.npcs.entity.EntityCustomNpc;
import noppes.npcs.entity.EntityNPCInterface;
import org.spongepowered.asm.mixin.Mixin;
import top.cnpcplus.data.NpcHitboxStore;

@Mixin(value = {EntityNPCInterface.class, EntityCustomNpc.class}, priority = 900, remap = false)
public abstract class MixinEntityNPCHitboxDimensions {
    @WrapMethod(method = "getDimensions", require = 1)
    private EntityDimensions cnpcplus$rectangularHitbox(Pose pose, Operation<EntityDimensions> original) {
        return NpcHitboxStore.resolve((EntityNPCInterface) (Object) this, pose, () -> original.call(pose));
    }
}
