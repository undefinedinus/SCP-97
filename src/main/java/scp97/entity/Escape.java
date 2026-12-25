package scp97.entity;

import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Straight-line sprint used after the family event and after the trade scam. */
final class Escape {
    private static final double SPEED = 0.482;

    final Vec3 from;
    Vec3 forward;
    private float facing;
    private float turn;
    final int start;
    double progress;
    int lastAdvance;

    Escape(Scp97Entity actor, Vec3 threat) {
        from = actor.position();
        start = actor.tickCount;
        lastAdvance = start + 8;
        steer(actor, threat);
    }

    void steer(Scp97Entity actor, Vec3 threat) {
        facing = actor.getYRot();
        forward = direction(actor.level(), actor.position(), threat, facing);
        turn = Mth.wrapDegrees(Sight.yaw(forward) - facing);
    }

    /** Most open heading within 58 degrees of directly away from the threat. */
    private static Vec3 direction(Level level, Vec3 from, Vec3 threat, float facing) {
        Vec3 away = from.subtract(threat).horizontal();
        float base = away.length() > 0.05 ? Sight.yaw(away) : facing;
        Vec3 best = null;
        double bestScore = 0;
        for (int offset : new int[] {0, 18, -18, 36, -36, 58, -58}) {
            Vec3 forward = Sight.forward(base + offset);
            double clear = 0;
            for (int length : new int[] {2, 5, 10, 18, 30, 46}) {
                Vec3 end = from.add(forward.scale(length));
                boolean open = true;
                for (double y : new double[] {0.8, 2.35, 3.08}) {
                    open &= Sight.clear(level, from.add(0, y, 0), end.add(0, y, 0), false);
                }
                if (!open) break;
                clear = length;
            }
            double score = clear - Math.abs(offset) * 0.055;
            if (best == null || score > bestScore) {
                best = forward;
                bestScore = score;
            }
        }
        return best;
    }

    void advance(double distance, int tick) {
        if (distance > progress + 0.10) {
            progress = distance;
            lastAdvance = tick;
        }
    }

    double along(Vec3 position) {
        return position.subtract(from).dot(forward);
    }

    void step(Scp97Entity actor) {
        float t = Math.min(1, (actor.tickCount - start) / 8F);
        actor.face(facing + turn * t * t * (3 - 2 * t));
        if (t < 1) return;
        Vec3 side = new Vec3(-forward.z, 0, forward.x);
        double correction = Math.clamp(-actor.position().subtract(from).dot(side) * 0.33, -0.10, 0.10);
        Vec3 wanted = forward.scale(SPEED).add(side.scale(correction));
        Vec3 velocity = actor.getDeltaMovement();
        actor.setDeltaMovement(velocity.add((wanted.x - velocity.x) * 0.83, 0, (wanted.z - velocity.z) * 0.83));
    }
}
