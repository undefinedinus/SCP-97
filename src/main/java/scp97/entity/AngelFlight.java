package scp97.entity;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import scp97.Content;
import scp97.entity.Scp97Entity.State;

/** Flight and combat of the Angel form. Durations are ticks, distances blocks, speeds blocks per tick. */
final class AngelFlight {
    private static final int TRANSFORM = 48;
    private static final int TAKEOFF_DELAY = 15;
    private static final int REVERT = 44;
    private static final int REVERT_GRACE = 20;
    private static final int CHARGE = 40;
    private static final int SUMMON = 56;
    private static final int SUMMON_START = 14;
    private static final int FIREFLIES = 10;
    private static final int COOLDOWN = 16;
    private static final int AIM_LAG = 6;
    private static final double WATCH_RANGE = 30;
    private static final double COMBAT_RANGE = 48;
    private static final double RETREAT_TRIGGER = 4;
    private static final double RETREAT_DISTANCE = 5;
    private static final double FIREBALL_SPEED = 0.85;
    private static final int FIREBALL_TICKS = 34;
    private static final double BLAST_RADIUS = 6;

    private enum Phase { TRANSFORM, FLY, REVERT }

    private enum Cast { CHARGE, FLIGHT, SUMMON }

    private record Sample(int tick, Vec3 position) {}

    private record Retreat(int start, Vec3 from, Vec3 direction) {}

    private static final class Attack {
        Cast cast;
        int ticks;
        int flown;
        int spawned;
        LivingEntity target;
        EffectEntity entity;
        Vec3 position;
        Vec3 velocity;
    }

    private final Scp97Entity actor;
    private final Map<UUID, LivingEntity> enemies = new HashMap<>();
    private final ArrayDeque<Sample> aimHistory = new ArrayDeque<>();
    private final double takeoffY;
    private Phase phase;
    private int phaseStart;
    private Vec3 anchor;
    private LivingEntity ward;
    private LivingEntity threat;
    private LivingEntity subject;
    private LivingEntity aimTarget;
    private double orbitAngle;
    private int orbitSign;
    private double orbitRadius = 6.5;
    private boolean hovering;
    private int modeUntil;
    private int nextSubjectScan;
    private int nextAttack;
    private int nextIdleSound;
    private int attackIndex;
    private int quietTicks;
    private Attack attack;
    private Retreat retreat;

    AngelFlight(Scp97Entity actor, LivingEntity victim, LivingEntity attacker, boolean transforming) {
        this.actor = actor;
        int tick = actor.tickCount;
        phase = transforming ? Phase.TRANSFORM : Phase.FLY;
        phaseStart = tick;
        takeoffY = actor.getY();
        anchor = actor.position();
        ward = victim;
        addEnemy(attacker);
        orbitAngle = actor.getYRot() * Mth.DEG_TO_RAD;
        orbitSign = actor.getRandom().nextBoolean() ? 1 : -1;
        hovering = !transforming;
        modeUntil = tick + actor.jitter(60, 110);
        nextAttack = tick + (transforming ? TRANSFORM : 0) + 8;
        nextIdleSound = tick + (transforming ? TRANSFORM + actor.jitter(20, 60) : actor.jitter(60, 120));
    }

    void noteIncident(LivingEntity victim, LivingEntity attacker) {
        ward = victim;
        anchor = victim.position();
        addEnemy(attacker);
        if (phase == Phase.REVERT) {
            phase = Phase.FLY;
            actor.setState(State.ANGEL_HOVER);
        }
        hovering = false;
        modeUntil = actor.tickCount + actor.jitter(120, 180);
    }

    private void addEnemy(LivingEntity entity) {
        if (entity == null || !hostile(entity)) return;
        enemies.put(entity.getUUID(), entity);
        threat = entity;
        quietTicks = 0;
    }

    private boolean hostile(LivingEntity entity) {
        return entity != null && entity != actor && entity.isAlive() && entity.level() == actor.level()
            && !Sight.friendly(entity) && !Sight.untouchable(entity) && actor.distanceToSqr(entity) <= COMBAT_RANGE * COMBAT_RANGE;
    }

    void tick(ServerLevel level) {
        enemies.values().removeIf(enemy -> !hostile(enemy));
        switch (phase) {
            case TRANSFORM -> tickTransform(level);
            case REVERT -> tickRevert(level);
            case FLY -> tickFly(level);
        }
    }

