package scp97.entity;

import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import scp97.Content;

/** Homing summon that bursts on contact with one of its owner's enemies. */
public final class FireflyEntity extends PathfinderMob {
    private static final int LAUNCH_TICKS = 4;
    private static final double SPEED = 0.44;
    private static final double DETONATE_RADIUS = 1.15;
    private static final double BLAST_RADIUS = 2.6;
    private static final int LIFETIME = 160;

    private Scp97Entity owner;
    private Map<UUID, LivingEntity> enemies = Map.of();
    private Vec3 velocity = Vec3.ZERO;
    private int age;

    public FireflyEntity(EntityType<? extends FireflyEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 8).add(Attributes.MOVEMENT_SPEED, 0.32);
    }

    void launch(Scp97Entity owner, Map<UUID, LivingEntity> enemies, Vec3 forward, double spread) {
        this.owner = owner;
        this.enemies = enemies;
        velocity = new Vec3(forward.x * 0.28 - forward.z * spread, 0.03, forward.z * 0.28 + forward.x * spread);
    }

    boolean belongsTo(Scp97Entity entity) {
        return owner == entity;
    }

    @Override
    public void travel(Vec3 input) {}

    @Override
    protected void pushEntities() {}

    @Override
    public boolean isPushable() {
        return false;
    }

    /** Vanilla bases this on the hitbox, which is far smaller than what is drawn. */
    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96 * 96;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.IS_EXPLOSION) || source.is(DamageTypeTags.IS_FALL)) return false;
        return super.hurtServer(level, source, amount);
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        Vec3 position = position();
        // Summons do not outlive their Angel's session.
        if (owner == null) {
            discard();
            return;
        }
        if (++age > LIFETIME) {
            level.sendParticles(Content.FIREFLY_GLOW, position.x, position.y, position.z, 1, 0, 0, 0, 0);
            discard();
            return;
        }
        LivingEntity target = age >= LAUNCH_TICKS ? nearestEnemy(position) : null;
        if (target != null) {
            Vec3 goal = target.position().add(0, 0.95, 0).subtract(position);
            double distance = goal.length();
            if (distance <= DETONATE_RADIUS) {
                detonate(level, position);
                return;
            }
            velocity = velocity.scale(0.25).add(goal.scale(SPEED * 0.75 / Math.max(distance, 1.0E-4)));
        } else if (age >= LAUNCH_TICKS) {
            // Nobody left to chase: drift upward and fade.
            velocity = new Vec3(velocity.x, Math.min(0.18, velocity.y + 0.015), velocity.z);
        }
        double speed = Math.max(velocity.length(), 1.0E-4);
        Vec3 direction = velocity.scale(1 / speed);
        if (Sight.ray(level, position, direction, speed + 0.15, false, true) != null) {
            detonate(level, position);
            return;
        }
        setPos(position.add(velocity));
        if (direction.horizontalDistance() > 0.02) {
            float yaw = Sight.yaw(direction);
            setYRot(yaw);
            setYHeadRot(yaw);
            setYBodyRot(yaw);
        }
        if (age % 3 == 0) {
            level.sendParticles(Content.FIREFLY_GLOW, position.x - direction.x * 0.42, position.y + 0.16,
                position.z - direction.z * 0.42, 1, 0, 0, 0, 0);
        }
        if (target != null && target.position().add(0, 0.95, 0).distanceTo(position()) <= DETONATE_RADIUS) detonate(level, position());
    }

    private LivingEntity nearestEnemy(Vec3 position) {
        LivingEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (LivingEntity enemy : enemies.values()) {
            if (!enemy.isAlive() || enemy.level() != level() || Sight.friendly(enemy) || enemy.isSpectator()) continue;
            double distance = enemy.position().add(0, 0.9, 0).distanceToSqr(position);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = enemy;
            }
        }
        return best;
    }

    private void detonate(ServerLevel level, Vec3 impact) {
        discard();
        level.sendParticles(Content.FIREFLY_BURST, impact.x, impact.y, impact.z, 16, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.FLAME, impact.x, impact.y, impact.z, 1, 0, 0, 0, 0);
        level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.NEUTRAL, 1, 1);
        for (LivingEntity target : Blast.targets(level, impact, BLAST_RADIUS, owner)) {
            if (Sight.friendly(target)) continue;
            double strength = Math.clamp(1 - target.position().distanceTo(impact) / (BLAST_RADIUS + 0.4) * 0.55, 0.45, 1);
            target.hurtServer(level, Blast.source(level, Blast.FIREFLY, this, owner), Math.max(2, Math.round(5 * strength)));
            Blast.knock(target, impact, new Vec3(1, 0, 0), 1.15 * strength, 0.52 * strength);
            if (enemies.containsKey(target.getUUID()) || !(target instanceof Player)) target.igniteForSeconds(2);
        }
    }
}
