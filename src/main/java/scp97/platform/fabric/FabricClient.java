package scp97.platform.fabric;

import net.fabricmc.api.ClientModInitializer;
import scp97.client.ClientContent;
//? if >=26.4 {
import java.util.List;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.core.Registry;
//?} else {
/*//? if >=26.1 {
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
//?} else {
/^import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
^///?}
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
*///?}

public final class FabricClient implements ClientModInitializer {
    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void onInitializeClient() {
        //? if >=26.4 {
        for (Registry registry : List.<Registry>of(BuiltInClientRegistries.ENTITY_RENDERER, BuiltInClientRegistries.PARTICLE_PROVIDER,
                BuiltInClientRegistries.SPECIAL_MODEL_RENDERER_TYPE)) {
            ClientContent.register(registry.key(), (id, value) -> Registry.register(registry, id, value));
        }
        //?} else {
        /*ClientContent.renderers(EntityRendererRegistry::register);
        //? if >=26.1 {
        ClientContent.particles(ParticleProviderRegistry.getInstance()::register);
        //?} else {
        /^ClientContent.particles(ParticleFactoryRegistry.getInstance()::register);
        ^///?}
        ClientContent.specialModels();
        *///?}
    }
}
