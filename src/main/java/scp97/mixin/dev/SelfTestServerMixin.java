package scp97.mixin.dev;

import java.util.function.BooleanSupplier;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import scp97.dev.SelfTest;

@Mixin(MinecraftServer.class)
abstract class SelfTestServerMixin {
    @Inject(method = "tickChildren", at = @At("TAIL"))
    private void scp97$selfTest(BooleanSupplier hasTime, CallbackInfo info) {
        SelfTest.tick((MinecraftServer) (Object) this);
    }
}
