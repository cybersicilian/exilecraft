package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile.rules.growth.VillageGrowth;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * What a town is known for, read once from the ground round its hall (Ian 2026-12-11, more variety; Millénaire's
 * village types, here from the land rather than a roll): a town on a lake or the sea fishes, one in the woods cuts
 * timber, one among bare rock and steep ground quarries, one on open flat grass farms and keeps flocks, one on sand
 * blows glass and lays brick. Growth weighs the specialty's trades as it weighs a trade the town is short of, so two
 * towns of one style and layout grow into different places: the lake town's fishery and smokehouse come early, the
 * hill town's quarry and masons'. Read on the first growth pass with the hall loaded and kept.
 */
final class Specialty {
    /** How far round the hall the ground is read, and the spacing of the columns read. */
    static final int REACH = 40, STEP = 4;

    /** Each specialty's trades (the blueprints' {@code trades}). */
    static final Map<String, Set<String>> TRADES = Map.of(
            "fishing", Set.of("fisher", "cook"),
            "timber", Set.of("woodcutter", "builder"),
            "quarry", Set.of("miner", "mason"),
            "farming", Set.of("farmer", "shepherd", "butcher"),
            "sand", Set.of("glassblower", "mason"),
            "market", Set.of("tailor", "smith", "brewer"));

    private Specialty() {
    }

    /** The town's needs with its specialty's trades among the short ones. */
    static VillageGrowth.Needs needs(TownBuilds.Town t, VillageGrowth.Needs needs) {
        Set<String> more = t.specialty == null ? Set.of() : TRADES.getOrDefault(t.specialty, Set.of());
        if (more.isEmpty()) return needs;
        Set<String> trades = new HashSet<>(needs.shortTrades());
        trades.addAll(more);
        return new VillageGrowth.Needs(needs.bedroomsShort(), Set.copyOf(trades));
    }

    /** Reads a town's specialty from the ground round {@code hall}, if it has none yet; true when it was set. */
    static boolean read(ServerLevel level, TownBuilds.Town t, BlockPos hall) {
        if (t.specialty != null) return false;
        int water = 0, wood = 0, rock = 0, sand = 0, grass = 0, n = 0, lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        for (int dx = -REACH; dx <= REACH; dx += STEP) {
            for (int dz = -REACH; dz <= REACH; dz += STEP) {
                BlockPos col = hall.offset(dx, 0, dz);
                if (!level.isLoaded(col)) continue;
                BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, col).below();
                BlockPos ground = level.getHeightmapPos(Heightmap.Types.OCEAN_FLOOR, col).below();
                BlockState at = level.getBlockState(top), floor = level.getBlockState(ground);
                n++;
                lo = Math.min(lo, ground.getY());
                hi = Math.max(hi, ground.getY());
                if (!level.getFluidState(top).isEmpty() && top.getY() > ground.getY()) water++;
                else if (at.is(BlockTags.LEAVES) || at.is(BlockTags.LOGS)) wood++;
                else if (floor.is(BlockTags.SAND)) sand++;
                else if (floor.is(BlockTags.BASE_STONE_OVERWORLD) || floor.is(net.minecraft.world.level.block.Blocks.GRAVEL)) rock++;
                else if (floor.is(BlockTags.DIRT)) grass++;
            }
        }
        if (n < 8) return false; // too little of it loaded to say: read again next pass
        t.specialty = choose(water, wood, rock, sand, grass, n, hi - lo);
        return true;
    }

    /** The specialty from the counts of {@code n} columns read and the ground's rise; pure, for the tests. */
    static String choose(int water, int wood, int rock, int sand, int grass, int n, int rise) {
        if (water * 4 >= n) return "fishing";
        if (rock * 4 >= n || rise >= 24) return "quarry";
        if (sand * 3 >= n) return "sand";
        if (wood * 3 >= n) return "timber";
        if (grass * 2 >= n && rise <= 8) return "farming";
        return "market";
    }

    /** Every specialty, for the Ledger and the docs. */
    static List<String> all() {
        return List.copyOf(new java.util.TreeSet<>(TRADES.keySet()));
    }
}
