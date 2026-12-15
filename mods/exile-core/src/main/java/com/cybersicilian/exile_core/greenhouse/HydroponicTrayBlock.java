package com.cybersicilian.exile_core.greenhouse;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.util.TriState;

/**
 * A hydroponic tray (#2348): the greenhouse's Act 9 part, a shallow trough a crop stands in with no soil. A crop, a
 * stem or a tagged plant is planted on it as on farmland ({@link #canSustainPlant}); it grows only while the tray holds nutrient
 * ({@link #NUTRIENT}, doses), one dose a growth stage ({@link HydroponicTrays}). Doses come only from the nutrient
 * loop of a formed greenhouse sealed in vacuum ({@link HydroponicLoop}), so there is no soilless growing before the
 * Moon. An empty hand on a tray reads its doses.
 */
public final class HydroponicTrayBlock extends Block implements Tell.Source {
    /** Doses of nutrient the tray holds: water and the reclaimer's fertiliser, fed by the loop. */
    public static final int MAX = 8;
    public static final IntegerProperty NUTRIENT = IntegerProperty.create("nutrient", 0, MAX);
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 15, 16);

    public HydroponicTrayBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(NUTRIENT, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(NUTRIENT); }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHAPE; }

    @Override
    protected boolean useShapeForLightOcclusion(BlockState state) { return true; }

    /**
     * Crops, melon and pumpkin stems and the plants of {@link HydroponicTrays#PLANTS} stand in it from above, fed or
     * not; anything else asks as usual.
     */
    @Override
    public TriState canSustainPlant(BlockState state, BlockGetter level, BlockPos soilPosition, Direction facing, BlockState plant) {
        boolean stands = plant.getBlock() instanceof CropBlock || plant.getBlock() instanceof StemBlock || plant.is(HydroponicTrays.PLANTS);
        return facing == Direction.UP && stands ? TriState.TRUE : TriState.DEFAULT;
    }

    /** A fed tray counts as moist farmland in a crop's growth speed. */
    @Override
    public boolean isFertile(BlockState state, BlockGetter level, BlockPos pos) {
        return state.hasProperty(NUTRIENT) && state.getValue(NUTRIENT) > 0;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (player instanceof ServerPlayer sp)
            Cue.glance(sp, pos, Cue.Gauge.WATER, state.getValue(NUTRIENT) / (double) MAX, new ItemStack(this));
        return InteractionResult.CONSUME;
    }

    /** Read at rest while a player looks (cue/Tell, #2624): the tray shows its nutrient water, as a click shows. */
    @Override
    public Tell tellAt(net.minecraft.server.level.ServerLevel level, BlockPos pos) {
        return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.WATER, level.getBlockState(pos).getValue(NUTRIENT) / (double) MAX, new ItemStack(this)));
    }
}
