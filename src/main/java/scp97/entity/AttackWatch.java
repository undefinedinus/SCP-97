package scp97.entity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;

/** Wakes the Angel in every SCP-97 that sees a player or villager being attacked. */
public final class AttackWatch {
    private static final double SIGHT = 24;

    private AttackWatch() {}

    public static void onHurt(ServerLevel level, LivingEntity victim, DamageSource source) {
        if (!(victim instanceof Villager) && !(victim instanceof Player player && !player.isSpectator())) return;
        if (source.getEntity() == null && source.getDirectEntity() == null) return;
        LivingEntity attacker = source.getEntity() instanceof LivingEntity living ? living : null;
        for (Scp97Entity actor : level.getEntitiesOfClass(Scp97Entity.class, victim.getBoundingBox().inflate(SIGHT),
            a -> a != attacker && a.isAlive() && a.distanceToSqr(victim) <= SIGHT * SIGHT)) {
            if (Sight.visiblePoint(actor.eye(), victim) != null) actor.onAttackSeen(victim, attacker);
        }
    }
}
