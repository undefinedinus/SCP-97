package scp97.platform.forge;

import net.minecraft.resources.ResourceKey;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.registries.RegisterEvent;
import scp97.Content;
import scp97.ResetCooldownCommand;
import scp97.Scp97;

@Mod(Scp97.ID)
public final class ForgeEntry {
    @SuppressWarnings({"unchecked", "rawtypes"})
    public ForgeEntry(FMLJavaModLoadingContext context) {
        RegisterEvent.getBus(context.getModBusGroup()).addListener(event -> {
            ResourceKey key = event.getRegistryKey();
            Content.register(key, (id, value) -> event.register(key, id, () -> value));
        });
        EntityAttributeCreationEvent.BUS.addListener(event -> Content.attributes((type, attributes) -> event.put(type, attributes.build())));
        RegisterCommandsEvent.BUS.addListener(event -> ResetCooldownCommand.register(event.getDispatcher()));
        if (FMLEnvironment.dist.isClient()) ForgeClient.register(context);
    }
}
