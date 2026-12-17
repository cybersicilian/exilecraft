package com.cybersicilian.exile_command.post;

import com.mojang.serialization.MapCodec;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The alarm bell (docs/invasions-and-defense.md, new pieces; #1907, #1922): a cast-iron bell hung from an oak arm on a
 * wall plate. Rung by hand, by an arrow, by a redstone pulse or by a guard who sees an invader, it calls its town to
 * arms ({@link Alarms#ring}): a toll heard across the town, everyone but the guards goes to shelter, the guards muster
 * at the bell, and every Command Post over the town shows the alarm at battle.
 */
public final class AlarmBellBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final MapCodec<AlarmBellBlock> CODEC = simpleCodec(AlarmBellBlock::new);
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    /** The bell facing north, its plate on the wall to the south: plate, arm and bell. */
    private static final double[][] NORTH = {{6, 8, 14, 10, 16, 16}, {7, 13, 5, 9, 15, 14}, {4, 1, 4, 12, 11, 12}};
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    static {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            VoxelShape s = Shapes.empty();
            for (double[] b : NORTH) s = Shapes.or(s, turned(b, d));
            SHAPES.put(d, s);
        }
    }

    public AlarmBellBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POWERED, false));
    }

    /** A box of the north-facing bell turned to face {@code d}, as the blockstate turns the model. */
    private static VoxelShape turned(double[] b, Direction d) {
        double x1 = b[0], z1 = b[2], x2 = b[3], z2 = b[5];
        return switch (d) {
            case EAST -> Block.box(16 - z2, b[1], x1, 16 - z1, b[4], x2);
            case SOUTH -> Block.box(16 - x2, b[1], 16 - z2, 16 - x1, b[4], 16 - z1);
            case WEST -> Block.box(z1, b[1], 16 - x2, z2, b[4], 16 - x1);
            default -> Block.box(x1, b[1], z1, x2, b[4], z2);
        };
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new AlarmBellBlockEntity(pos, state); }

    /** A toll reaches the block entity, which swings the bell. */
    @Override
    protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int value) {
        BlockEntity be = level.getBlockEntity(pos);
        return be != null && be.triggerEvent(id, value);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, POWERED);
    }

    /** Hung on the wall clicked, facing away from it; set on a floor or ceiling, it faces the player. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction face = ctx.getClickedFace();
        Direction facing = face.getAxis().isHorizontal() ? face : ctx.getHorizontalDirection().getOpposite();
        return defaultBlockState().setValue(FACING, facing).setValue(POWERED, ctx.getLevel().hasNeighborSignal(ctx.getClickedPos()));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server) Alarms.ring(server, pos, true); // a lure (#1912)
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onProjectileHit(Level level, BlockState state, BlockHitResult hit, Projectile projectile) {
        // A player's arrow at the bell is a lure arrow (#1912); a raider's stray one only rings it.
        if (level instanceof ServerLevel server) Alarms.ring(server, hit.getBlockPos(), projectile.getOwner() instanceof Player);
    }

    /** A wire rings it on the rising edge, as a vanilla bell. */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block from, BlockPos fromPos, boolean moving) {
        boolean power = level.hasNeighborSignal(pos);
        if (power == state.getValue(POWERED)) return;
        if (power && level instanceof ServerLevel server) Alarms.ring(server, pos, true);
        level.setBlock(pos, state.setValue(POWERED, power), Block.UPDATE_ALL);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        if (level instanceof ServerLevel server && !old.is(this)) AlarmBook.get(server).bell(pos, true);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (level instanceof ServerLevel server && !next.is(this)) AlarmBook.get(server).bell(pos, false);
        super.onRemove(state, level, pos, next, moving);
    }
}
