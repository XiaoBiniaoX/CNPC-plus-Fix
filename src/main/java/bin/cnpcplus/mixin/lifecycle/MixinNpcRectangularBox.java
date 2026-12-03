package bin.cnpcplus.mixin.lifecycle;

import bin.cnpcplus.data.NpcHitboxStore;
import net.minecraft.entity.EntityCreature;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.World;
import noppes.npcs.entity.EntityNPCInterface;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(value = EntityNPCInterface.class, remap = false)
public abstract class MixinNpcRectangularBox extends EntityCreature {
    @Unique private boolean cnpcplus$positioning;
    protected MixinNpcRectangularBox(World world) { super(world); }
    @Override public void setPosition(double x, double y, double z) {
        cnpcplus$positioning = true;
        try { super.setPosition(x, y, z); }
        finally { cnpcplus$positioning = false; }
    }
    @Override public void setEntityBoundingBox(AxisAlignedBB box) {
        super.setEntityBoundingBox(NpcHitboxStore.apply((EntityNPCInterface) (Object) this, box, cnpcplus$positioning));
    }
    @Override public void resetPositionToBB() {
        if (!NpcHitboxStore.resetPosition((EntityNPCInterface) (Object) this)) { super.resetPositionToBB(); return; }
        if (isAddedToWorld() && !world.isRemote) world.updateEntityWithOptionalForce(this, false);
    }
}
