package scp97.mixin;

//? if >=26.3 {
/*import com.mojang.renderpearl.api.pipeline.RenderPipeline;
*///?} else {
/*import com.mojang.blaze3d.pipeline.RenderPipeline;
*///?}
import net.minecraft.client.renderer.RenderPipelines;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(RenderPipelines.class)
public interface RenderPipelinesAccessor {
    @Accessor("PARTICLE_SNIPPET")
    static RenderPipeline.Snippet scp97$particleSnippet() {
        throw new AssertionError();
    }
}
