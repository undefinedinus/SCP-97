package scp97.entity;

import com.mojang.serialization.Codec;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.Vec3;
import scp97.Content;

/** The one-at-a-time encounter between SCP-97 and a villager. Its cooldown is saved with the world. */
public final class FamilyEvent {
    private static final long COOLDOWN = 5 * 60 * 20;
    private static final int GESTURE = 108;
    private static final double PLAYER_RANGE = 30;
    private static final double REACH = 1.7;

    private enum Phase { APPROACH, ALIGN, HEARTS }

    private record Pair(Scp97Entity actor, Villager villager, ServerPlayer player) {}

    private static FamilyEvent active;
    private static final Map<Long, Integer> RETRY = new HashMap<>();

    private final Pair pair;
    private Phase phase = Phase.APPROACH;
    private int until;
    private int birthAt;
    private Vec3 actorAnchor;
    private Vec3 villagerAnchor;

    private FamilyEvent(Pair pair, int tick) {
        this.pair = pair;
        until = tick + 280;
    }

    public static boolean owns(Scp97Entity actor) {
        return active != null && active.pair.actor == actor;
    }

    static void cancel(Scp97Entity actor) {
        if (owns(actor)) active.finish(actor.level().getServer().getTickCount());
    }

    /** Forgets everything tied to a world that is closing. */
    public static void clear() {
        active = null;
        RETRY.clear();
    }

    public static void resetCooldown(MinecraftServer server) {
        Cooldown.of(server).set(0);
    }

    public static void tick(MinecraftServer server) {
        int tick = server.getTickCount();
        if (active != null) {
            active.step(server, tick);
            return;
        }
        if (tick % 20 != 0 || server.overworld().getGameTime() < Cooldown.of(server).readyAt) return;
        RETRY.values().removeIf(expiry -> expiry <= tick);
        Pair pair = choose(server);
        if (pair != null) {
            active = new FamilyEvent(pair, tick);
            pair.actor.beginFamily();
        }
    }

