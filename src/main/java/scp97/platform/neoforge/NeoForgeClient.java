package scp97.platform.neoforge;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import scp97.Scp97;
import scp97.client.ClientContent;
//? if >=26.4 {
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.neoforged.neoforge.registries.RegisterEvent;
//?} else {
/*import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
*///?}

@Mod(value = Scp97.ID, dist = Dist.CLIENT)
public final class NeoForgeClient {
    @SuppressWarnings({"unchecked", "rawtypes"})
    public NeoForgeClient(IEventBus modBus) {
        //? if >=26.4 {
        modBus.addListener((RegisterEvent event) -> {
            ResourceKey key = event.getRegistryKey();
            ClientContent.register(key, (id, value) -> Registry.register((Registry) event.getRegistry(), id, value));
        });
        //?} else {
        /*modBus.addListener((EntityRenderersEvent.RegisterRenderers event) -> ClientContent.renderers(event::registerEntityRenderer));
        modBus.addListener((RegisterParticleProvidersEvent event) -> ClientContent.particles(event::registerSpecial));
        ClientContent.specialModels();
        *///?}
    }
}
