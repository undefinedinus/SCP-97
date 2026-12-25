package scp97.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.MapCodec;
import java.util.function.Consumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.NoDataSpecialModelRenderer;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import scp97.client.mesh.Mesh;
import scp97.client.mesh.Pose;

/** The lightstick mesh, both in a player's hand and in the Angel's. */
public final class LightstickRenderer implements NoDataSpecialModelRenderer {
    private static final Mesh MESH = Mesh.load("scp97_lightstick");
    private static final Matrix4f[] BONES = new Pose(MESH).matrices();
    private static final Identifier TEXTURE = MeshDraw.texture("scp97_lightstick");
    /** Lowest point of the handle in the mesh. */
    private static final float BASE = 20.6F;

    static void submitParts(SubmitNodeCollector collector, PoseStack stack, Mesh mesh, Matrix4f[] bones, int light, int overlay) {
        MeshDraw.submit(collector, stack, MeshDraw.cutout(TEXTURE), mesh, bones, bone -> bone.equals("lightstick_body"), light, overlay);
        MeshDraw.submit(collector, stack, RenderTypes.entityTranslucentEmissive(TEXTURE), mesh, bones, bone -> bone.equals("lightstick_glow"), 0xF000F0, overlay);
        MeshDraw.submit(collector, stack, RenderTypes.entityTranslucent(TEXTURE), mesh, bones, bone -> bone.equals("lightstick_globe"), light, overlay);
    }

    @Override
    public void submit(/*? if <26.1 {*//*net.minecraft.world.item.ItemDisplayContext context, *//*?}*/PoseStack stack, SubmitNodeCollector collector, int light, int overlay, boolean foil, int outline) {
        stack.pushPose();
        stack.translate(0.5F, 0, 0.5F);
        stack.scale(1 / 16F, 1 / 16F, 1 / 16F);
        stack.translate(0, -BASE, 0);
        submitParts(collector, stack, MESH, BONES, light, overlay);
        stack.popPose();
    }

    @Override
    public void getExtents(Consumer<Vector3fc> output) {
        output.accept(new Vector3f(0.33F, 0, 0.31F));
        output.accept(new Vector3f(0.67F, 0.93F, 0.69F));
    }

    public record Unbaked() implements /*? if >=26.1 {*/NoDataSpecialModelRenderer.Unbaked/*?} else {*//*SpecialModelRenderer.Unbaked*//*?}*/ {
        public static final MapCodec<Unbaked> CODEC = MapCodec.unit(new Unbaked());

        @Override
        public MapCodec<Unbaked> type() {
            return CODEC;
        }

        @Override
        public LightstickRenderer bake(SpecialModelRenderer.BakingContext context) {
            return new LightstickRenderer();
        }
    }
}
