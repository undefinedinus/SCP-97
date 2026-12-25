package scp97.platform.forge;

import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import scp97.client.ClientContent;
//? if >=26.4 {
import net.minecraft.resources.ResourceKey;
import net.minecraftforge.registries.RegisterEvent;
//?} else {
/*import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
*///?}

final class ForgeClient {
    private ForgeClient() {}

    @SuppressWarnings({"unchecked", "rawtypes"})
    static void register(FMLJavaModLoadingContext context) {
        //? if >=26.4 {
        RegisterEvent.getBus(context.getModBusGroup()).addListener(event -> {
            ResourceKey key = event.getRegistryKey();
            ClientContent.register(key, (id, value) -> event.register(key, id, () -> value));
        });
        //?} else {
        /*EntityRenderersEvent.RegisterRenderers.BUS.addListener(event -> ClientContent.renderers(event::registerEntityRenderer));
        RegisterParticleProvidersEvent.BUS.addListener(event -> ClientContent.particles(event::registerSpecial));
        ClientContent.specialModels();
        *///?}
    }
}
