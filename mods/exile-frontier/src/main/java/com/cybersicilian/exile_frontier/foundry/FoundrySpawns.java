package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_frontier.foundry.FoundryData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * The Foundry keeps its own spawns, so its lit halls still fill with danger: every few seconds, for each player
 * inside its bounds, it tops the area up to a handful of guardians, deeper levels sending harder ones.
 *
 * <p>Who comes is data: {@link FoundrySpawnTable}, by level. The shipped roster is vanilla stand-ins until the
 * Foundry's own guardians land (#56). Guardians carry the {@code exile_frontier.foundry} tag.
 */
public final class FoundrySpawns {
    static final String TAG = "exile_frontier.foundry";
    static final int RADIUS = FoundryLabyrinth.SPAN;
    static final int CAP = 5;

    private FoundrySpawns() {
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD
                || level.getGameTime() % 80 != 0) {
            return;
        }
        FoundryData town = FoundryData.get(level.getServer());
        if (!town.foundryBuilt() || town.foundryTop() == town.foundryBottom()) {
            return;
        }
        for (ServerPlayer player : level.players()) {
            if (player.isCreative() || player.isSpectator()) {
                continue;
            }
            BlockPos at = player.blockPosition();
            if (Math.abs(at.getX()) > RADIUS || Math.abs(at.getZ()) > RADIUS
                    || at.getY() > town.foundryTop() || at.getY() < town.foundryBottom()) {
                continue;
            }
            int near = level.getEntitiesOfClass(Monster.class, player.getBoundingBox().inflate(32.0),
                    m -> m.getTags().contains(TAG)).size();
            if (near < CAP) {
                trySpawn(level, player, at, town);
            }
        }
    }

    private static void trySpawn(ServerLevel level, ServerPlayer player, BlockPos at, FoundryData town) {
        int keeperFloor = town.keeperPos().getY() - 1;
        boolean deep = at.getY() <= keeperFloor + 2;
        for (int attempt = 0; attempt < 10; attempt++) {
            double angle = level.random.nextDouble() * Math.PI * 2;
            int dist = 8 + level.random.nextInt(12);
            BlockPos p = at.offset((int) (Math.cos(angle) * dist), level.random.nextInt(5) - 2,
                    (int) (Math.sin(angle) * dist));
            if (!level.getBlockState(p).isAir() || !level.getBlockState(p.above()).isAir()
                    || !level.getBlockState(p.below()).isSolidRender(level, p.below())
                    || seen(level, player, p)) {
                continue;
            }
            EntityType<?> type = FoundrySpawnTable.pick(
                    deep ? FoundrySpawnTable.DEEP : FoundrySpawnTable.UPPER, level.random);
            if (type == null) {
                return;
            }
            Entity mob = type.spawn(level, p, MobSpawnType.STRUCTURE);
            if (mob != null) {
                mob.addTag(TAG);
            }
            return;
        }
    }

    /** Guardians appear out of sight, round a corner or behind a wall, never in plain view. */
    private static boolean seen(ServerLevel level, ServerPlayer player, BlockPos p) {
        Vec3 target = new Vec3(p.getX() + 0.5, p.getY() + 1.2, p.getZ() + 0.5);
        return level.clip(new ClipContext(player.getEyePosition(), target, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS;
    }
}
