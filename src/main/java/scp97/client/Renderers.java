package scp97.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
//? if >=26.1 {
import net.minecraft.client.renderer.state.level.CameraRenderState;
//?} else {
/*import net.minecraft.client.renderer.state.CameraRenderState;
*///?}
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;
import scp97.client.mesh.Mesh;
import scp97.client.mesh.Pose;
import scp97.entity.ChildEntity;
import scp97.entity.EffectEntity;
import scp97.entity.FireflyEntity;
import scp97.entity.Scp97Entity;

/** Entity renderers. Poses are computed while extracting state, vertices while drawing. */
public final class Renderers {
    private Renderers() {}

    static final class State extends EntityRenderState {
        float yaw;
        int overlay = OverlayTexture.NO_OVERLAY;
        boolean angel;
        boolean lightstick;
        Matrix4f[] bones;
        Matrix4f[] headBones;
    }

    private static int hurtOverlay(LivingEntity entity) {
        return OverlayTexture.pack(OverlayTexture.u(0), OverlayTexture.v(entity.hurtTime > 0 || entity.deathTime > 0));
    }

    private static float seconds(net.minecraft.world.entity.Entity entity, float partialTick) {
        return (entity.tickCount + partialTick) / 20;
    }

    /** Bedrock's math.sin and math.cos take degrees. */
    private static float sin(float degrees) {
        return Mth.sin(degrees * Mth.DEG_TO_RAD);
    }

    private static float cos(float degrees) {
        return Mth.cos(degrees * Mth.DEG_TO_RAD);
    }

    public static final class Scp97 extends EntityRenderer<Scp97Entity, State> {
        private static final Identifier BODY = MeshDraw.texture("scp97");
        private static final Identifier LIGHTSTICK = MeshDraw.texture("scp97_lightstick");

        public Scp97(EntityRendererProvider.Context context) {
            super(context);
            shadowRadius = 0.5F;
        }

        @Override
        public State createRenderState() {
            return new State();
        }

        @Override
        protected AABB getBoundingBoxForCulling(Scp97Entity entity/*? if >=26.3 {*/, float partialTick/*?}*/) {
            // Wings reach well past the hitbox.
            return entity.getBoundingBox().inflate(entity.isAngel() ? 4 : 1);
        }

        @Override
        public void extractRenderState(Scp97Entity entity, State state, float partialTick) {
            super.extractRenderState(entity, state, partialTick);
            if (!(entity.animation instanceof Scp97Animator)) entity.animation = new Scp97Animator();
            state.yaw = Mth.rotLerp(partialTick, entity.yRotO, entity.getYRot());
            state.overlay = hurtOverlay(entity);
            state.angel = entity.isAngel();
            state.lightstick = entity.state() == Scp97Entity.State.ANGEL_SUMMON;
            state.bones = ((Scp97Animator) entity.animation).update(entity, partialTick);
        }

        @Override
        public void submit(State state, PoseStack stack, SubmitNodeCollector collector, CameraRenderState camera) {
            super.submit(state, stack, collector, camera);
            Mesh mesh = Scp97Animator.mesh(MeshDraw.apparentDistance(stack, state, camera));
            boolean angel = state.angel;
            boolean skipHidden = MeshDraw.seenByCamera(stack, state, camera);
            stack.pushPose();
            MeshDraw.enterModel(stack, state.yaw, 1);
            MeshDraw.submit(collector, stack, MeshDraw.closedCutout(BODY), mesh, state.bones,
                bone -> !bone.startsWith("lightstick") && (angel || !bone.startsWith("wing_")), state.lightCoords, state.overlay, skipHidden);
            if (state.lightstick) LightstickRenderer.submitParts(collector, stack, Scp97Animator.MESH, state.bones, state.lightCoords, state.overlay);
            stack.popPose();
        }
    }

    public static final class Child extends EntityRenderer<ChildEntity, State> {
        private static final Mesh BODY = Mesh.load("scp97_child_body");
        private static final Mesh HEAD = Mesh.load("scp97_child_head");
        private static final Identifier[] CLOTHES = {
            Identifier.withDefaultNamespace("textures/entity/villager/villager.png"),
            Identifier.withDefaultNamespace("textures/entity/villager/type/plains.png"),
            Identifier.withDefaultNamespace("textures/entity/villager/profession/farmer.png")};

        public Child(EntityRendererProvider.Context context) {
            super(context);
            shadowRadius = 0.25F;
        }

        @Override
        public State createRenderState() {
            return new State();
        }

