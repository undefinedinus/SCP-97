package scp97.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.function.Predicate;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
//? if >=26.1 {
import net.minecraft.client.renderer.state.level.CameraRenderState;
//?} else {
/*import net.minecraft.client.renderer.state.CameraRenderState;
*///?}
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import scp97.Content;
import scp97.client.mesh.Mesh;

/** Submits meshes to the entity renderer. */
final class MeshDraw {
    private static final int WHITE = 0xFFFFFFFF;
    /** Model units. View bobbing moves the eye slightly away from the camera position. */
    private static final float EYE_MARGIN = 2.4F;
    /** Vertical scale of the projection at the default field of view of 70 degrees. */
    private static final float NORMAL_ZOOM = 1.428F;

    private MeshDraw() {}

    static Identifier texture(String name) {
        return Content.id("textures/entity/" + name + ".png");
    }

    static RenderType cutout(Identifier texture) {
        //? if >=26.1 {
        return RenderTypes.entityCutout(texture);
        //?} else {
        /*return RenderTypes.entityCutoutNoCull(texture);
        *///?}
    }

    /** For closed shapes: the inside is never drawn. */
    static RenderType closedCutout(Identifier texture) {
        //? if >=26.1 {
        return RenderTypes.entityCutoutCull(texture);
        //?} else {
        /*return RenderTypes.entityCutout(texture);
        *///?}
    }

    /** Moves from entity space to the mesh's y-up, 16-units-per-block space, facing {@code yaw}. */
    static void enterModel(PoseStack stack, float yaw, float scale) {
        //? if >=26.3 {
        stack.rotateDegrees(Axis.YP, 180 - yaw);
        //?} else {
        /*stack.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        *///?}
        // Bedrock models are mirrored left to right compared with the world.
        stack.scale(-scale / 16, scale / 16, scale / 16);
    }

    /**
     * Whether faces turned away from the camera can be left out: only while drawing the world for the player's own view,
     * not in menus or for a shader pack's shadows.
     */
    static boolean seenByCamera(PoseStack stack, EntityRenderState state, CameraRenderState camera) {
        return inWorld(stack, state, camera) && !ShaderShadows.drawing();
    }

    /** How far away the entity looks in blocks, counting zoom; 0 outside the world. */
    static double apparentDistance(PoseStack stack, EntityRenderState state, CameraRenderState camera) {
        if (!inWorld(stack, state, camera)) return 0;
        double distance = Math.sqrt(state.distanceToCameraSq);
        //? if >=26.1 {
        return distance / Math.max(1, camera.projectionMatrix.m11() / NORMAL_ZOOM);
        //?} else {
        /*return distance;
        *///?}
    }

    private static boolean inWorld(PoseStack stack, EntityRenderState state, CameraRenderState camera) {
        Matrix4f pose = stack.last().pose();
        return Math.abs(state.x - camera.pos.x - pose.m30()) < 0.01 && Math.abs(state.y - camera.pos.y - pose.m31()) < 0.01
            && Math.abs(state.z - camera.pos.z - pose.m32()) < 0.01;
    }

    static void submit(SubmitNodeCollector collector, PoseStack stack, RenderType type, Mesh mesh, Matrix4f[] bones,
                       Predicate<String> visible, int light, int overlay) {
        submit(collector, stack, type, mesh, bones, visible, light, overlay, false);
    }

    /** {@code skipHidden} leaves out faces turned away from the camera, for closed shapes. */
    static void submit(SubmitNodeCollector collector, PoseStack stack, RenderType type, Mesh mesh, Matrix4f[] bones,
                       Predicate<String> visible, int light, int overlay, boolean skipHidden) {
        collector.submitCustomGeometry(stack, type, (pose, consumer) -> {
            for (int i = 0; i < bones.length; i++) {
                Mesh.Bone bone = mesh.bones[i];
                if (bone.shape().quads() > 0 && visible.test(bone.name())) draw(pose, consumer, bone.shape(), bones[i], light, overlay, skipHidden);
            }
        });
    }

    private static void draw(PoseStack.Pose pose, VertexConsumer consumer, Mesh.Shape shape, Matrix4f bone, int light, int overlay, boolean skipHidden) {
        Matrix4f matrix = new Matrix4f(pose.pose()).mul(bone);
        // The camera sits at the origin of the pose; compare in the bone's space so that its faces need no transforming.
        Vector3f eye = skipHidden ? matrix.invertAffine(new Matrix4f()).getTranslation(new Vector3f()) : null;
        float[] p = transform(matrix, shape.positions(), false);
        float[] n = transform(matrix, shape.normals(), true);
        int[] position = shape.position();
        int[] normal = shape.normal();
        float[] uvs = shape.uvs();
        float[] planes = shape.planes();
        for (int first = 0; first < position.length; first += 4) {
            if (skipHidden && behind(planes, first * 2, eye) && behind(planes, first * 2 + 4, eye)) continue;
            for (int i = first; i < first + 4; i++) {
                int a = position[i] * 3;
                int b = normal[i] * 3;
                consumer.addVertex(p[a], p[a + 1], p[a + 2], WHITE, uvs[i * 2], uvs[i * 2 + 1], overlay, light, n[b], n[b + 1], n[b + 2]);
            }
        }
    }

    private static boolean behind(float[] planes, int at, Vector3f eye) {
        return planes[at] * eye.x + planes[at + 1] * eye.y + planes[at + 2] * eye.z < planes[at + 3] - EYE_MARGIN;
    }

    private static float[] transform(Matrix4f matrix, float[] values, boolean direction) {
        float[] out = new float[values.length];
        Vector3f v = new Vector3f();
        for (int i = 0; i < values.length; i += 3) {
            v.set(values[i], values[i + 1], values[i + 2]);
            if (direction) matrix.transformDirection(v).normalize();
            else matrix.transformPosition(v);
            out[i] = v.x;
            out[i + 1] = v.y;
            out[i + 2] = v.z;
        }
        return out;
    }
}
