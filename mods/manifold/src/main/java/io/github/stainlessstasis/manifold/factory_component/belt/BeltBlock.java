package io.github.stainlessstasis.manifold.factory_component.belt;

import io.github.stainlessstasis.manifold.util.Cues;

import io.github.stainlessstasis.manifold.factory_component.AbstractFactoryBlock;
import io.github.stainlessstasis.manifold.factory_component.Laneable;
import io.github.stainlessstasis.manifold.factory.FactoryLinking;
import io.github.stainlessstasis.manifold.factory.FactoryNetwork;
import io.github.stainlessstasis.manifold.registry.ManifoldBlockEntities;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.NotNull;

public class BeltBlock extends AbstractFactoryBlock implements Laneable {
    public static final EnumProperty<BeltShape> SHAPE = EnumProperty.create("shape", BeltShape.class);
    public static final BooleanProperty REVERSED = BooleanProperty.create("reversed");

    public static final MapCodec<BeltBlock> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    Codec.DOUBLE.fieldOf("speed").forGetter(BeltBlock::getSpeed),
                    propertiesCodec()
            ).apply(instance, (speed, properties) -> new BeltBlock(properties, speed))
    );

    private final double speed;

    public BeltBlock(Properties properties, double speed) {
        super(properties);
        this.speed = speed;
        registerDefaultState(defaultBlockState().setValue(SHAPE, BeltShape.NORTH_SOUTH).setValue(REVERSED, false));
    }

    @Override
    protected @NotNull MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SHAPE, REVERSED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BeltShape shape = BeltShapeSolver.computeShapeForPlacement(level, pos, context);
        boolean reversed = BeltShapeSolver.computeReversedForPlacement(level, pos, shape, context);
        return defaultBlockState().setValue(SHAPE, shape).setValue(REVERSED, reversed);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        return new BeltBlockEntity(ManifoldBlockEntities.BELT.get(), pos, state);
    }

    /**
     * Click to flip which end is input vs output
     */
    @Override
    protected @NotNull InteractionResult useWithoutItem(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull Player player, @NotNull BlockHitResult hitResult) {
        //noinspection DataFlowIssue - gamemode is nullable but should not be null here
        if ((!player.isCreative() && !player.isSpectator())) {
            return InteractionResult.PASS;
        }

        if (level instanceof ServerLevel serverLevel) {
            boolean reversed = state.getValue(REVERSED);
            serverLevel.setBlock(pos, state.setValue(REVERSED, !reversed), Block.UPDATE_ALL);
            Cues.stepped(player, reversed ? 0 : 1); // creative: which way it runs is seen on the belt
            if (serverLevel.getBlockEntity(pos) instanceof BeltBlockEntity beltBE) {
                beltBE.relink(FactoryNetwork.get(serverLevel));
            }
            FactoryLinking.relinkNeighbors(serverLevel, pos);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void notifyNeighborChanged(BlockEntity blockEntity, ServerLevel level) {
        if (blockEntity instanceof BeltBlockEntity beltBE) beltBE.onNeighborChanged();
    }

    @Override
    protected void affectNeighborsAfterRemoval(@NotNull BlockState state, @NotNull ServerLevel level, @NotNull BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        FactoryNetwork network = FactoryNetwork.get(level);
        network.detachBeltBlock(level, GlobalPos.of(level.dimension(), pos), FactoryNetwork.NO_OP_PORT);
    }

    @Override
    public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(@NotNull Level level, @NotNull BlockState blockState, @NotNull BlockEntityType<T> type) {
        if (level.isClientSide()) {
            return (unused1, unused2, unused3, be) -> {
                if (be instanceof BeltBlockEntity beltBE) {
                    beltBE.clientTick(getSpeed());
                }
            };
        }

        return null;
    }

    @Override
    protected @NotNull VoxelShape getShape(@NotNull BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos, @NotNull CollisionContext context) {
        return BeltShapes.get(state.getValue(SHAPE));
    }

    public double getSpeed() {
        return speed;
    }
}