package scp97.client.mesh;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.joml.Vector3f;

/** A skinned mesh written by tools/convert_assets.py. Coordinates are Bedrock model units: y up, 16 per block. */
public final class Mesh {
    /** Floats per vertex in the file: position, uv, normal. */
    private static final int STRIDE = 8;

    public final Bone[] bones;
    private final Map<String, Integer> index = new HashMap<>();

    public record Bone(String name, int parent, float[] pivot, float[] rotation, Shape shape) {}

    /**
     * The quads of a bone. Corners point into {@code positions} and {@code normals}, which hold every distinct value once.
     * {@code planes} has the outward plane (normal, distance) of both triangles of each quad.
     */
    public record Shape(float[] positions, float[] normals, int[] position, int[] normal, float[] uvs, float[] planes) {
        public int quads() {
            return position.length / 4;
        }

        static Shape of(float[] v) {
            int corners = v.length / STRIDE;
            int[] position = new int[corners];
            int[] normal = new int[corners];
            float[] uvs = new float[corners * 2];
            float[] planes = new float[corners * 2];
            float[] positions = distinct(v, 0, position);
            float[] normals = distinct(v, 5, normal);
            for (int i = 0; i < corners; i++) System.arraycopy(v, i * STRIDE + 3, uvs, i * 2, 2);
            for (int quad = 0; quad < corners; quad += 4) {
                boolean first = plane(v, quad, quad + 1, quad + 2, planes, quad * 2);
                boolean second = plane(v, quad + 2, quad + 3, quad, planes, quad * 2 + 4);
                // Half of a triangle's quad is empty and says nothing about its direction.
                if (!first) System.arraycopy(planes, quad * 2 + 4, planes, quad * 2, 4);
                if (!second) System.arraycopy(planes, quad * 2, planes, quad * 2 + 4, 4);
            }
            return new Shape(positions, normals, position, normal, uvs, planes);
        }

        private static float[] distinct(float[] v, int offset, int[] indices) {
            Map<List<Float>, Integer> seen = new LinkedHashMap<>();
            for (int i = 0; i < indices.length; i++) {
                int o = i * STRIDE + offset;
                Integer index = seen.putIfAbsent(List.of(v[o], v[o + 1], v[o + 2]), seen.size());
                indices[i] = index == null ? seen.size() - 1 : index;
            }
            float[] values = new float[seen.size() * 3];
            int i = 0;
            for (List<Float> value : seen.keySet()) for (float part : value) values[i++] = part;
            return values;
        }

        /** Faces are clockwise from outside in the file, because the renderer mirrors them. */
        private static boolean plane(float[] v, int a, int b, int c, float[] out, int at) {
            Vector3f from = new Vector3f(v[a * STRIDE], v[a * STRIDE + 1], v[a * STRIDE + 2]);
            Vector3f p = new Vector3f(v[b * STRIDE], v[b * STRIDE + 1], v[b * STRIDE + 2]).sub(from);
            Vector3f q = new Vector3f(v[c * STRIDE], v[c * STRIDE + 1], v[c * STRIDE + 2]).sub(from);
            Vector3f n = q.cross(p);
            if (n.lengthSquared() < 1e-12F) return false;
            n.normalize();
            out[at] = n.x;
            out[at + 1] = n.y;
            out[at + 2] = n.z;
            out[at + 3] = n.dot(from);
            return true;
        }
    }

    private Mesh(Bone[] bones) {
        this.bones = bones;
        for (int i = 0; i < bones.length; i++) index.put(bones[i].name(), i);
    }

    /** Index of a bone, or -1 when this mesh does not have it. */
    public int indexOf(String bone) {
        return index.getOrDefault(bone, -1);
    }

    public static Mesh load(String name) {
        try (DataInputStream in = open(name + ".mesh")) {
            Bone[] bones = new Bone[in.readInt()];
            for (int i = 0; i < bones.length; i++) {
                String bone = in.readUTF();
                int parent = in.readShort();
                float[] pivot = floats(in, 3);
                float[] rotation = floats(in, 3);
                bones[i] = new Bone(bone, parent, pivot, rotation, Shape.of(floats(in, in.readInt() * 4 * STRIDE)));
            }
            return new Mesh(bones);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not load mesh " + name, e);
        }
    }

    static DataInputStream open(String file) throws IOException {
        String path = "/assets/scp97/mesh/" + file;
        InputStream in = Mesh.class.getResourceAsStream(path);
        if (in == null) throw new IOException("Missing " + path);
        return new DataInputStream(new BufferedInputStream(in, 1 << 16));
    }

    static float[] floats(DataInputStream in, int count) throws IOException {
        float[] values = new float[count];
        for (int i = 0; i < count; i++) values[i] = in.readFloat();
        return values;
    }
}
