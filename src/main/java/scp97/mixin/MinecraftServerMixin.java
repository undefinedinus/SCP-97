package scp97.mixin;

import java.util.function.BooleanSupplier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import scp97.entity.FamilyEvent;
import scp97.entity.VillageSpawner;

@Mixin(MinecraftServer.class)
abstract class MinecraftServerMixin {
    @Inject(method = "tickChildren", at = @At("TAIL"))
    private void scp97$tick(BooleanSupplier hasTime, CallbackInfo info) {
        MinecraftServer server = (MinecraftServer) (Object) this;
        FamilyEvent.tick(server);
        for (ServerLevel level : server.getAllLevels()) VillageSpawner.tick(level);
    }

    @Inject(method = "stopServer", at = @At("HEAD"))
    private void scp97$stop(CallbackInfo info) {
        FamilyEvent.clear();
    }
}