    private void tickTransform(ServerLevel level) {
        int elapsed = actor.tickCount - phaseStart;
        Vec3 focus = focusPoint();
        if (focus == null && ward != null) focus = anchor;
        if (focus != null) actor.turnToward(Sight.aim(actor.eye(), focus, actor.getYRot()).yaw(), 12);
        actor.setHead(0, 0, 0);
        Vec3 velocity = actor.getDeltaMovement();
        if (elapsed < TAKEOFF_DELAY) {
            actor.setDeltaMovement(actor.onGround() ? Vec3.ZERO : velocity.scale(0.5));
        } else if (elapsed >= TRANSFORM) {
            phase = Phase.FLY;
            anchor = actor.position();
            hovering = false;
            modeUntil = actor.tickCount + actor.jitter(90, 150);
            actor.setState(State.ANGEL_HOVER);
        } else {
            Sight.Hit up = Sight.ray(level, actor.position().add(0, 3.1, 0), new Vec3(0, 1, 0), 4.5, false, true);
            double lift = Math.min(2.6, up == null ? 2.6 : Math.max(0.5, up.distance() - 0.5));
            double t = (elapsed - TAKEOFF_DELAY) / (double) (TRANSFORM - TAKEOFF_DELAY);
            double goal = takeoffY + lift * t * t * (3 - 2 * t);
            actor.setDeltaMovement(velocity.x * 0.5, Math.clamp((goal - actor.getY()) * 0.32, -0.04, 0.16), velocity.z * 0.5);
        }
    }

    private void tickRevert(ServerLevel level) {
        int elapsed = actor.tickCount - phaseStart;
        actor.setHead(0, 0, 0);
        if (elapsed >= REVERT) {
            cancelAttack();
            actor.finishRevert();
            return;
        }
        Sight.Hit down = below(level);
        double groundY = down != null ? actor.getY() + 0.5 - down.distance() : takeoffY;
        double drop = (groundY - actor.getY()) * Math.max(0.18, Math.min(1, elapsed / (REVERT - 6.0)));
        Vec3 velocity = actor.getDeltaMovement();
        actor.setDeltaMovement(velocity.x * 0.4, actor.onGround() ? 0 : Math.clamp(drop * 0.28, -0.18, 0.02), velocity.z * 0.4);
    }

