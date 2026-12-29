package com.cybersicilian.exile_wilderness.block;

import com.cybersicilian.exile_wilderness.world.RedwoodShape;
import com.mojang.serialization.MapCodec;
import java.util.Optional;
import net.minecraft.core.BlockPos;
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
 * one, three, five and seven select increasingly large Dynamic Trees species. Large squares take longer
 * and cannot be rushed with bone meal. The square selects one species for the whole planting.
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

    /** The Dynamic Trees species feature each square grows (#1374), when Exile Core registers it. */
    private static final ResourceKey<ConfiguredFeature<?, ?>> YOUNG = species("redwood");
    private static final ResourceKey<ConfiguredFeature<?, ?>> MATURE = species("mature_redwood");

    private static final ResourceKey<ConfiguredFeature<?, ?>> GREAT = species("great_redwood");
    private static final ResourceKey<ConfiguredFeature<?, ?>> ELDER = species("elder_redwood");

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

    private static boolean growTree(ServerLevel level, RandomSource random, BlockPos centre, int n) {
        var key = switch (n) {
            case 7 -> ELDER;
            case 5 -> GREAT;
            case 3 -> MATURE;
            default -> YOUNG;
        };
        if (net.neoforged.fml.ModList.get().isLoaded("dynamictrees")) {
            return level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE).getHolder(key)
                    .map(h -> h.value().place(level, level.getChunkSource().getGenerator(), random, centre)).orElse(false);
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
