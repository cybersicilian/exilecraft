package com.cybersicilian.exile_wilderness.block.sky;

import com.mojang.serialization.MapCodec;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.CommonHooks;

/**
 * A sky crop (docs/sky-life.md): planted on farmland like any crop, it feeds on the mist of the high air, so it grows
 * at a watered crop's pace with no water near. Out of the sky, Exile Core's {@code world.SkyGround} (asked on
 * {@code CropGrowEvent.Pre}) holds it back, so the same plant on the ground below sits still. Its block tag says
 * where it grows: {@code #exile_core:crops/sky} (the Welkin, or the overworld from y 150) or {@code crops/welkin}.
 */
public class SkyCropBlock extends CropBlock {
    /** A watered crop's growth speed in a row of its kind (vanilla's moist-farmland figure). */
    static final float MIST_SPEED = 5.0f;

    private final Supplier<? extends Item> seeds;

    public SkyCropBlock(Supplier<? extends Item> seeds, Properties properties) {
        super(properties);
        this.seeds = seeds;
    }

    /** Sky crops are made in code ({@link SkyBlocks}); this codec only names the type and loses the seed. */
    public static final MapCodec<SkyCropBlock> CODEC = simpleCodec(p -> new SkyCropBlock(() -> Items.WHEAT_SEEDS, p));

    @Override
    public MapCodec<? extends CropBlock> codec() {
        return CODEC;
    }

    /**
     * A ripe stand also holds on bare soil (grass, dirt): that is how the crop grows wild on the islands, placed ripe
     * at generation. A seed sown there starts unripe, so it still wants farmland.
     */
    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (isMaxAge(state) && level.getBlockState(pos.below()).is(BlockTags.DIRT)) return true;
        return super.canSurvive(state, level, pos);
    }

    @Override
    protected ItemLike getBaseSeedId() {
        return seeds.get();
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!level.isAreaLoaded(pos, 1) || level.getRawBrightness(pos, 0) < 9) return;
        int age = getAge(state);
        if (age >= getMaxAge()) return;
        if (CommonHooks.canCropGrow(level, pos, state, random.nextInt((int) (25.0f / MIST_SPEED) + 1) == 0)) {
            level.setBlock(pos, getStateForAge(age + 1), 2);
            CommonHooks.fireCropGrowPost(level, pos, state);
        }
    }
}