    private void tickFly(ServerLevel level) {
        int tick = actor.tickCount;
        Vec3 feet = actor.position();
        Vec3 eye = actor.eye();
        if (tick >= nextIdleSound) {
            nextIdleSound = tick + actor.jitter(110, 220);
            actor.voice(Content.ANGEL_IDLE);
        }
        if (tick >= nextSubjectScan) {
            nextSubjectScan = tick + 6;
            refreshSubject();
        }
        LivingEntity enemy = threat = nearestEnemy();
        if (enemy != null || attack != null) {
            quietTicks = 0;
        } else if (++quietTicks >= REVERT_GRACE) {
            retreat = null;
            phase = Phase.REVERT;
            phaseStart = tick;
            actor.setState(State.ANGEL_REVERT);
            return;
        }

        double vx = 0;
        double vz = 0;
        double vy = steerAltitude(level, feet);
        if (retreat == null && (enemy != null || attack != null)) {
            LivingEntity close = Sight.nearest(LivingEntity.class, actor, RETREAT_TRIGGER, e -> !Sight.friendly(e) && !e.isSpectator());
            if (close != null) startRetreat(level, feet, close);
        }
        if (retreat != null) {
            boolean blocked = Sight.ray(level, feet.add(0, 1.4, 0), retreat.direction, 1.1, false, true) != null;
            if (feet.subtract(retreat.from).horizontalDistance() >= RETREAT_DISTANCE - 0.2 || tick - retreat.start >= 24 || blocked) {
                retreat = null;
            } else {
                vx = retreat.direction.x * 0.34;
                vz = retreat.direction.z * 0.34;
            }
        }

        // The body tracks its target with about 0.3 s of delay, before the hands are used to place the attack.
        LivingEntity combat = enemy != null ? enemy : attack != null && hostile(attack.target) ? attack.target : null;
        Vec3 lagged = combat == null ? null : recordAim(tick, combat);
        if (lagged != null) {
            actor.turnToward(Sight.aim(eye, lagged, actor.getYRot()).yaw(), 14);
        } else if (retreat == null) {
            if (tick >= modeUntil) {
                hovering = !hovering;
                modeUntil = tick + (hovering ? actor.jitter(45, 85) : actor.jitter(110, 185));
                if (!hovering) {
                    if (actor.getRandom().nextFloat() < 0.25F) orbitSign = -orbitSign;
                    orbitRadius = 5.5 + actor.getRandom().nextDouble() * 4;
                }
            }
            Vec3 center = ward != null && ward.isAlive() && actor.distanceToSqr(ward) <= WATCH_RANGE * WATCH_RANGE ? ward.position() : anchor;
            if (hovering) {
                Vec3 focus = focusPoint();
                actor.turnToward(Sight.aim(eye, focus != null ? focus : center, actor.getYRot()).yaw(), 7);
            } else {
                orbitAngle += orbitSign * 0.032;
                Vec3 path = new Vec3(center.x + Math.cos(orbitAngle) * orbitRadius - feet.x, 0, center.z + Math.sin(orbitAngle) * orbitRadius - feet.z);
                double distance = path.length();
                if (distance > 0.2) {
                    Vec3 heading = path.scale(1 / distance);
                    Vec3 steered = avoidObstacle(level, feet, heading);
                    double speed = Math.clamp(distance * 0.12, 0.14, 0.27);
                    vx = steered.x * speed;
                    vz = steered.z * speed;
                    if (steered != heading) vy += 0.07;
                    actor.turnToward(Sight.yaw(steered), 6);
                }
            }
        }

        if (attack != null) stepAttack(level, feet, lagged);
        else if (enemy != null && retreat == null && tick >= nextAttack) startAttack(level, enemy, feet);

        Vec3 velocity = actor.getDeltaMovement();
        actor.setDeltaMovement(velocity.add((vx - velocity.x) * 0.35, (vy - velocity.y) * 0.40, (vz - velocity.z) * 0.35));
        Cast cast = attack == null ? null : attack.cast;
        if (retreat != null) actor.setState(State.ANGEL_FLY);
        else if (cast == Cast.CHARGE) actor.setState(State.ANGEL_CHARGE);
        else if (cast == Cast.SUMMON) actor.setState(State.ANGEL_SUMMON);
        else if (enemy != null) actor.setState(State.ANGEL_HOVER);
        else {
            double speed = Math.max(velocity.horizontalDistance(), Math.hypot(vx, vz) * 0.6);
            actor.setState(!hovering && speed > 0.055 ? State.ANGEL_FLY : State.ANGEL_HOVER);
        }
        if (cast == Cast.CHARGE || cast == Cast.SUMMON) {
            // The head stays in line with the hands while casting.
            float pitch = lagged == null ? 0 : Math.clamp(Sight.aim(eye, lagged, 0).pitch() * 0.45F, -20, 20);
            actor.setHead(0, pitch, 0);
        } else {
            Vec3 focus = enemy != null ? enemy.getEyePosition() : focusPoint();
            actor.updateHead(focus == null ? null : Sight.aim(eye, focus, actor.getYRot()), false);
        }
    }

    // ---- Targeting ----

    private LivingEntity nearestEnemy() {
        LivingEntity best = null;
        for (LivingEntity enemy : enemies.values()) {
            if (best == null || actor.distanceToSqr(enemy) < actor.distanceToSqr(best)) best = enemy;
        }
        return best;
    }

    private Vec3 recordAim(int tick, LivingEntity target) {
        if (aimTarget != target) {
            aimTarget = target;
            aimHistory.clear();
        }
        aimHistory.add(new Sample(tick, target.position().add(0, 1, 0)));
        if (aimHistory.size() > 16) aimHistory.remove();
        Vec3 lagged = aimHistory.peek().position;
        for (Sample sample : aimHistory) {
            if (sample.tick <= tick - AIM_LAG) lagged = sample.position;
        }
        return lagged;
    }

    private Vec3 focusPoint() {
        for (LivingEntity candidate : new LivingEntity[] {threat, ward, subject}) {
            if (candidate != null && candidate.isAlive() && candidate.level() == actor.level()
                && actor.distanceToSqr(candidate) <= WATCH_RANGE * WATCH_RANGE) return candidate.getEyePosition();
        }
        return null;
    }

    private void refreshSubject() {
        subject = Sight.nearest(LivingEntity.class, actor, WATCH_RANGE,
            e -> e instanceof Villager || e instanceof Player && !e.isSpectator());
        if (subject != null) anchor = subject.position();
    }

    // ---- Steering ----

    private Sight.Hit below(ServerLevel level) {
        return Sight.ray(level, actor.position().add(0, 0.5, 0), new Vec3(0, -1, 0), 18, true, true);
    }

