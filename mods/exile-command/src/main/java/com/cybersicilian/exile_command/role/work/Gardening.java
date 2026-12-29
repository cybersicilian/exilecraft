package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile_command.compat.CoreWork;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * A garden's work as the world shows it (docs/townsfolk-jobs.md § Garden). A garden is what a player planted on the
 * painted ground; the gardener keeps it and never lays it out. Four things are picked, each by what it is:
 * <ul>
 *   <li>a <b>bed</b>: a ripe crop is cut and its cell resown from one seed of its own drops, in season;</li>
 *   <li>a <b>bush</b> ({@code #exile_command:garden/bushes}): a bush at its full age is picked back two ages, as a
 *       player picks a berry bush, and stands;</li>
 *   <li>a <b>gourd</b> ({@code #exile_command:garden/gourds}): a melon or pumpkin is taken and its stem left;</li>
 *   <li>a <b>stalk</b> ({@code #exile_command:garden/stalks}): cane, cactus or bamboo is cut above its lowest block.</li>
 * </ul>
 * Nothing else on the ground is touched, so flowers, paths and fences in a garden stay as they were laid.
 */
final class Gardening {
    static final TagKey<Block> BUSHES = tag("bushes"), GOURDS = tag("gourds"), STALKS = tag("stalks");
    /** Most blocks of one stalk cut in a stroke. */
    static final int TALLEST = 16;

    private Gardening() {}

    private static TagKey<Block> tag(String name) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("exile_command", "garden/" + name));
    }

    /** What stands ripe at a spot, if anything a gardener picks. */
    enum Ripe { BED, BUSH, GOURD, STALK }

    /** The next round of the garden for a gardener at {@code from}: every ripe spot, nearest first; empty with none. */
    static Optional<DistrictJob> next(ServerLevel level, Districts.District garden, BlockPos from) {
        List<BlockPos> ripe = new ArrayList<>();
        garden.cells.forEach((x, z) -> {
            if (!level.hasChunkAt(new BlockPos(x, 0, z))) return;
            BlockPos spot = spot(level, x, z);
            if (ripe(level, spot).isPresent()) ripe.add(spot);
        });
        if (ripe.isEmpty()) return Optional.empty();
        ripe.sort(Comparator.comparingDouble(p -> p.distSqr(from)));
        return Optional.of(new Round(garden, ripe));
    }

    /**
     * Where a cell's plant stands: the lowest block over its ground. A gourd or a cactus blocks movement, so the
     * heightmap sits on top of it; the walk down finds the plant's foot.
     */
    static BlockPos spot(ServerLevel level, int x, int z) {
        BlockPos p = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
        for (int n = 0; n < TALLEST; n++) {
            BlockState under = level.getBlockState(p.below());
            if (!under.is(GOURDS) && !under.is(STALKS)) break;
            p = p.below();
        }
        return p;
    }

    static Optional<Ripe> ripe(ServerLevel level, BlockPos spot) {
        BlockState s = level.getBlockState(spot);
        if (s.getBlock() instanceof CropBlock crop) return crop.isMaxAge(s) ? Optional.of(Ripe.BED) : Optional.empty();
        if (s.is(BUSHES)) return age(s).filter(a -> s.getValue(a) >= top(a)).map(a -> Ripe.BUSH);
        if (s.is(GOURDS)) return Optional.of(Ripe.GOURD);
        if (s.is(STALKS)) return level.getBlockState(spot.above()).is(s.getBlock()) ? Optional.of(Ripe.STALK) : Optional.empty();
        return Optional.empty();
    }

    /** A bush's {@code age} property, if it has one. */
    private static Optional<IntegerProperty> age(BlockState s) {
        for (Property<?> p : s.getProperties()) if (p instanceof IntegerProperty i && p.getName().equals("age")) return Optional.of(i);
        return Optional.empty();
    }

    private static int top(IntegerProperty age) {
        return age.getPossibleValues().stream().mapToInt(Integer::intValue).max().orElse(0);
    }

    /** One round: the ripe spots in walking order, each picked by what it shows when the gardener reaches it. */
    static final class Round extends DistrictJob {
        private final Districts.District garden;
        private final List<BlockPos> spots;
        private int next;

        Round(Districts.District garden, List<BlockPos> spots) {
            this.garden = garden;
            this.spots = spots;
        }

        @Override
        BlockPos at() {
            return spots.get(Math.min(next, spots.size() - 1));
        }

        @Override
        Stroke stroke(ServerLevel level, PathfinderMob hand) {
            if (next >= spots.size()) return Stroke.NONE;
            boolean worked = pick(level, spots.get(next++));
            if (next >= spots.size()) return worked ? Stroke.LAST : Stroke.NONE;
            return worked ? Stroke.MORE : stroke(level, hand);
        }

        private boolean pick(ServerLevel level, BlockPos spot) {
            Optional<Ripe> ripe = ripe(level, spot);
            if (ripe.isEmpty()) return false;   // picked since the round was planned
            BlockState s = level.getBlockState(spot);
            List<ItemStack> drops = new ArrayList<>();
            switch (ripe.get()) {
                case BED -> {
                    drops.addAll(Block.getDrops(s, level, spot, null));
                    if (!level.removeBlock(spot, false)) return false;
                    resow(level, spot, s.getBlock(), drops);
                }
                case BUSH -> {
                    IntegerProperty age = age(s).orElseThrow();
                    drops.addAll(Block.getDrops(s, level, spot, null));
                    int low = age.getPossibleValues().stream().mapToInt(Integer::intValue).min().orElse(0);
                    level.setBlockAndUpdate(spot, s.setValue(age, Math.max(low, top(age) - 2)));
                }
                case GOURD -> {
                    drops.addAll(Block.getDrops(s, level, spot, null));
                    level.removeBlock(spot, false);
                }
                case STALK -> {
                    BlockPos up = spot.above();
                    int height = 0;
                    while (height < TALLEST && level.getBlockState(up.above(height)).is(s.getBlock())) height++;
                    for (int n = height - 1; n >= 0; n--) {      // top down, so nothing falls loose
                        BlockPos cut = up.above(n);
                        drops.addAll(Block.getDrops(level.getBlockState(cut), level, cut, null));
                        level.removeBlock(cut, false);
                    }
                }
            }
            Optional<BlockPos> out = DistrictStock.outCrate(level, garden);
            units++;
            for (ItemStack d : drops) {
                if (d.isEmpty()) continue;
                made(d);
                DistrictStock.output(level, out, spot, d);
            }
            return true;
        }

        /** Resows a cut bed from one seed of its own drops, when the crop is in season and can stand there. */
        private static void resow(ServerLevel level, BlockPos spot, Block crop, List<ItemStack> drops) {
            BlockState young = crop.defaultBlockState();
            Item seed = crop.getCloneItemStack(level, spot, young).getItem();
            if (CoreWork.plantPinned(level, spot, young, seed)) return;
            if (!CoreWork.inSeason(level, spot, young) || !young.canSurvive(level, spot)) return;
            for (ItemStack d : drops) {
                if (d.isEmpty() || !d.is(seed)) continue;
                if (!level.setBlockAndUpdate(spot, young)) return;
                CoreWork.planted(level, spot, young, d.split(1));
                return;
            }
        }
    }
}
