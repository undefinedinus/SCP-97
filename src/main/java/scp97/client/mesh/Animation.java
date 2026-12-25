package scp97.client.mesh;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.Map;

/** Keyframed animation with Bedrock's linear and Catmull-Rom interpolation. */
public final class Animation {
    public final float length;
    public final boolean loop;
    private final Track[] tracks;

    private record Track(String bone, Channel rotation, Channel position, Channel scale) {}

    private Animation(float length, boolean loop, Track[] tracks) {
        this.length = length;
        this.loop = loop;
        this.tracks = tracks;
    }

    public static Map<String, Animation> loadAll(String name) {
        try (DataInputStream in = Mesh.open(name + ".anim")) {
            Map<String, Animation> animations = new HashMap<>();
            for (int i = in.readShort(); i > 0; i--) {
                String id = in.readUTF();
                float length = in.readFloat();
                boolean loop = in.readBoolean();
                Track[] tracks = new Track[in.readShort()];
                for (int t = 0; t < tracks.length; t++) {
                    tracks[t] = new Track(in.readUTF(), Channel.read(in), Channel.read(in), Channel.read(in));
                }
                animations.put(id, new Animation(length, loop, tracks));
            }
            return animations;
        } catch (IOException e) {
            throw new UncheckedIOException("Could not load animations " + name, e);
        }
    }

    /** Adds this animation to the pose. Non-looping animations hold their last frame. */
    public void apply(Pose pose, float seconds, float weight) {
        if (weight <= 0) return;
        float time = loop ? seconds % length : Math.min(seconds, length);
        float[] value = new float[3];
        for (Track track : tracks) {
            int bone = pose.mesh.indexOf(track.bone);
            if (bone < 0) continue;
            if (track.rotation.sample(time, value)) pose.rotate(bone, value, weight);
            if (track.position.sample(time, value)) pose.move(bone, value, weight);
            if (track.scale.sample(time, value)) pose.scale(bone, value, weight);
        }
    }

    record Channel(float[] times, boolean[] smooth, float[] values) {
        static Channel read(DataInputStream in) throws IOException {
            int count = in.readShort();
            float[] times = new float[count];
            boolean[] smooth = new boolean[count];
            float[] values = new float[count * 3];
            for (int i = 0; i < count; i++) {
                times[i] = in.readFloat();
                smooth[i] = in.readBoolean();
                for (int axis = 0; axis < 3; axis++) values[i * 3 + axis] = in.readFloat();
            }
            return new Channel(times, smooth, values);
        }

        boolean sample(float time, float[] out) {
            int last = times.length - 1;
            if (last < 0) return false;
            int next = 0;
            while (next <= last && times[next] <= time) next++;
            if (next == 0 || next > last) {
                System.arraycopy(values, (next == 0 ? 0 : last) * 3, out, 0, 3);
                return true;
            }
            int from = next - 1;
            float t = (time - times[from]) / (times[next] - times[from]);
            boolean curve = smooth[from] || smooth[next];
            for (int axis = 0; axis < 3; axis++) {
                float b = values[from * 3 + axis];
                float c = values[next * 3 + axis];
                if (curve) {
                    float a = values[Math.max(from - 1, 0) * 3 + axis];
                    float d = values[Math.min(next + 1, last) * 3 + axis];
                    out[axis] = 0.5F * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t
                        + (3 * b - a - 3 * c + d) * t * t * t);
                } else {
                    out[axis] = b + (c - b) * t;
                }
            }
            return true;
        }
    }
}
