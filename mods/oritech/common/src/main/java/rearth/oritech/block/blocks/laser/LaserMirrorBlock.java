package rearth.oritech.block.blocks.laser;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;
import rearth.oritech.block.entity.laser.LaserMirrorBlockEntity;
import rearth.oritech.init.TagContent;
import rearth.oritech.util.Cues;

/**
 * Laser Mirror (pack change 13, #1104): a beam that hits it leaves through its FACING side. Placed facing the side
 * you clicked; a wrench turns it to the next side. The path logic is {@code api/laser/LaserBeams}; the block entity
 * only remembers when it was last lit and where its beam went, so the client can draw the bent segment.
 *
 * <p>Switched (#1346, design-calls-power-tiers call 4): a mirror has a second face, {@link #SWITCHED}, which it uses
 * while a redstone or wiring signal reaches it ({@code POWERED}). The wrench turns whichever face is in use now, so a
 * player sets the second face by powering the mirror and wrenching it. Both faces start as the side clicked, so a
 * mirror nobody has set behaves as a plain one. One beam, one target: it is the beam's clutch, not a splitter.
 */
public class LaserMirrorBlock extends Block implements EntityBlock {
    
    /** The side the beam leaves by while the mirror is powered. */
    public static final DirectionProperty SWITCHED = DirectionProperty.create("switched", Direction.values());
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    
    public LaserMirrorBlock(Properties settings) {
        super(settings);
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.FACING, Direction.NORTH)
          .setValue(SWITCHED, Direction.NORTH).setValue(POWERED, false));
    }
    
    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.FACING, SWITCHED, POWERED);
    }
    
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        var face = ctx.getClickedFace();
        return defaultBlockState().setValue(BlockStateProperties.FACING, face).setValue(SWITCHED, face)
          .setValue(POWERED, ctx.getLevel().hasNeighborSignal(ctx.getClickedPos()));
    }
    
    /** The property holding the face in use: {@link #SWITCHED} while powered, else FACING. */
    private static DirectionProperty inUse(BlockState state) {
        return state.getValue(POWERED) ? SWITCHED : BlockStateProperties.FACING;
    }
    
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(TagContent.WRENCHES)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        var face = inUse(state);
        var next = Direction.values()[(state.getValue(face).ordinal() + 1) % Direction.values().length];
        if (!level.isClientSide) {
            level.setBlockAndUpdate(pos, state.setValue(face, next));
            Cues.stepped(player, next.ordinal());
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }
    
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor, BlockPos from, boolean moving) {
        if (level.isClientSide) return;
        var powered = level.hasNeighborSignal(pos);
        if (powered != state.getValue(POWERED)) level.setBlock(pos, state.setValue(POWERED, powered), Block.UPDATE_ALL);
    }
    
    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag options) {
        tooltip.add(Component.translatable("tooltip.oritech.laser_mirror").withStyle(ChatFormatting.GRAY));
    }
    
    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LaserMirrorBlockEntity(pos, state);
    }
    
    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level world, BlockState state, BlockEntityType<T> type) {
        return (world1, pos, state1, blockEntity) -> {
            if (blockEntity instanceof BlockEntityTicker ticker)
                ticker.tick(world1, pos, state1, blockEntity);
        };
    }
}
