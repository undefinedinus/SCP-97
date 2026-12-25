package scp97.client.mesh;

import java.util.Arrays;
import org.joml.Matrix4f;

/** Accumulated bone offsets for one mesh: rotations and positions add up, scales multiply, as on Bedrock. */
public final class Pose {
    private static final float RADIANS = (float) (Math.PI / 180);

    public final Mesh mesh;
    private final float[] rotation;
    private final float[] position;
    private final float[] scale;

    public Pose(Mesh mesh) {
        this.mesh = mesh;
        rotation = new float[mesh.bones.length * 3];
        position = new float[mesh.bones.length * 3];
        scale = new float[mesh.bones.length * 3];
        Arrays.fill(scale, 1);
    }

    /** Degrees, in Bedrock's sign convention. */
    public void rotate(int bone, float[] degrees, float weight) {
        for (int i = 0; i < 3; i++) rotation[bone * 3 + i] += degrees[i] * weight;
    }

    public void rotate(String bone, float x, float y, float z) {
        int i = mesh.indexOf(bone);
        if (i >= 0) rotate(i, new float[] {x, y, z}, 1);
    }

    public void move(int bone, float[] offset, float weight) {
        for (int i = 0; i < 3; i++) position[bone * 3 + i] += offset[i] * weight;
    }

    public void scale(int bone, float[] factor, float weight) {
        for (int i = 0; i < 3; i++) scale[bone * 3 + i] *= 1 + (factor[i] - 1) * weight;
    }

    public void scale(String bone, float factor) {
        int i = mesh.indexOf(bone);
        if (i >= 0) scale(i, new float[] {factor, factor, factor}, 1);
    }

    /** Pulls {@code target} back towards this pose; used to fade between animation states. */
    public void blendInto(Pose target, float amount) {
        lerp(target.rotation, rotation, amount);
        lerp(target.position, position, amount);
        lerp(target.scale, scale, amount);
    }

    public Pose copy() {
        Pose copy = new Pose(mesh);
        System.arraycopy(rotation, 0, copy.rotation, 0, rotation.length);
        System.arraycopy(position, 0, copy.position, 0, position.length);
        System.arraycopy(scale, 0, copy.scale, 0, scale.length);
        return copy;
    }

    private static void lerp(float[] from, float[] to, float amount) {
        for (int i = 0; i < from.length; i++) from[i] += (to[i] - from[i]) * amount;
    }

    /** Bone matrices in model space, still in model units with y up. */
    public Matrix4f[] matrices() {
        Matrix4f[] out = new Matrix4f[mesh.bones.length];
        for (int i = 0; i < out.length; i++) {
            Mesh.Bone bone = mesh.bones[i];
            int o = i * 3;
            float[] pivot = bone.pivot();
            float[] rest = bone.rotation();
            // Bedrock angles are defined for a y-down space, so x and z flip here.
            out[i] = (bone.parent() < 0 ? new Matrix4f() : new Matrix4f(out[bone.parent()]))
                .translate(pivot[0] + position[o], pivot[1] + position[o + 1], pivot[2] + position[o + 2])
                .rotateZ(-(rest[2] + rotation[o + 2]) * RADIANS)
                .rotateY((rest[1] + rotation[o + 1]) * RADIANS)
                .rotateX(-(rest[0] + rotation[o]) * RADIANS)
                .scale(scale[o], scale[o + 1], scale[o + 2])
                .translate(-pivot[0], -pivot[1], -pivot[2]);
        }
        return out;
    }
}
