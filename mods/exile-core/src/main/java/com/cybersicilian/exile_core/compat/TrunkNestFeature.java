package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.ExileCore;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The feature type {@code exile_core:trunk_nest} (#1312): sets a nest block down at the foot of a tree trunk that
 * already stands there, so a nest that a static tree's decorator used to place survives the trees becoming Dynamic
 * Trees. Species' birted birch carried birt dwellings in its trunk; with every wild birch a Dynamic Trees birch (#812)
 * the dwelling stands on the ground against the birch's foot instead, its opening turned away from the trunk. Placing
 * it in the trunk would cut the tree in two (Dynamic Trees fells and rots a tree along its branch blocks).
 *
 * <pre>{"type": "exile_core:trunk_nest", "config": {"trunk": "dynamictrees:birch_branch",
 *   "nest": {"Name": "species:birt_dwelling"}, "radius": 6, "block_entity": {"Birts": [...]}}}</pre>
 *
 * <p>Placed after the trees ({@code top_layer_modification}), it looks within {@code radius} blocks across (1 to 8,
 * default 6) and from 4 below to 8 above its origin for the lowest block of a {@code trunk} (a trunk block with no
 * trunk block under it), nearest first, and puts the nest beside it on sturdy dry ground with open air in front. A nest
 * with a horizontal {@code facing} faces out. {@code block_entity}, when given, is loaded into the nest's block entity
 * (its occupants: Species' dwelling keeps its birts under {@code Birts}). No trunk near, no nest.
 */
public final class TrunkNestFeature extends Feature<TrunkNestFeature.Config> {
    public record Config(HolderSet<Block> trunk, BlockState nest, int radius, Optional<CompoundTag> blockEntity)
            implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(i -> i.group(
                RegistryCodecs.homogeneousList(Registries.BLOCK).fieldOf("trunk").forGetter(Config::trunk),
                BlockState.CODEC.fieldOf("nest").forGetter(Config::nest),
                Codec.intRange(1, 8).optionalFieldOf("radius", 6).forGetter(Config::radius),
                CompoundTag.CODEC.optionalFieldOf("block_entity").forGetter(Config::blockEntity)).apply(i, Config::new));
    }

    private static final int BELOW = 4;
    private static final int ABOVE = 8;

    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, ExileCore.MODID);
    public static final DeferredHolder<Feature<?>, TrunkNestFeature> TRUNK_NEST = FEATURES.register("trunk_nest", TrunkNestFeature::new);

    private TrunkNestFeature() {
        super(Config.CODEC);
    }

    /** Called once from {@link ExileCompat#init}. */
    static void register(IEventBus modBus) {
        FEATURES.register(modBus);
    }

    @Override
    public boolean place(FeaturePlaceContext<Config> context) {
        Config c = context.config();
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        BlockPos origin = context.origin();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int ring = 0; ring <= c.radius(); ring++) {
            for (int x = -ring; x <= ring; x++) {
                for (int z = -ring; z <= ring; z++) {
                    if (Math.max(Math.abs(x), Math.abs(z)) != ring) continue;
                    for (int y = -BELOW; y <= ABOVE; y++) {
                        at.setWithOffset(origin, x, y, z);
                        if (!isTrunk(level, at, c) || isTrunk(level, at.below(), c)) continue;
                        if (nestBeside(level, at.immutable(), c, random)) return true;
                        break;   // this column's trunk foot has no room; try the next column
                    }
                }
            }
        }
        return false;
    }

    private static boolean isTrunk(WorldGenLevel level, BlockPos pos, Config c) {
        return level.getBlockState(pos).is(c.trunk());
    }

    /** The nest on a free side of the trunk's foot, facing out; false when no side has room. */
    private static boolean nestBeside(WorldGenLevel level, BlockPos foot, Config c, RandomSource random) {
        for (Direction d : Direction.Plane.HORIZONTAL.shuffledCopy(random)) {
            BlockPos p = foot.relative(d);
            BlockPos below = p.below();
            BlockPos front = p.relative(d);
            if (!level.getBlockState(p).canBeReplaced() || !level.getFluidState(p).isEmpty()
                    || !level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)
                    || !level.getBlockState(front).canBeReplaced()) {
                continue;
            }
            BlockState nest = c.nest().hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                    ? c.nest().setValue(BlockStateProperties.HORIZONTAL_FACING, d) : c.nest();
            level.setBlock(p, nest, Block.UPDATE_CLIENTS);
            c.blockEntity().ifPresent(tag -> fill(level, p, tag));
            return true;
        }
        return false;
    }

    private static void fill(WorldGenLevel level, BlockPos p, CompoundTag tag) {
        BlockEntity be = level.getBlockEntity(p);
        if (be != null) be.loadWithComponents(tag.copy(), level.registryAccess());
    }
}
