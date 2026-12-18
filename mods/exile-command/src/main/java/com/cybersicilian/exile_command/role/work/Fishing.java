package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.district.Districts;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/**
 * A fishery's work as the world shows it (docs/townsfolk-jobs.md § Fishery). A fishery is painted over a shore: its
 * cells of open water are where the fish are, and a fisher stands on a dry cell beside one, rod in hand, and waits for
 * a bite. Each bite lands one catch from the fishing loot table's fish, into the fishery's out crate (else on the bank
 * for the haulers). Frozen water has no cells, so a fishery rests under ice.
 */
final class Fishing {
    /** What a fisher lands: fish only. Treasure and junk stay a player's luck. */
    static final ResourceKey<LootTable> LOOT = BuiltInLootTables.FISHING_FISH;
    /** Ticks a level 1 fisher waits for a bite at the least, the ticks each level takes off, and the fastest wait. */
    static final int WAIT = 600, PER_LEVEL = 4, FASTEST = 160;
    /** The random ticks added to every wait, so two fishers on one bank don't strike together. */
    static final int SPREAD = 240;
    /** A fishery needs this many cells of open water before anyone casts into it. */
    static final int LEAST_WATER = 4;

    private Fishing() {}

    /** The next cast for a fisher at {@code from}: the nearest dry cell beside the fishery's water; empty with none. */
    static Optional<DistrictJob> next(ServerLevel level, Districts.District fishery, int tradeLevel, BlockPos from) {
        int[] water = {0};
        BlockPos[] best = new BlockPos[2];   // where to stand, and the water cast into
        double[] nearest = {Double.MAX_VALUE};
        fishery.cells.forEach((x, z) -> {
            if (!level.hasChunkAt(new BlockPos(x, 0, z))) return;
            BlockPos top = top(level, x, z);
            if (water(level, top)) {
                water[0]++;
                return;
            }
            if (!standable(level, top)) return;
            double d = top.distSqr(from);
            if (d >= nearest[0]) return;
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos beside = top(level, x + side.getStepX(), z + side.getStepZ());
                if (water(level, beside) && Math.abs(beside.getY() - top.getY()) <= 2) {
                    nearest[0] = d;
                    best[0] = top;
                    best[1] = beside.below();
                    return;
                }
            }
        });
        if (best[0] == null || water[0] < LEAST_WATER) return Optional.empty();
        int wait = Math.max(FASTEST, WAIT - PER_LEVEL * tradeLevel) + level.random.nextInt(SPREAD);
        return Optional.of(new Cast(fishery, best[0], best[1], wait));
    }

    /** The first open block over a column: above its ground, or above its water's surface. */
    private static BlockPos top(ServerLevel level, int x, int z) {
        return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
    }

    /** Whether the column under {@code top} ends in open water. */
    private static boolean water(ServerLevel level, BlockPos top) {
        return level.getFluidState(top.below()).is(FluidTags.WATER) && level.getBlockState(top).isAir();
    }

    /** Dry, solid ground with room to stand, and not a crate's lid. */
    private static boolean standable(ServerLevel level, BlockPos top) {
        BlockPos ground = top.below();
        return level.getBlockState(ground).isSolidRender(level, ground) && level.getBlockEntity(ground) == null
                && level.getBlockState(top).isAir() && level.getBlockState(top.above()).isAir();
    }

    /** One cast: the fisher stands and watches the water until the bite, then lands the catch. */
    static final class Cast extends DistrictJob {
        private final Districts.District fishery;
        private final BlockPos stand, water;
        private int wait;

        Cast(Districts.District fishery, BlockPos stand, BlockPos water, int wait) {
            this.fishery = fishery;
            this.stand = stand;
            this.water = water;
            this.wait = wait;
        }

        @Override
        BlockPos at() {
            return stand;
        }

        /**
         * Waiting is no stroke ({@link Stroke#WALK}: nothing swung, nothing worn, asked again next tick), so a rod
         * wears a point a catch, as a player's does, and not a point a moment.
         */
        @Override
        Stroke stroke(ServerLevel level, PathfinderMob hand) {
            if (!level.getFluidState(water).is(FluidTags.WATER)) return Stroke.NONE;   // drained or frozen since
            Vec3 surface = Vec3.atCenterOf(water).add(0, 0.5, 0);
            hand.getLookControl().setLookAt(surface.x, surface.y, surface.z);
            if (--wait > 0) {
                if (wait % 40 == 0) level.sendParticles(ParticleTypes.FISHING, surface.x, surface.y, surface.z, 2, 0.3, 0, 0.3, 0.01);
                return Stroke.WALK;
            }
            LootParams params = new LootParams.Builder(level)
                    .withParameter(LootContextParams.ORIGIN, surface)
                    .withParameter(LootContextParams.TOOL, hand.getMainHandItem())
                    .withOptionalParameter(LootContextParams.THIS_ENTITY, hand)
                    .create(LootContextParamSets.FISHING);
            List<ItemStack> caught = level.getServer().reloadableRegistries().getLootTable(LOOT).getRandomItems(params);
            level.playSound(null, water, SoundEvents.FISHING_BOBBER_SPLASH, SoundSource.NEUTRAL, 0.4f, 1.0f);
            level.sendParticles(ParticleTypes.SPLASH, surface.x, surface.y, surface.z, 8, 0.2, 0.1, 0.2, 0.05);
            Optional<BlockPos> out = DistrictStock.outCrate(level, fishery);
            for (ItemStack fish : caught) {
                if (fish.isEmpty()) continue;
                units++;
                made(fish);
                DistrictStock.output(level, out, stand, fish);
            }
            return Stroke.LAST;
        }
    }
}