    private double steerAltitude(ServerLevel level, Vec3 feet) {
        Sight.Hit down = below(level);
        double groundY = down != null ? feet.y + 0.5 - down.distance() : anchor.y - 3.2;
        double clearance = 3.2 + (down != null && down.liquid() ? 1.6 : 0) + Math.sin(orbitAngle * 2) * 0.45;
        Sight.Hit up = Sight.ray(level, feet.add(0, 3.1, 0), new Vec3(0, 1, 0), 4.5, false, true);
        double ceilingY = up != null ? feet.y + 3.1 + up.distance() : feet.y + 12;
        double lowest = groundY + 1.8;
        double goal = Math.clamp(groundY + clearance, lowest, Math.max(lowest, ceilingY - 3.4));
        return Math.clamp((goal - feet.y) * 0.14, -0.14, 0.16);
    }

    /** Returns {@code heading} itself when the way is clear. */
    private Vec3 avoidObstacle(ServerLevel level, Vec3 feet, Vec3 heading) {
        Vec3 origin = feet.add(0, 1.6, 0);
        Sight.Hit ahead = Sight.ray(level, origin, heading, 3.2, false, true);
        if (ahead == null || ahead.distance() > 2.8) return heading;
        return clearest(level, origin, heading, 4, 4, 60, -60, 120, -120);
    }

    private void startRetreat(ServerLevel level, Vec3 feet, LivingEntity close) {
        Vec3 away = feet.subtract(close.position()).horizontal();
        away = away.length() < 0.1 ? Sight.forward(actor.getYRot() + 180) : away.normalize();
        Vec3 direction = clearest(level, feet.add(0, 1.4, 0), away, RETREAT_DISTANCE + 0.5, RETREAT_DISTANCE, 0, 36, -36, 72, -72);
        retreat = new Retreat(actor.tickCount, feet, direction);
    }

    private static Vec3 clearest(ServerLevel level, Vec3 origin, Vec3 heading, double range, double enough, int... offsets) {
        Vec3 best = heading;
        double bestClear = -1;
        for (int offset : offsets) {
            Vec3 candidate = Sight.forward(Sight.yaw(heading) + offset);
            Sight.Hit hit = Sight.ray(level, origin, candidate, range, false, true);
            double clear = hit == null ? range : hit.distance();
            if (clear > bestClear) {
                bestClear = clear;
                best = candidate;
            }
            if (clear >= enough) break;
        }
        return best;
    }

    // ---- Attacks ----

    void cancelAttack() {
        if (attack != null && attack.entity != null) attack.entity.discard();
        attack = null;
    }

    private Vec3 front(Vec3 feet, double forward, double height) {
        return feet.add(Sight.forward(actor.getYRot()).scale(forward)).add(0, height, 0);
    }

    private void startAttack(ServerLevel level, LivingEntity target, Vec3 feet) {
        boolean summon = attackIndex++ % 2 == 1
            && level.getEntitiesOfClass(FireflyEntity.class, actor.getBoundingBox().inflate(80), f -> f.belongsTo(actor)).size() < 5;
        attack = new Attack();
        attack.cast = summon ? Cast.SUMMON : Cast.CHARGE;
        attack.target = target;
        attack.position = summon ? front(feet, 1.85, 2.45) : front(feet, 1.20, 2.76);
        attack.entity = (summon ? Content.MAGIC_CIRCLE : Content.ANGEL_FIREBALL).create(level, EntitySpawnReason.MOB_SUMMONED);
        if (attack.entity != null) {
            attack.entity.drive(attack.position, actor.getYRot(), summon ? 0.1F : 0);
            level.addFreshEntity(attack.entity);
        }
        sound(level, summon ? SoundEvents.ENCHANTMENT_TABLE_USE : SoundEvents.BLAZE_SHOOT/*? if >=26.4 {*/.value()/*?}*/, attack.position);
    }

    private void stepAttack(ServerLevel level, Vec3 feet, Vec3 lagged) {
        switch (attack.cast) {
            case SUMMON -> stepSummon(level, feet);
            case CHARGE -> stepCharge(level, feet, lagged);
            case FLIGHT -> stepFireball(level);
        }
    }

    private void stepSummon(ServerLevel level, Vec3 feet) {
        Vec3 circle = attack.position = front(feet, 1.85, 2.45);
        boolean paused = retreat != null;
        if (!paused) attack.ticks++;
        int elapsed = attack.ticks;
        double open = Math.clamp(elapsed / 12.0, 0.1, 1);
        double close = elapsed >= SUMMON - 8 ? Math.clamp((SUMMON - elapsed) / 8.0, 0, 1) : 1;
        attack.entity.drive(circle, actor.getYRot(), (float) Math.min(open, close));
        if (elapsed % 3 == 0) particle(level, Content.CIRCLE_SPARK, circle, 6, 0);
        if (paused) return;
        if (elapsed >= SUMMON_START && attack.spawned < FIREFLIES && (elapsed - SUMMON_START) % 2 == 0) {
            Vec3 forward = Sight.forward(actor.getYRot());
            Vec3 center = circle.add(forward.scale(0.28));
            FireflyEntity firefly = Content.FIREFLY.create(level, EntitySpawnReason.MOB_SUMMONED);
            if (firefly != null) {
                firefly.snapTo(center.x, center.y, center.z, actor.getYRot(), 0);
                firefly.launch(actor, enemies, forward, (attack.spawned - 4.5) / 4.5 * 0.085);
                level.addFreshEntity(firefly);
            }
            particle(level, Content.FIREFLY_GLOW, center, 1, 0);
            sound(level, SoundEvents.BEE_POLLINATE, center);
            attack.spawned++;
        }
        if (elapsed >= SUMMON) endAttack();
    }

