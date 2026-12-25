package scp97.client;

import java.util.function.BiConsumer;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import scp97.Content;
//? if >=26.4 {
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
//?} else {
/*import scp97.mixin.SpecialModelRenderersAccessor;
*///?}

/** Everything the mod registers on the client. */
public final class ClientContent {
    private ClientContent() {}

    @FunctionalInterface
    public interface RendererSink {
        <T extends Entity> void accept(EntityType<T> type, EntityRendererProvider<T> renderer);
    }

    public static void renderers(RendererSink sink) {
        sink.accept(Content.SCP_97, Renderers.Scp97::new);
        sink.accept(Content.CHILD, Renderers.Child::new);
        sink.accept(Content.FIREFLY, Renderers.Firefly::new);
        sink.accept(Content.MAGIC_CIRCLE, Renderers.MagicCircle::new);
        // The fireball is made only of particles.
        sink.accept(Content.ANGEL_FIREBALL, NoopRenderer::new);
    }

    public static void particles(BiConsumer<SimpleParticleType, ParticleProvider<SimpleParticleType>> sink) {
        // Each type needs a provider object of its own: the registry refuses duplicates.
        Content.particles((id, type) -> sink.accept(type, (options, level, x, y, z, charge, unusedY, unusedZ, random) ->
            EffectParticle.create(type, level, x, y, z, charge)));
    }

    //? if >=26.4 {
    /** Since 26.4 renderers and particle providers live in registries of their own. */
    public static void register(ResourceKey<? extends Registry<?>> registry, BiConsumer<Identifier, Object> sink) {
        if (registry == ClientRegistries.ENTITY_RENDERER) {
            renderers(new RendererSink() {
                @Override
                public <T extends Entity> void accept(EntityType<T> type, EntityRendererProvider<T> renderer) {
                    sink.accept(BuiltInRegistries.ENTITY_TYPE.getKey(type), renderer);
                }
            });
        } else if (registry == ClientRegistries.PARTICLE_PROVIDER) {
            particles((type, provider) -> sink.accept(BuiltInRegistries.PARTICLE_TYPE.getKey(type), provider));
        } else if (registry == ClientRegistries.SPECIAL_MODEL_RENDERER_TYPE) {
            sink.accept(Content.id("lightstick"), LightstickRenderer.Unbaked.CODEC);
        }
    }
    //?} else {
    /*public static void specialModels() {
        SpecialModelRenderersAccessor.scp97$ids().put(Content.id("lightstick"), LightstickRenderer.Unbaked.CODEC);
    }
    *///?}
}
