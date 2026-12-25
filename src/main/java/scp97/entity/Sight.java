package scp97.entity;

import java.util.Comparator;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Ray casts and searches shared by every SCP-97 behaviour. */
public final class Sight {
    private static final Pattern GLASS = Pattern.compile("(glass|([a-z]+_)*stained_glass)(_pane)?");

    private Sight() {}

    public record Hit(double distance, boolean liquid) {}

    public record Aim(float yaw, float pitch) {}

    /** First solid block on the ray. Clear glass does not count; unloaded chunks do, so nothing force-loads them. */
    public static Hit ray(Level level, Vec3 from, Vec3 direction, double maxDistance, boolean liquids, boolean throughGlass) {
        Vec3 to = from.add(direction.scale(maxDistance));
        return BlockGetter.traverseBlocks(from, to, level, (world, pos) -> {
            if (!world.hasChunkAt(pos)) return new Hit(from.distanceTo(Vec3.atCenterOf(pos)), false);
            BlockState state = world.getBlockState(pos);
            if (liquids && !state.getFluidState().isEmpty()) {
                BlockHitResult hit = state.getFluidState().getShape(world, pos).clip(from, to, pos);
                if (hit != null) return new Hit(hit.getLocation().distanceTo(from), true);
            }
            if (throughGlass && isGlass(state)) return null;
            BlockHitResult hit = state.getCollisionShape(world, pos).clip(from, to, pos);
            return hit == null ? null : new Hit(hit.getLocation().distanceTo(from), false);
        }, world -> null);
    }

    public static boolean clear(Level level, Vec3 from, Vec3 to, boolean throughGlass) {
        Vec3 path = to.subtract(from);
        double distance = path.length();
        return distance < 0.01 || ray(level, from, path.scale(1 / distance), distance, false, throughGlass) == null;
    }

    private static boolean isGlass(BlockState state) {
        var id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return id.getNamespace().equals("minecraft") && GLASS.matcher(id.getPath()).matches();
    }

    /** Point of {@code target} visible from {@code eye}: the head, else the chest, else null. */
    public static Vec3 visiblePoint(Vec3 eye, LivingEntity target) {
        Vec3 head = target.getEyePosition();
        if (clear(target.level(), eye, head, true)) return head;
        Vec3 chest = target.position().add(0, target.getEyeHeight() * 0.65, 0);
        return clear(target.level(), eye, chest, true) ? chest : null;
    }

    public static Aim aim(Vec3 eye, Vec3 target, float fallbackYaw) {
        Vec3 to = target.subtract(eye);
        double horizontal = to.horizontalDistance();
        return new Aim(horizontal > 0.04 ? yaw(to) : fallbackYaw, (float) (Mth.atan2(-to.y, horizontal) * Mth.RAD_TO_DEG));
    }

    public static float yaw(Vec3 direction) {
        return (float) (Mth.atan2(-direction.x, direction.z) * Mth.RAD_TO_DEG);
    }

    /** Horizontal unit vector for a yaw in degrees. */
    public static Vec3 forward(float yaw) {
        return new Vec3(-Mth.sin(yaw * Mth.DEG_TO_RAD), 0, Mth.cos(yaw * Mth.DEG_TO_RAD));
    }

    public static <T extends Entity> T nearest(Class<T> type, Entity from, double radius, Predicate<? super T> filter) {
        Vec3 origin = from.position();
        return from.level().getEntitiesOfClass(type, AABB.ofSize(origin, radius * 2, radius * 2, radius * 2),
                e -> e != from && e.isAlive() && e.distanceToSqr(origin) <= radius * radius && filter.test(e))
            .stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(origin))).orElse(null);
    }

    public static Villager nearestVillager(Entity from, double radius) {
        return nearest(Villager.class, from, radius, v -> !v.isBaby());
    }

    /** Entities SCP-97 protects or never treats as hostile. */
    public static boolean friendly(Entity entity) {
        return entity instanceof Scp97Entity || entity instanceof ChildEntity || entity instanceof FireflyEntity
            || entity instanceof Villager;
    }

    public static boolean untouchable(Entity entity) {
        return entity instanceof Player player && (player.isSpectator() || player.isCreative());
    }
}
