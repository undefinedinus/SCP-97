package scp97.client;

import java.util.Map;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import scp97.client.mesh.Animation;
import scp97.client.mesh.Mesh;
import scp97.client.mesh.Pose;
import scp97.entity.Scp97Entity;
import scp97.entity.Scp97Entity.State;

/** Per-entity animation state: picks clips for the current behaviour, cross-fades between them and adds the gaze. */
final class Scp97Animator {
    static final Mesh MESH = Mesh.load("scp97");
    /** Versions of the mesh with fewer faces, written by the converter, and the distance from which each looks the same. */
    private static final Mesh[] SIMPLER = {Mesh.load("scp97_far1"), Mesh.load("scp97_far2"), Mesh.load("scp97_far3")};
    private static final int[] SIMPLER_FROM = {5, 10, 24};
    private static final Map<String, Animation> CLIPS = Animation.loadAll("scp97");
    private static final int[] TURNS = {15, 30, 45, 60, 75, 90};

    private State state;
    private float stateStart;
    private float fadeLength;
    private Pose fadeFrom;
    private Pose last;
    private float lastTime = Float.NaN;
    private float yaw;
    private float pitch;
    private float roll;

    Matrix4f[] update(Scp97Entity entity, float partialTick) {
        float now = (entity.tickCount + partialTick) / 20;
        float delta = Float.isNaN(lastTime) ? 1 : Math.max(0, now - lastTime);
        lastTime = now;
        State next = entity.state();
        if (next != state) {
            fadeFrom = last;
            fadeLength = state == null ? 0 : fade(state);
            stateStart = now;
            state = next;
        }
        Pose pose = new Pose(MESH);
        play(pose, entity, now, now - stateStart);
        if (fadeFrom != null && now - stateStart < fadeLength) {
            fadeFrom.blendInto(pose, 1 - (now - stateStart) / fadeLength);
        } else {
            fadeFrom = null;
        }
        last = pose;

        yaw = Mth.rotLerp(Math.min(1, delta * 22), yaw, entity.headYaw());
        pitch = Mth.lerp(Math.min(1, delta * 17), pitch, entity.headPitch());
        roll = Mth.lerp(Math.min(1, delta * 17), roll, entity.headRoll());
        Pose posed = pose.copy();
        posed.rotate("neck", pitch * 0.17F, yaw * 0.18F, -roll * 0.19F);
        posed.rotate("head", pitch * 0.83F, yaw * 0.82F, -roll * 0.81F);
        return posed.matrices();
    }

    static Mesh mesh(double distance) {
        Mesh mesh = MESH;
        for (int i = 0; i < SIMPLER.length && distance >= SIMPLER_FROM[i]; i++) mesh = SIMPLER[i];
        return mesh;
    }

    private static void play(Pose pose, Scp97Entity entity, float now, float elapsed) {
        switch (entity.state()) {
            case IDLE -> clip("idle").apply(pose, elapsed, 1);
            case SCRATCH -> clip("scratch").apply(pose, elapsed, 1);
            case HEAD -> clip("idle").apply(pose, elapsed, 0.38F);
            case TURN -> {
                clip("idle").apply(pose, elapsed, 0.38F);
                float angle = entity.turnAngle();
                for (int turn : TURNS) {
                    float weight = 1 - Math.abs(Math.abs(angle) - turn) / 15;
                    clip((angle < 0 ? "turn_l_" : "turn_r_") + turn).apply(pose, entity.turnPhase(), weight);
                }
            }
            case WATCH -> clip("idle").apply(pose, elapsed, 0.48F);
            case WALK, BREED_APPROACH -> clip("walk").apply(pose, elapsed, 1);
            case BREED -> clip("breed").apply(pose, elapsed, 1);
            case FLEE -> clip("run").apply(pose, elapsed, 1);
            case ANGEL_TRANSFORM -> clip("angel_transform").apply(pose, elapsed, 1);
            case ANGEL_HOVER -> clip("wing_flap").apply(pose, elapsed, 1);
            case ANGEL_FLY -> clip("angel_fly").apply(pose, elapsed * 1.25F, 1);
            case ANGEL_CHARGE -> clip("angel_charge").apply(pose, elapsed, 1);
            case ANGEL_SUMMON -> clip("angel_summon").apply(pose, elapsed, 1);
            case ANGEL_REVERT -> clip("angel_revert").apply(pose, elapsed, 1);
        }
    }

    private static Animation clip(String name) {
        return CLIPS.get(name);
    }

    /** Seconds to blend out of a state. */
    private static float fade(State from) {
        return switch (from) {
            case HEAD -> 0.10F;
            case TURN -> 0.08F;
            case BREED -> 0.13F;
            case FLEE -> 0.12F;
            case ANGEL_TRANSFORM, ANGEL_SUMMON -> 0.14F;
            case ANGEL_HOVER -> 0.22F;
            case ANGEL_FLY -> 0.20F;
            case ANGEL_CHARGE -> 0.15F;
            default -> 0.16F;
        };
    }
}
