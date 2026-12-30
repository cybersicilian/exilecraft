package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.district.YardPlan;
import com.cybersicilian.exile_command.compat.CommonsBuilding;
import com.cybersicilian.exile_command.compat.CommonsRoles;
import com.cybersicilian.exile_command.compat.CommonsRoles.Home;
import com.cybersicilian.exile_command.compat.CoreRepairs;
import com.cybersicilian.exile_command.compat.CoreStores;
import com.cybersicilian.exile_command.role.PlanBook;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** A prospective public yard. Nothing is reserved or removed by a survey. */
public record YardSite(BlockPos corner, List<Stroke> work) {
    public record Stroke(BlockPos at, BlockState expected) {}
    private static final int SIDE = TownFixtures.YARD_SIDE + 2;
    private static final TagKey<Block> COVER = TagKey.create(Registries.BLOCK,
            ResourceLocation.parse("exile_command:yard_cover"));

    public static Optional<YardSite> find(ServerLevel level, Home home, Predicate<BlockPos> avoid) {
        if (!CommonsBuilding.pioneering(level, home.town()) || !CommonsBuilding.directed(level, home.town()))
            return Optional.empty();
        var t = TownBuilds.get(level).existing(home.town()).orElse(null);
        if (t == null || t.yard != null && !TownFixtures.needsSpace(level, home.town())) return Optional.empty();
        var town = Stamps.townAt(level, home.hall()).filter(v -> v.id().equals(home.town())).orElse(null);
        if (town == null || town.districts().largest(DistrictKind.STOCKPILE).isEmpty()) return Optional.empty();
        var ground = LiveGround.of(level, town);
        // Try every eligible flat patch before cutting even a single block of topsoil.
        for (int limit : new int[]{0, SIDE * SIDE / 2}) {
            var plot = TownFixtures.plot(level, t, town, t.yard != null, (x, z) ->
                    survey(level, home, ground, x, z, limit).filter(p -> !avoid.test(p.corner)));
            if (plot.isPresent()) return plot;
        }
        return Optional.empty();
    }

    static Optional<YardSite> survey(ServerLevel level, Home home, TownPlan.Ground ground,
                                      int x, int z, int maxCuts) {
        if (!TownPlan.dry(new Sites.Rect(x, z, x + SIDE, z + SIDE), ground, 1)) return Optional.empty();
        var floorHeight = YardPlan.grade(x, z, SIDE, maxCuts, ground::surface);
        if (floorHeight.isEmpty()) return Optional.empty();
        int low = floorHeight.getAsInt();
        if (Math.abs(low - home.hall().getY()) > TownGrowth.STORES - 2) return Optional.empty();
        var changes = new ArrayList<Stroke>();
        for (int i = x; i < x + SIDE; i++) for (int j = z; j < z + SIDE; j++) {
            var floor = new BlockPos(i, low - 1, j);
            if (!level.hasChunkAt(floor) || !level.getWorldBorder().isWithinBounds(floor)
                    || !CommonsRoles.townCenter(level, floor).filter(home.hall()::equals).isPresent()
                    || CommonsBuilding.protectedGround(level, floor) || !support(level, floor)) return Optional.empty();
            var at = new BlockPos(i, ground.surface(i, j), j);
            var cover = level.getBlockState(at);
            var above = level.getBlockState(at.above());
            if (!unclaimed(level, at) || !unclaimed(level, at.above())) return Optional.empty();
            if (!above.isAir() && !(cover.is(COVER) && above.is(cover.getBlock())
                    && cover.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                    && cover.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER
                    && above.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER))
                return Optional.empty();
            if (!cover.isAir()) {
                if (!cover.is(COVER)) return Optional.empty();
                changes.add(new Stroke(at, cover));
            }
            if (at.getY() > low) {
                var cut = level.getBlockState(at.below());
                if (!(cut.is(Blocks.GRASS_BLOCK) || cut.is(Blocks.DIRT)
                        || cut.is(Blocks.COARSE_DIRT) || cut.is(Blocks.PODZOL)) || !unclaimed(level, at.below()))
                    return Optional.empty();
                changes.add(new Stroke(at.below(), cut));
            }
        }
        return Optional.of(new YardSite(new BlockPos(x, low, z), List.copyOf(changes)));
    }

    private static boolean support(ServerLevel level, BlockPos floor) {
        var state = level.getBlockState(floor);
        return state.isSolidRender(level, floor) && unclaimed(level, floor);
    }

    private static boolean unclaimed(ServerLevel level, BlockPos p) {
        var state = level.getBlockState(p);
        return !state.hasBlockEntity() && state.getFluidState().isEmpty()
                && !CoreRepairs.claimed(level, p) && !CoreStores.publicPile(level, p)
                && PlanBook.get(level).at(p).isEmpty();
    }

    /** Re-read the paint, limits, claims, floors and both halves of a tall plant after the walk. */
    public boolean allows(ServerLevel level, Home home, Stroke next) {
        var town = Stamps.townAt(level, home.hall()).filter(v -> v.id().equals(home.town())).orElse(null);
        if (town == null || !CommonsBuilding.pioneering(level, home.town())) return false;
        var t = TownBuilds.get(level).existing(home.town()).orElse(null);
        if (t == null || t.yard != null && !TownFixtures.needsSpace(level, home.town())) return false;
        var ground = LiveGround.of(level, town);
        return TownFixtures.plot(level, t, town, t.yard != null, (x, z) -> x == corner.getX() && z == corner.getZ()
                ? survey(level, home, ground, x, z, SIDE * SIDE / 2) : Optional.<YardSite>empty())
                .filter(now -> now.corner.equals(corner) && now.work.contains(next)).isPresent();
    }
}
