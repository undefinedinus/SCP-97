package scp97.client;

import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlas;
//? if >=26.4 {
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.pipeline.variant.ParticleRenderPipelineVariant;
//?} elif >=26.3 {
/*import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.renderer.RenderPipelines;
import scp97.Content;
import scp97.mixin.RenderPipelinesAccessor;
*///?} elif >=26.1 {
/*import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import scp97.Content;
import scp97.mixin.RenderPipelinesAccessor;
*///?} else {
/*import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import scp97.Content;
import scp97.mixin.RenderPipelinesAccessor;
*///?}

/** Additively blended particles, which vanilla has no layer for. */
final class AdditiveLayer {
    static final SingleQuadParticle.Layer LAYER = create();

    private AdditiveLayer() {}

    private static SingleQuadParticle.Layer create() {
        //? if >=26.4 {
        ParticleRenderPipelineVariant variant = new ParticleRenderPipelineVariant("scp97_additive",
            new ColorTargetState(BlendFunction.LIGHTNING), new DepthStencilState(DepthStencilState.DEFAULT.depthTest(), false), true, true);
        return new SingleQuadParticle.Layer(true, TextureAtlas.LOCATION_PARTICLES,
            stage -> RenderPipelines.particle(new RenderPipelines.ParticleParameters(variant, stage)));
        //?} else {
        /*RenderPipeline pipeline = RenderPipeline.builder(RenderPipelinesAccessor.scp97$particleSnippet())
            .withLocation(Content.id("pipeline/additive_particle"))
            //? if >=26.1 {
            .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
            .withDepthStencilState(new DepthStencilState(DepthStencilState.DEFAULT.depthTest(), false))
            //?} else {
            /^.withBlend(BlendFunction.LIGHTNING)
            .withDepthWrite(false)
            ^///?}
            .build();
        //? if >=26.3 {
        return new SingleQuadParticle.Layer(true, TextureAtlas.LOCATION_PARTICLES, pipeline, RenderPipelines.OIT_PARTICLE);
        //?} else {
        /^return new SingleQuadParticle.Layer(true, TextureAtlas.LOCATION_PARTICLES, pipeline);
        ^///?}
        *///?}
    }
}
