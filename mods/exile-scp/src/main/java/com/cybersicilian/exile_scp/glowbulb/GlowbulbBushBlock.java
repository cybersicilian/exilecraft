package com.cybersicilian.exile_scp.glowbulb;

import com.cybersicilian.exile_scp.ScpRegistry;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The glowbulb plant (#1059, docs/exile-scp.md § Glowbulb): an echo-world bulb grown on soil, wild in the Quiet. It
 * ripens through four ages, glowing more as the bulb swells, in the dark as in the sun. Its one verb is the harvest:
 * using a ripe plant picks {@link GlowbulbRules#PICK_MIN} to {@link GlowbulbRules#PICK_MAX} bulbs and sets it back to
 * age 1 to grow again. A bulb planted on soil starts a new plant ({@link GlowbulbItem}).
 */
public class GlowbulbBushBlock extends BushBlock {
    public static final MapCodec<GlowbulbBushBlock> CODEC = simpleCodec(GlowbulbBushBlock::new);
    public static final IntegerProperty AGE = BlockStateProperties.AGE_3;
    private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 12, 13);

    public GlowbulbBushBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(AGE, 0));
    }

    @Override
    protected MapCodec<? extends BushBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(AGE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    protected boolean mayPlaceOn(BlockState ground, BlockGetter level, BlockPos pos) {
        return ground.is(BlockTags.DIRT) || ground.is(Blocks.FARMLAND);
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return state.getValue(AGE) < 3;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int age = state.getValue(AGE);
        if (age < 3 && random.nextInt(GlowbulbRules.GROW_ONE_IN) == 0) {
            level.setBlock(pos, state.setValue(AGE, age + 1), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(AGE) < 3) return InteractionResult.PASS;
        if (!level.isClientSide()) pick(level, pos, state);
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    /** Picks a ripe plant: bulbs pop out and it grows again from age 1. */
    public static void pick(Level level, BlockPos pos, BlockState state) {
        int n = GlowbulbRules.PICK_MIN + level.getRandom().nextInt(GlowbulbRules.PICK_MAX - GlowbulbRules.PICK_MIN + 1);
        popResource(level, pos, new ItemStack(ScpRegistry.GLOWBULB.get(), n));
        level.playSound(null, pos, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 1.0F,
                1.2F + level.getRandom().nextFloat() * 0.3F);
        level.setBlock(pos, state.setValue(AGE, 1), Block.UPDATE_CLIENTS);
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(ScpRegistry.GLOWBULB.get());
    }
}
