package bin.cnpcplus.mixin.corpse;

import bin.cnpcplus.corpse.CorpseHitbox;
import net.minecraft.world.entity.LivingEntity;
import noppes.npcs.entity.EntityNPCInterface;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 无碰撞箱 NPC 和固定重生尸体不再被准星拾取或投射物命中。
 *
 * <p>{@code LivingEntity.isPickable()} 只看 {@code isRemoved()}，而 CNPC 的会重生 NPC 死亡后
 * 走的是「不调 super.remove」的分支（EntityNPCInterface.remove:1411-1424），
 * 所以 {@code isRemoved()} 仍为 false，尸体照样能被准星选中、被投射物命中
 * （原版 {@code Entity.canBeHitByProjectile} = {@code isAlive() && isPickable()}）。
 * 这条与 AABB 大小无关，必须单独处理。
 *
 * <p>CNPC 继承的 {@code LivingEntity.isPickable} 不调用 Entity 实现，因此直接注入 LivingEntity，
 * 用实例类型判断把作用范围限制在 CNPC 上。
 */
@Mixin(value = LivingEntity.class, remap = false)
public class MixinEntityCorpsePickable {

    @Inject(method = "isPickable", at = @At("HEAD"), cancellable = true, require = 1)
    private void cnpcplus$corpseNotPickable(CallbackInfoReturnable<Boolean> cir) {
        if (!((Object) this instanceof EntityNPCInterface npc)) return;
        // Arrow targeting and TACZ both consult isPickable before expanding the AABB.
        if (npc.display != null && npc.display.getHitboxState() == 1 || CorpseHitbox.isRestingCorpse(npc)) {
            cir.setReturnValue(false);
        }
    }
}
