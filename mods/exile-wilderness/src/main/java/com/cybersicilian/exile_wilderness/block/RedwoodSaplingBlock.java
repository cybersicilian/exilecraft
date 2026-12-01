package com.cybersicilian.exile_wilderness.block;

import com.cybersicilian.exile_wilderness.world.RedwoodShape;
import com.mojang.serialization.MapCodec;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;

/**
 * A redwood sapling grows by the square of saplings it sits in, the bigger the square the bigger the tree:
 * one sapling a young redwood (1x1 trunk), 3x3 a mature one, 5x5 a great one, 7x7 a giant with a 7x7 trunk.
 * Big squares grow slowly and bone meal only helps up to 3x3, so a giant is a project, not a click.
 *
 * <p>Young and mature redwoods are Dynamic Trees species (#1374; Ian's split by size, #71): a single sapling or a 3x3
 * grows the configured feature {@code exile_core:species/redwood} or {@code exile_core:species/mature_redwood} (Exile
 * Core's {@code exile_core:species} feature, which grows the named species from its JoCodes, and falls back to our
 * static young or mature redwood without Dynamic Trees). Without Exile Core neither feature exists and the sapling grows
 * {@link RedwoodShape} as before. Great (5x5) and elder (7x7) redwoods are always ours. The species do not claim this
 * sapling as Dynamic Trees' primitive sapling, which would grow every sapling alone and break the squares.
 */
public class RedwoodSaplingBlock extends SaplingBlock {
    public static final MapCodec<RedwoodSaplingBlock> CODEC = simpleCodec(RedwoodSaplingBlock::new);
    private static final TreeGrower UNUSED = new TreeGrower("exile_wilderness_redwood", Optional.empty(), Optional.empty(), Optional.empty());

    public RedwoodSaplingBlock(Properties properties) {
        super(UNUSED, properties);
    }

    @Override
    public MapCodec<? extends SaplingBlock> codec() {
        return CODEC;
    }

    @Override
    public void advanceTree(ServerLevel level, BlockPos pos, BlockState state, RandomSource random) {
        if (state.getValue(STAGE) == 0) {
            level.setBlock(pos, state.cycle(STAGE), 4);
            return;
        }
        Square sq = square(level, pos);
        // A 5x5 waits about five times as long as a single sapling, a 7x7 about seven.
        if (sq.size() >= 5 && random.nextInt(sq.size()) != 0) {
            return;
        }
        grow(level, random, sq);
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return square(level, pos).size() <= 3 && random.nextFloat() < 0.45F;
    }

    /** The Dynamic Trees species feature a 1x1 or 3x3 square grows (#1374), when Exile Core registers it. */
    private static final ResourceKey<ConfiguredFeature<?, ?>> YOUNG = species("redwood");
    private static final ResourceKey<ConfiguredFeature<?, ?>> MATURE = species("mature_redwood");

    private static ResourceKey<ConfiguredFeature<?, ?>> species(String name) {
        return ResourceKey.create(Registries.CONFIGURED_FEATURE, ResourceLocation.fromNamespaceAndPath("exile_core", "species/" + name));
    }

    private void grow(ServerLevel level, RandomSource random, Square sq) {
        int n = sq.size();
        BlockPos centre = sq.corner().offset(n / 2, 0, n / 2);
        BlockState[] saved = new BlockState[n * n];
        for (int i = 0; i < n * n; i++) {
            BlockPos p = sq.corner().offset(i % n, 0, i / n);
            saved[i] = level.getBlockState(p);
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 4);
        }
        if (!growTree(level, random, centre, n)) {
            for (int i = 0; i < n * n; i++) {
                level.setBlock(sq.corner().offset(i % n, 0, i / n), saved[i], 4);
            }
        }
    }

    /** A living (Dynamic Trees) tree for 1x1 and 3x3 when its feature is registered, else {@link RedwoodShape}. */
    private static boolean growTree(ServerLevel level, RandomSource random, BlockPos centre, int n) {
        if (n <= 3) {
            Optional<Holder.Reference<ConfiguredFeature<?, ?>>> species = level.registryAccess()
                    .registryOrThrow(Registries.CONFIGURED_FEATURE).getHolder(n == 1 ? YOUNG : MATURE);
            if (species.isPresent()) {
                return species.get().value().place(level, level.getChunkSource().getGenerator(), random, centre);
            }
        }
        int[] h = RedwoodShape.heightRange(n);
        int height = h[0] + random.nextInt(h[1] - h[0] + 1);
        return RedwoodShape.grow(level, random, centre, n, height, false, false);
    }

    record Square(BlockPos corner, int size) {}

    /** The largest full square of redwood saplings (7, 5, 3 or 1 wide) that contains pos. */
    private Square square(Level level, BlockPos pos) {
        for (int n = 7; n >= 3; n -= 2) {
            for (int ox = 0; ox < n; ox++) {
                for (int oz = 0; oz < n; oz++) {
                    BlockPos corner = pos.offset(-ox, 0, -oz);
                    if (full(level, corner, n)) {
                        return new Square(corner, n);
                    }
                }
            }
        }
        return new Square(pos, 1);
    }

    private boolean full(Level level, BlockPos corner, int n) {
        for (int x = 0; x < n; x++) {
            for (int z = 0; z < n; z++) {
                if (!level.getBlockState(corner.offset(x, 0, z)).is(this)) {
                    return false;
                }
            }
        }
        return true;
    }
}