    private static Pair choose(MinecraftServer server) {
        Pair best = null;
        double bestGap = 32 * 32;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.isSpectator()) continue;
            var area = player.getBoundingBox().inflate(PLAYER_RANGE);
            var actors = player.level().getEntitiesOfClass(Scp97Entity.class, area,
                a -> a.availableForFamily() && a.distanceTo(player) <= PLAYER_RANGE);
            if (actors.isEmpty()) continue;
            for (Villager villager : player.level().getEntitiesOfClass(Villager.class, area,
                v -> v.isAlive() && !v.isBaby() && v.onGround() && !v.isSleeping() && v.distanceTo(player) <= PLAYER_RANGE)) {
                for (Scp97Entity actor : actors) {
                    double gap = actor.distanceToSqr(villager);
                    if (gap > bestGap || Math.abs(actor.getY() - villager.getY()) > 4 || RETRY.containsKey(key(actor, villager))) continue;
                    best = new Pair(actor, villager, player);
                    bestGap = gap;
                }
            }
        }
        return best;
    }

    private static long key(Scp97Entity actor, Villager villager) {
        return (long) actor.getId() << 32 | villager.getId();
    }

    private void finish(int tick) {
        active = null;
        if (birthAt == 0) RETRY.put(key(pair.actor, pair.villager), until + 400);
        if (pair.actor.isAlive()) pair.actor.endFamily();
    }

    private boolean eligible() {
        Scp97Entity actor = pair.actor;
        Villager villager = pair.villager;
        ServerPlayer player = pair.player;
        return actor.isAlive() && villager.isAlive() && !villager.isBaby() && player.isAlive() && !player.isRemoved() && !player.isSpectator()
            && actor.level() == villager.level() && actor.level() == player.level()
            && villager.distanceTo(player) <= PLAYER_RANGE && actor.distanceTo(player) <= PLAYER_RANGE + 2;
    }

    private void step(MinecraftServer server, int tick) {
        Scp97Entity actor = pair.actor;
        Villager villager = pair.villager;
        if (!eligible() || tick > until) {
            finish(tick);
            return;
        }
        ServerLevel level = (ServerLevel) actor.level();
        if (phase == Phase.APPROACH) {
            approach(level, tick);
            return;
        }
        if (!stay(actor, actorAnchor) || !stay(villager, villagerAnchor)) {
            finish(tick);
            return;
        }
        float maxTurn = phase == Phase.ALIGN ? 30 : 180;
        boolean aligned = actor.turnToward(Sight.yaw(villagerAnchor.subtract(actorAnchor)), maxTurn);
        aligned &= turn(villager, Sight.yaw(actorAnchor.subtract(villagerAnchor)), maxTurn);
        if (tick % 3 == 0) actor.gazeAt(villager);
        if (phase == Phase.ALIGN) {
            if (!aligned) return;
            actor.setState(Scp97Entity.State.BREED);
            Cooldown.of(server).set(server.overworld().getGameTime() + COOLDOWN);
            phase = Phase.HEARTS;
            birthAt = tick + GESTURE;
            until = birthAt + 40;
            hearts(level);
            return;
        }
        if (tick % 10 == 0) hearts(level);
        if (tick < birthAt) return;
        Vec3 spot = birthSpot(level);
        ChildEntity child = spot == null ? null : Content.CHILD.create(level, EntitySpawnReason.BREEDING);
        if (child == null) return;
        child.snapTo(spot.x, spot.y, spot.z, actor.getYRot(), 0);
        level.addFreshEntity(child);
        active = null;
        actor.fleeFamily(villager.position());
    }

    private void approach(ServerLevel level, int tick) {
        Scp97Entity actor = pair.actor;
        Villager villager = pair.villager;
        if (tick % 3 == 0) actor.gazeAt(villager);
        Vec3 a = actor.position();
        Vec3 v = villager.position();
        double gap = a.subtract(v).horizontalDistance();
        boolean close = gap <= 9 && Math.abs(a.y - v.y) <= 0.55 && actor.onGround() && villager.onGround()
            && Sight.clear(level, a.add(0, 0.45, 0), v.add(0, 0.45, 0), false) && Sight.clear(level, a.add(0, 1.2, 0), v.add(0, 1.2, 0), false);
        if (!close || gap > REACH) {
            if (tick % 10 == 0 || actor.getNavigation().isDone()) actor.getNavigation().moveTo(villager, 1.12);
            if (close) {
                // The villager walks to meet it instead of wandering off.
                villager.getNavigation().moveTo(actor, 0.5);
            }
            return;
        }
        actor.getNavigation().stop();
        villager.getNavigation().stop();
        actorAnchor = a;
        villagerAnchor = v;
        phase = Phase.ALIGN;
    }

    private static boolean stay(LivingEntity entity, Vec3 anchor) {
        Vec3 position = entity.position();
        if (position.distanceTo(anchor) > 0.65 || Math.abs(position.y - anchor.y) > 0.25) return false;
        if (position.distanceTo(anchor) > 0.08) entity.teleportTo(anchor.x, anchor.y, anchor.z);
        if (entity.onGround()) entity.setDeltaMovement(Vec3.ZERO);
        if (entity instanceof Villager villager) villager.getNavigation().stop();
        return true;
    }

    private static boolean turn(LivingEntity entity, float yaw, float maxStep) {
        float delta = Mth.wrapDegrees(yaw - entity.getYRot());
        float next = entity.getYRot() + Math.clamp(delta, -maxStep, maxStep);
        entity.setYRot(next);
        entity.setYHeadRot(next);
        entity.setYBodyRot(next);
        return Math.abs(delta) <= maxStep;
    }

    private void hearts(ServerLevel level) {
        Vec3 a = pair.actor.position();
        Vec3 v = pair.villager.position();
        level.sendParticles(ParticleTypes.HEART, a.x, a.y + 2.65, a.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.HEART, v.x, v.y + 1.88, v.z, 1, 0, 0, 0, 0);
    }

    private Vec3 birthSpot(ServerLevel level) {
        Vec3 v = pair.villager.position();
        Vec3 a = pair.actor.position();
        double angle = Math.atan2(a.z - v.z, a.x - v.x);
        for (double offset : new double[] {Math.PI / 2, -Math.PI / 2, Math.PI, 0}) {
            Vec3 spot = v.add(Math.cos(angle + offset) * 0.88, 0, Math.sin(angle + offset) * 0.88);
            BlockPos ground = BlockPos.containing(spot.x, spot.y - 0.08, spot.z);
            if (level.getBlockState(BlockPos.containing(spot)).isAir() && level.getBlockState(BlockPos.containing(spot.add(0, 0.98, 0))).isAir()
                && !level.getBlockState(ground).isAir() && level.getFluidState(ground).isEmpty()) return spot;
        }
        return null;
    }

    private static final class Cooldown extends SavedData {
        private static final Codec<Cooldown> CODEC = Codec.LONG.fieldOf("ready_at").xmap(Cooldown::new, c -> c.readyAt).codec();
        private static final SavedDataType<Cooldown> TYPE =
            new SavedDataType<>(/*? if >=26.1 {*/Content.id("family")/*?} else {*//*"scp97_family"*//*?}*/, () -> new Cooldown(0), CODEC, DataFixTypes.LEVEL);

        private long readyAt;

        private Cooldown(long readyAt) {
            this.readyAt = readyAt;
        }

        static Cooldown of(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(TYPE);
        }

        void set(long time) {
            readyAt = time;
            setDirty();
        }
    }
}
