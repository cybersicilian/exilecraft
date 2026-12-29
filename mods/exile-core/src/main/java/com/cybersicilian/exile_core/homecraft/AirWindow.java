package com.cybersicilian.exile_core.homecraft;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** RoomAirflow reads OPEN and FACING on *_window. The open leaf folds against the jamb. */
final class AirWindow extends HorizontalDirectionalBlock {
    private static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    private static final MapCodec<AirWindow> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.BOOL.fieldOf("glass").forGetter(b -> b.glass), propertiesCodec()).apply(i, AirWindow::new));
    private final boolean glass;

    AirWindow(boolean glass, Properties props) {
        super(props);
        this.glass = glass;
        registerDefaultState(defaultBlockState().setValue(OPEN, false).setValue(FACING, Direction.NORTH));
    }

    @Override protected MapCodec<AirWindow> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING, OPEN); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c) {
        return defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite());
    }

    @Override protected int getLightBlock(BlockState s, BlockGetter level, BlockPos pos) {
        return glass || s.getValue(OPEN) ? 0 : 15;
    }

    @Override protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        Direction d = s.getValue(FACING);
        if (!s.getValue(OPEN)) return d.getAxis() == Direction.Axis.Z
                ? box(0, 0, 6, 16, 16, 10) : box(6, 0, 0, 10, 16, 16);
        return switch (d) {
            case NORTH -> box(0, 0, 0, 3, 16, 16);
            case SOUTH -> box(13, 0, 0, 16, 16, 16);
            case EAST -> box(0, 0, 0, 16, 16, 3);
            default -> box(0, 0, 13, 16, 16, 16);
        };
    }

    @Override protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player p, BlockHitResult hit) {
        if (!level.isClientSide) {
            level.setBlockAndUpdate(pos, s.cycle(OPEN));
            level.playSound(null, pos, s.getValue(OPEN) ? SoundEvents.WOODEN_TRAPDOOR_CLOSE
                    : SoundEvents.WOODEN_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.6f, 1.2f);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
