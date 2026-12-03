package top.cnpcplus.ranged;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Explosion;

public final class ProjectileExplosionBuffs {
    public static final ThreadLocal<Impact> ACTIVE = new ThreadLocal<>();
    private static final ThreadLocal<DamageAttempt> DAMAGE_ATTEMPT = new ThreadLocal<>();

    private static final class DamageAttempt {
        final LivingEntity entity;
        boolean cancelled;

        DamageAttempt(LivingEntity entity) { this.entity = entity; }
    }

    public record DamageResult(boolean accepted, boolean damaged) {}

    public static final class Impact {
        public Explosion explosion;
        public final Set<LivingEntity> damaged = new HashSet<>();
    }

    /** Forge can cancel LivingHurtEvent after the caller has already accepted the hit. */
    public static boolean didDamage(LivingEntity entity, DamageSource source, float amount) {
        return applyDamage(entity, source, amount).damaged();
    }

    public static DamageResult applyDamage(LivingEntity entity, DamageSource source, float amount) {
        float health = entity.getHealth();
        float absorption = entity.getAbsorptionAmount();
        DamageAttempt previous = DAMAGE_ATTEMPT.get();
        DamageAttempt current = new DamageAttempt(entity);
        DAMAGE_ATTEMPT.set(current);
        try {
            boolean accepted = entity.hurt(source, amount);
            boolean damaged = accepted && !current.cancelled
                    && (entity.getHealth() < health || entity.getAbsorptionAmount() < absorption);
            return new DamageResult(accepted, damaged);
        } finally {
            if (previous == null) DAMAGE_ATTEMPT.remove();
            else DAMAGE_ATTEMPT.set(previous);
        }
    }

    public static void markCancelled(LivingEntity entity) {
        DamageAttempt attempt = DAMAGE_ATTEMPT.get();
        if (attempt != null && attempt.entity == entity) attempt.cancelled = true;
    }
}