        @Override
        public void extractRenderState(ChildEntity entity, State state, float partialTick) {
            super.extractRenderState(entity, state, partialTick);
            float time = seconds(entity, partialTick);
            float walk = Math.min(1, entity.walkAnimation.speed(partialTick));
            float phase = entity.walkAnimation.position(partialTick) * 38;
            state.yaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
            state.overlay = hurtOverlay(entity);
            Pose body = new Pose(BODY);
            body.rotate("arms", sin(time * 105) * 1.8F + sin(phase * 2) * 2.5F * walk, 0, cos(phase) * 2.2F * walk);
            body.rotate("leg0", cos(phase) * 18 * walk, 0, 0);
            body.rotate("leg1", -cos(phase) * 18 * walk, 0, 0);
            float yaw = Math.clamp(Mth.wrapDegrees(Mth.rotLerp(partialTick, entity.yHeadRotO, entity.yHeadRot) - state.yaw), -40, 40);
            float pitch = Math.clamp(entity.getXRot(partialTick), -20, 18);
            Pose head = new Pose(HEAD);
            head.rotate("child_head", sin(time * 82) * 1.6F + sin(phase * 2) * 2.5F * walk + pitch, sin(time * 63) * 2.9F + yaw,
                sin(time * 95) * 1.7F + cos(phase) * 1.4F * walk - yaw * 0.105F);
            state.bones = body.matrices();
            state.headBones = head.matrices();
        }

        @Override
        public void submit(State state, PoseStack stack, SubmitNodeCollector collector, CameraRenderState camera) {
            super.submit(state, stack, collector, camera);
            boolean skipHidden = MeshDraw.seenByCamera(stack, state, camera);
            stack.pushPose();
            MeshDraw.enterModel(stack, state.yaw, 0.46875F);
            for (Identifier layer : CLOTHES) {
                MeshDraw.submit(collector, stack, MeshDraw.cutout(layer), BODY, state.bones, bone -> true, state.lightCoords, state.overlay);
            }
            MeshDraw.submit(collector, stack, MeshDraw.closedCutout(MeshDraw.texture("scp97")), HEAD, state.headBones, bone -> true, state.lightCoords, state.overlay, skipHidden);
            stack.popPose();
        }
    }

    public static final class Firefly extends EntityRenderer<FireflyEntity, State> {
        private static final Mesh MESH = Mesh.load("scp97_firefly");
        private static final Identifier TEXTURE = MeshDraw.texture("scp97_firefly");

        public Firefly(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        public State createRenderState() {
            return new State();
        }

        @Override
        public void extractRenderState(FireflyEntity entity, State state, float partialTick) {
            super.extractRenderState(entity, state, partialTick);
            float time = seconds(entity, partialTick);
            state.yaw = Mth.rotLerp(partialTick, entity.yRotO, entity.getYRot());
            state.overlay = hurtOverlay(entity);
            Pose pose = new Pose(MESH);
            float flap = sin(time * 2400) * 44;
            pose.rotate("wing_r", 0, 0, flap);
            pose.rotate("wing_l", 0, 0, -flap);
            pose.scale("tail", 1 + sin(time * 720) * 0.08F);
            state.bones = pose.matrices();
        }

        @Override
        public void submit(State state, PoseStack stack, SubmitNodeCollector collector, CameraRenderState camera) {
            super.submit(state, stack, collector, camera);
            stack.pushPose();
            MeshDraw.enterModel(stack, state.yaw, 1);
            MeshDraw.submit(collector, stack, MeshDraw.cutout(TEXTURE), MESH, state.bones, bone -> !bone.startsWith("tail"), state.lightCoords, state.overlay);
            MeshDraw.submit(collector, stack, RenderTypes.entityTranslucentEmissive(TEXTURE), MESH, state.bones, bone -> bone.equals("tail"), 0xF000F0, state.overlay);
            MeshDraw.submit(collector, stack, RenderTypes.entityTranslucent(TEXTURE), MESH, state.bones, bone -> bone.equals("tail_halo"), state.lightCoords, state.overlay);
            stack.popPose();
        }
    }

    public static final class MagicCircle extends EntityRenderer<EffectEntity, State> {
        private static final Mesh MESH = Mesh.load("scp97_magic_circle");
        private static final Identifier TEXTURE = MeshDraw.texture("scp97_magic_circle");

        public MagicCircle(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        public State createRenderState() {
            return new State();
        }

        @Override
        protected AABB getBoundingBoxForCulling(EffectEntity entity/*? if >=26.3 {*/, float partialTick/*?}*/) {
            return entity.getBoundingBox().inflate(1.6);
        }

        @Override
        public void extractRenderState(EffectEntity entity, State state, float partialTick) {
            super.extractRenderState(entity, state, partialTick);
            float time = seconds(entity, partialTick);
            state.yaw = Mth.rotLerp(partialTick, entity.yRotO, entity.getYRot());
            Pose pose = new Pose(MESH);
            pose.scale("root", entity.size() * (1 + sin(time * 540) * 0.04F));
            pose.rotate("outer_ring", 0, 0, time * 68);
            pose.rotate("inner_ring", 0, 0, -time * 115);
            state.bones = pose.matrices();
        }

        @Override
        public void submit(State state, PoseStack stack, SubmitNodeCollector collector, CameraRenderState camera) {
            super.submit(state, stack, collector, camera);
            stack.pushPose();
            MeshDraw.enterModel(stack, state.yaw, 1);
            MeshDraw.submit(collector, stack, RenderTypes.entityTranslucentEmissive(TEXTURE), MESH, state.bones, bone -> true, 0xF000F0, OverlayTexture.NO_OVERLAY);
            stack.popPose();
        }
    }
}
