package scp97.entity;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import scp97.Content;

/** Shared parts of the fireball and firefly explosions. Neither damages blocks. */
public final class Blast {
    /** Own damage types, because vanilla's fire and explosions hurt players less or more depending on the difficulty. */
    public static final ResourceKey<DamageType> FIREBALL = ResourceKey.create(Registries.DAMAGE_TYPE, Content.id("angel_fireball"));
    public static final ResourceKey<DamageType> FIREFLY = ResourceKey.create(Registries.DAMAGE_TYPE, Content.id("firefly"));

    private Blast() {}

    public static DamageSource source(ServerLevel level, ResourceKey<DamageType> type, Entity direct, Entity cause) {
        return new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(type), direct, cause);
    }

    static Iterable<LivingEntity> targets(ServerLevel level, Vec3 impact, double radius, LivingEntity owner) {
        return level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(impact, radius * 2, radius * 2, radius * 2),
            e -> e != owner && e.isAlive() && e.distanceToSqr(impact) <= radius * radius && !Sight.untouchable(e));
    }

    static void knock(LivingEntity target, Vec3 impact, Vec3 fallback, double horizontal, double vertical) {
        double keep = 1 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
        if (keep <= 0) return;
        Vec3 away = target.position().subtract(impact).horizontal();
        Vec3 direction = away.length() > 0.05 ? away.normalize() : fallback;
        Vec3 velocity = target.getDeltaMovement();
        target.setDeltaMovement(velocity.x / 2 + direction.x * horizontal * keep, vertical * keep,
            velocity.z / 2 + direction.z * horizontal * keep);
        target.needsSync = true;
        // Players move themselves, so they have to be told directly.
        if (target instanceof ServerPlayer player) player.connection.send(new ClientboundSetEntityMotionPacket(player));
    }
}
