package scp97.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import scp97.Content;

/** Puts at most one SCP-97 in each village, however far that one has wandered, near a player and on the surface. */
public final class VillageSpawner {
    private static final int INTERVAL = 100;
    private static final double VILLAGE_RADIUS = 72;

    private VillageSpawner() {}

    public static void tick(ServerLevel level) {
        if (level.dimension() != Level.OVERWORLD || level.getGameTime() % INTERVAL != 0
            || !level.getGameRules().get(GameRules.SPAWN_MOBS)) return;
        for (ServerPlayer player : level.players()) {
            if (!player.isSpectator() && level.isVillage(player.blockPosition())) trySpawn(level, player);
        }
    }

    private static void trySpawn(ServerLevel level, ServerPlayer player) {
        double angle = level.getRandom().nextDouble() * Mth.TWO_PI;
        double distance = Mth.lerp(level.getRandom().nextDouble(), 12, 46);
        BlockPos column = BlockPos.containing(player.getX() + Math.cos(angle) * distance, 0, player.getZ() + Math.sin(angle) * distance);
        if (!level.hasChunkAt(column)) return;
        BlockPos pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
        BlockPos ground = pos.below();
        if (!level.isVillage(pos) || !level.getFluidState(ground).isEmpty()
            || !level.getBlockState(ground).isFaceSturdy(level, ground, net.minecraft.core.Direction.UP)) return;
        Vec3 spot = Vec3.atBottomCenterOf(pos);
        if (!level.getEntities(Content.SCP_97, other -> other.home().subtract(spot).horizontalDistance() <= VILLAGE_RADIUS).isEmpty()) return;
        Scp97Entity entity = Content.SCP_97.create(level, EntitySpawnReason.NATURAL);
        if (entity == null) return;
        entity.settle(spot);
        entity.snapTo(spot.x, spot.y, spot.z, level.getRandom().nextFloat() * 360, 0);
        if (level.noCollision(entity) && Sight.nearestVillager(entity, 56) != null) level.addFreshEntity(entity);
    }
}
