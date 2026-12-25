package scp97.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import scp97.Cross;
import scp97.entity.AttackWatch;

@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
    @Inject(method = "hurtServer", at = @At("RETURN"))
    private void scp97$watchAttacks(ServerLevel level, DamageSource source, float amount, CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValue() && amount > 0) AttackWatch.onHurt(level, (LivingEntity) (Object) this, source);
    }

    @Inject(method = "checkTotemDeathProtection", at = @At("HEAD"), cancellable = true)
    private void scp97$useCross(DamageSource source, CallbackInfoReturnable<Boolean> result) {
        if ((Object) this instanceof ServerPlayer player && Cross.save(player, source)) result.setReturnValue(true);
    }
}
