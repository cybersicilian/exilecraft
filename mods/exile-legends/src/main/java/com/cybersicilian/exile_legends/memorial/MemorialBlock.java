package com.cybersicilian.exile_legends.memorial;

import com.cybersicilian.exile_core.cue.Cue;
import com.mojang.serialization.MapCodec;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * A memorial: a freestanding stone or a plaque on a wall, carved with one Chronicle entry by a
 * {@link CarvingChiselItem}. Uncarved it is blank stone; once carved it stays carved. Use it empty-handed to read
 * what it says. {@code FACING} is the way its carved face looks; a plaque hangs on the block behind that face.
 */
public class MemorialBlock extends BaseEntityBlock {
    public static final MapCodec<MemorialBlock> STONE_CODEC = simpleCodec(p -> new MemorialBlock(false, p));
    public static final MapCodec<MemorialBlock> PLAQUE_CODEC = simpleCodec(p -> new MemorialBlock(true, p));
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty CARVED = BooleanProperty.create("carved");

    private static final Map<Direction, VoxelShape> STONE = new EnumMap<>(Direction.class);
    private static final Map<Direction, VoxelShape> PLAQUE = new EnumMap<>(Direction.class);

    static {
        // Built facing north (the carved face toward -z), then turned.
        for (Direction d : Direction.Plane.HORIZONTAL) {
            STONE.put(d, box(d, 3, 0, 6, 13, 14, 10));
            PLAQUE.put(d, box(d, 2, 3, 15, 14, 13, 16));
        }
    }

    private static VoxelShape box(Direction facing, double x0, double y0, double z0, double x1, double y1, double z1) {
        return switch (facing) {
            case SOUTH -> Block.box(16 - x1, y0, 16 - z1, 16 - x0, y1, 16 - z0);
            case EAST -> Block.box(16 - z1, y0, x0, 16 - z0, y1, x1);
            case WEST -> Block.box(z0, y0, 16 - x1, z1, y1, 16 - x0);
            default -> Block.box(x0, y0, z0, x1, y1, z1);
        };
    }

    private final boolean plaque;

    /** A plaque hangs flat on a wall; a stone stands on its own. */
    public boolean plaque() { return plaque; }

    public MemorialBlock(boolean plaque, Properties properties) {
        super(properties);
        this.plaque = plaque;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(CARVED, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return plaque ? PLAQUE_CODEC : STONE_CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, CARVED);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        if (!plaque) return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
        Direction face = context.getClickedFace();
        if (face.getAxis().isVertical()) face = context.getHorizontalDirection().getOpposite();
        BlockState state = defaultBlockState().setValue(FACING, face);
        return state.canSurvive(context.getLevel(), context.getClickedPos()) ? state : null;
    }

    /** A carved memorial set back down (its carving came with the item) shows as carved. */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable net.minecraft.world.entity.LivingEntity placer,
                            ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && stack.has(MemorialInit.CARVING.get())) {
            level.setBlock(pos, state.setValue(CARVED, true), Block.UPDATE_ALL);
        }
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (!plaque) return true;
        Direction facing = state.getValue(FACING);
        BlockPos behind = pos.relative(facing.getOpposite());
        return level.getBlockState(behind).isFaceSturdy(level, behind, facing);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level,
                                     BlockPos pos, BlockPos neighborPos) {
        if (plaque && dir == state.getValue(FACING).getOpposite() && !state.canSurvive(level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, dir, neighbor, level, pos, neighborPos);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return (plaque ? PLAQUE : STONE).get(state.getValue(FACING));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MemorialBlockEntity(pos, state);
    }

    /** A chisel goes on to the chisel's own use (cycling and carving live there, so sneak-use works too). */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof CarvingChiselItem) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    /** Empty-handed, read what it says. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty() || !(level.getBlockEntity(pos) instanceof MemorialBlockEntity be)) {
            return InteractionResult.PASS;
        }
        // the words are carved on its face (read by looking; the hand on it fixes them in mind); a blank stone asks for a carving chisel
        if (!(player instanceof net.minecraft.server.level.ServerPlayer sp)) return InteractionResult.sidedSuccess(level.isClientSide);
        if (be.carved()) com.cybersicilian.exile_core.history.History.read(sp, be.entryId());
        else {
            Cue.want(sp, pos, new net.minecraft.world.item.ItemStack(MemorialInit.CARVING_CHISEL.get()));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