    private void stepCharge(ServerLevel level, Vec3 feet, Vec3 lagged) {
        Vec3 hands = attack.position = front(feet, 1.20, 2.76);
        if (retreat == null) attack.ticks++;
        float charge = Math.min(1, attack.ticks / (float) CHARGE);
        attack.entity.drive(hands, actor.getYRot(), charge);
        if (attack.ticks % 2 == 0) particle(level, ParticleTypes.FLAME, hands, 1, 0);
        if (retreat != null || attack.ticks < CHARGE) return;
        LivingEntity target = hostile(attack.target) ? attack.target : nearestEnemy();
        if (target == null) {
            cancelAttack();
            return;
        }
        Vec3 aim = lagged != null ? lagged : target.position().add(0, 1, 0);
        attack.velocity = aim.subtract(hands).normalize().scale(FIREBALL_SPEED);
        attack.cast = Cast.FLIGHT;
        sound(level, SoundEvents.GHAST_SHOOT, hands);
    }

    private void stepFireball(ServerLevel level) {
        Vec3 from = attack.position;
        Vec3 direction = attack.velocity.normalize();
        Sight.Hit wall = Sight.ray(level, from, direction, FIREBALL_SPEED + 0.15, false, true);
        if (wall != null) {
            detonate(level, from.add(direction.scale(wall.distance())));
            return;
        }
        Vec3 to = attack.position = from.add(attack.velocity);
        attack.entity.drive(to, attack.entity.getYRot(), 1);
        for (double step : new double[] {-0.35, -0.05, 0.25, 0.55}) {
            particle(level, Content.FIREBALL_TRAIL, from.lerp(to, step), 3, 0);
        }
        particle(level, ParticleTypes.FLAME, from, 2, 0.1);
        particle(level, ParticleTypes.LAVA, from, 1, 0);
        LivingEntity hit = Sight.nearest(LivingEntity.class, attack.entity, 1.35,
            e -> e != actor && !Sight.friendly(e) && !e.isSpectator());
        if (hit != null || ++attack.flown >= FIREBALL_TICKS) detonate(level, to);
    }

    private void endAttack() {
        cancelAttack();
        nextAttack = actor.tickCount + COOLDOWN;
    }

    private void detonate(ServerLevel level, Vec3 impact) {
        endAttack();
        particle(level, Content.FIREBALL_BURST, impact, 36, 0);
        particle(level, Content.FIREBALL_EMBERS, impact, 52, 0);
        particle(level, ParticleTypes.LAVA, impact, 1, 0);
        particle(level, ParticleTypes.FLAME, impact, 1, 0);
        sound(level, SoundEvents.GENERIC_EXPLODE.value(), impact);
        sound(level, SoundEvents.FLINTANDSTEEL_USE, impact);
        DamageSource fire = Blast.source(level, Blast.FIREBALL, actor, actor);
        for (LivingEntity target : Blast.targets(level, impact, BLAST_RADIUS, actor)) {
            double strength = Math.clamp(1 - target.position().distanceTo(impact) / (BLAST_RADIUS + 0.5) * 0.52, 0.48, 1);
            // Bystanders are only thrown; enemies and other creatures also burn.
            if (enemies.containsKey(target.getUUID()) || !Sight.friendly(target) && !(target instanceof Player)) {
                target.igniteForSeconds(5);
                target.hurtServer(level, fire, 8);
            }
            Blast.knock(target, impact, Sight.forward(actor.getYRot()), 3.2 * strength, 1.25 * strength);
        }
    }

    private static void particle(ServerLevel level, net.minecraft.core.particles.SimpleParticleType type, Vec3 at, int count, double spread) {
        level.sendParticles(type, at.x, at.y, at.z, count, spread, spread, spread, 0.02);
    }

    private static void sound(ServerLevel level, SoundEvent sound, Vec3 at) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.NEUTRAL, 1, 1);
    }
}
