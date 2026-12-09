package com.cybersicilian.exile_frontier.galerider;

import com.cybersicilian.exile_core.world.SkyGround;
import com.cybersicilian.exile_core.world.weather.Sky;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Where Gale-riders are at home (#2702, docs/sky-life.md "Sky mobs"): wherever a thunderstorm is over a player near
 * floating ground. In the Welkin that is anywhere under a thunderhead ({@code WelkinSky}, installed as the Welkin's
 * {@link Sky} source); in the overworld it is a storm over a player high enough for the sky crops
 * ({@link SkyGround#skyward}: from the minor islands' level up) or under a minor island
 * ({@code exile_wilderness:minor_sky_island}, looked for over the player's column and {@link #NEAR} blocks round it).
 * Every {@link #EVERY} ticks each such player may draw one or two riders, {@link #DISTANCE} blocks off and
 * {@link #ABOVE} up, up to {@link #CAP} near them. They are wild: they leave when the storm passes over.
 */
final class GaleRiderSpawns {
    static final int EVERY = 200, CAP = 3, NEAR = 32;
    static final double CHANCE = 0.35, DISTANCE = 28.0, ABOVE = 16.0, COUNT_RANGE = 64.0;
    private static final ResourceKey<Level> WELKIN =
            ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("exile_wilderness", "welkin"));
    private static final ResourceKey<Structure> MINOR_ISLAND =
            ResourceKey.create(Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath("exile_wilderness", "minor_sky_island"));
    /** The heights minor islands float at (worldgen/structure/minor_sky_island.json, {@code level} 150 to 215). */
    private static final int[] ISLAND_Y = {160, 185, 210};

    private GaleRiderSpawns() {
    }

    static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % EVERY != 37) return;
        for (ServerLevel level : event.getServer().getAllLevels()) {
            if (level.getDifficulty() == Difficulty.PEACEFUL || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) continue;
            if (level.dimension() != Level.OVERWORLD && level.dimension() != WELKIN) continue;
            for (ServerPlayer player : level.players()) {
                if (!player.isSpectator() && atHome(level, player.blockPosition())) draw(level, player);
            }
        }
    }

    /** A thunderstorm over {@code pos}, near floating ground. */
    static boolean atHome(ServerLevel level, BlockPos pos) {
        if (!Sky.thunderingAt(level, pos)) return false;
        return level.dimension() == WELKIN || SkyGround.skyward(level, pos) || underIsland(level, pos);
    }

    private static boolean underIsland(ServerLevel level, BlockPos pos) {
        Optional<Structure> island = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getOptional(MINOR_ISLAND);
        if (island.isEmpty()) return false; // no Exile Wilderness: no minor islands
        for (int y : ISLAND_Y) {
            for (int[] d : new int[][]{{0, 0}, {NEAR, 0}, {-NEAR, 0}, {0, NEAR}, {0, -NEAR}}) {
                BlockPos at = new BlockPos(pos.getX() + d[0], y, pos.getZ() + d[1]);
                if (level.isLoaded(at) && level.structureManager().getStructureAt(at, island.get()).isValid()) return true;
            }
        }
        return false;
    }

    private static void draw(ServerLevel level, ServerPlayer player) {
        RandomSource random = level.getRandom();
        int near = level.getEntitiesOfClass(GaleRiderEntity.class, player.getBoundingBox().inflate(COUNT_RANGE)).size();
        if (near >= CAP || random.nextDouble() >= CHANCE) return;
        int count = Math.min(CAP - near, 1 + random.nextInt(2));
        double a = random.nextDouble() * Math.PI * 2.0;
        for (int i = 0; i < count; i++) {
            double x = player.getX() + Math.cos(a) * DISTANCE + random.nextGaussian() * 3.0;
            double z = player.getZ() + Math.sin(a) * DISTANCE + random.nextGaussian() * 3.0;
            double y = Math.min(player.getY() + ABOVE + random.nextInt(6), level.getMaxBuildHeight() - 4);
            GaleRiderEntity rider = GaleRiders.GALE_RIDER.get().create(level);
            if (rider == null) return;
            rider.moveTo(x, y, z, random.nextFloat() * 360.0F, 0.0F);
            if (!level.noCollision(rider) || !level.isLoaded(rider.blockPosition())) continue;
            EventHooks.finalizeMobSpawn(rider, level, level.getCurrentDifficultyAt(rider.blockPosition()), MobSpawnType.NATURAL, null);
            rider.markWild();
            level.addFreshEntity(rider);
        }
    }
}
