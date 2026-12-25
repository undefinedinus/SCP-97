package scp97.platform.fabric;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import scp97.Content;
import scp97.ResetCooldownCommand;

public final class FabricEntry implements ModInitializer {
    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void onInitialize() {
        for (ResourceKey<? extends Registry<?>> key : Content.REGISTRIES) {
            Registry registry = BuiltInRegistries.REGISTRY.getValue(key.identifier());
            Content.register(key, (id, value) -> Registry.register(registry, id, value));
        }
        Content.attributes(FabricDefaultAttributeRegistry::register);
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> ResetCooldownCommand.register(dispatcher));
    }
}
