package com.cybersicilian.exile_wilderness.block.mushroom;

import com.cybersicilian.exile.rules.mushroom.Flush;
import com.cybersicilian.exile.rules.mushroom.Species;
import com.cybersicilian.exile_core.sky.LocalSeasons;
import com.cybersicilian.exile_core.world.weather.Sky;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One species of woodland mushroom (#1776): threads in the leaf litter that put up caps in their season after rain
 * ({@link Flush}), by the season where they stand. Picking the caps leaves the threads to fruit again. A truffle's
 * threads are a block of earth ({@link WildMushrooms#TRUFFLE_EARTH}), the rest a small plant.
 */
public class WoodlandMushroomBlock extends Block {
    public static final IntegerProperty WET = IntegerProperty.create("wet", 0, Flush.SOAKED);
    public static final BooleanProperty FRUITING = BooleanProperty.create("fruiting");
    private static final VoxelShape THREADS = box(3, 0, 3, 13, 1, 13), CAPS = box(3, 0, 3, 13, 9, 13);

    private final Species species;

    public WoodlandMushroomBlock(Species species, Properties properties) {
        super(properties.randomTicks());
        this.species = species;
        registerDefaultState(defaultBlockState().setValue(WET, 0).setValue(FRUITING, false));
    }

    public Species species() { return species; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WET, FRUITING);
    }

    private boolean buried() { return species == Species.TRUFFLE; }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return buried() ? super.getShape(state, level, pos, context) : state.getValue(FRUITING) ? CAPS : THREADS;
    }

    /** Oysters grow on dead wood, the rest from soil; a truffle's earth lies anywhere. */
    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (buried()) return true;
        BlockState below = level.getBlockState(pos.below());
        return species == Species.OYSTER ? below.is(BlockTags.LOGS) : below.is(BlockTags.DIRT);
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.core.Direction dir, BlockState neighbour,
            net.minecraft.world.level.LevelAccessor level, BlockPos pos, BlockPos from) {
        return canSurvive(state, level, pos) ? state : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        BlockPos open = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, pos);
        Flush.State next = Flush.next(new Flush.State(state.getValue(WET), state.getValue(FRUITING)), species,
                LocalSeasons.at(level, pos).season(), Sky.precipitating(level, open), random.nextDouble());
        BlockState now = state.setValue(WET, next.wet()).setValue(FRUITING, next.fruiting());
        if (now != state) level.setBlock(pos, now, Block.UPDATE_CLIENTS);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (buried() || !state.getValue(FRUITING)) return InteractionResult.PASS;
        if (level instanceof ServerLevel server) {
            popResource(server, pos, new ItemStack(WildMushrooms.item(species), 1 + server.random.nextInt(2)));
            server.setBlock(pos, state.setValue(FRUITING, false).setValue(WET, 0), Block.UPDATE_ALL);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
