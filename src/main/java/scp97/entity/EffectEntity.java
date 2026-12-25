package scp97.entity;

import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import scp97.Content;

/** The Angel's fireball or magic circle. The Angel moves it every tick; without an Angel it disappears. */
public final class EffectEntity extends Entity {
    private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(EffectEntity.class, EntityDataSerializers.FLOAT);

    private int untouched;

    public EffectEntity(EntityType<? extends EffectEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder data) {
        data.define(SIZE, 0F);
    }

    /** Fireball charge or circle scale. */
    public float size() {
        return entityData.get(SIZE);
    }

    void drive(Vec3 position, float yaw, float size) {
        untouched = 0;
        setPos(position);
        setYRot(yaw);
        entityData.set(SIZE, size);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide()) {
            if (++untouched > 5) discard();
        } else if (getType() == Content.ANGEL_FIREBALL) {
            // The particle reads the charge from its first speed argument.
            for (int i = 0; i < 3; i++) glow(Content.FIREBALL_CORE);
            for (int i = 0; i < 5; i++) glow(Content.FIREBALL_SHELL);
            for (int i = 0; i < 4 && tickCount % 2 == 0; i++) glow(Content.FIREBALL_GLOW);
        }
    }

    private void glow(SimpleParticleType type) {
        level().addParticle(type, getX(), getY(), getZ(), size(), 0, 0);
    }

    /** Vanilla bases this on the hitbox, which is far smaller than what is drawn. */
    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96 * 96;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {}

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {}
}
