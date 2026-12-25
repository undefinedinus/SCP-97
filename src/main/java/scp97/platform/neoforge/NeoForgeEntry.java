package scp97.platform.neoforge;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import scp97.Content;
import scp97.ResetCooldownCommand;
import scp97.Scp97;

@Mod(Scp97.ID)
public final class NeoForgeEntry {
    @SuppressWarnings({"unchecked", "rawtypes"})
    public NeoForgeEntry(IEventBus modBus) {
        modBus.addListener((RegisterEvent event) -> {
            ResourceKey key = event.getRegistryKey();
            Content.register(key, (id, value) -> Registry.register((Registry) event.getRegistry(), id, value));
        });
        modBus.addListener((EntityAttributeCreationEvent event) -> Content.attributes((type, attributes) -> event.put(type, attributes.build())));
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> ResetCooldownCommand.register(event.getDispatcher()));
    }
}
