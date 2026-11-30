package com.cybersicilian.exile.compat.extinguish;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A burning block put out: the source block's states, shape, sounds and drops, with no light, no flame particles and
 * its flame textures charred (tools/extinguish/gen_snuffed.py). An igniter relights it where flames can burn.
 *
 * <p>The twin copies the source's state properties, so {@link Block#withPropertiesOf} carries facing, hanging and
 * waterlogged across either way. Shape, survival and neighbour updates are answered by the source for the matching
 * state, so a snuffed wall torch still needs its wall and a snuffed lantern still hangs.
 */
public final class SnuffedBlock extends Block {
    /** The source whose properties {@link #createBlockStateDefinition} copies; set only while a twin is built. */
    private static final ThreadLocal<Block> BUILDING = new ThreadLocal<>();

    private final Block source;

    private SnuffedBlock(Block source) {
        super(Properties.ofFullCopy(source).lightLevel(state -> 0).lootFrom(() -> source));
        this.source = source;
        registerDefaultState(fromSource(source.defaultBlockState()));
    }

    static SnuffedBlock of(Block source) {
        BUILDING.set(source);
        try {
            return new SnuffedBlock(source);
        } finally {
            BUILDING.remove();
        }
    }

    public Block source() {
        return source;
    }

    /** The lit source state matching this snuffed state. */
    public BlockState toSource(BlockState state) {
        return source.withPropertiesOf(state);
    }

    /** The snuffed state matching a lit source state. */
    public BlockState fromSource(BlockState state) {
        return withPropertiesOf(state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        Block building = BUILDING.get();
        if (building != null) {
            builder.add(building.getStateDefinition().getProperties().toArray(Property<?>[]::new));
        }
    }

    @Override
    public MutableComponent getName() {
        return Component.translatable("block.exile_compat.snuffed", source.getName());
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(source.asItem());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return toSource(state).getShape(level, pos, context);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return toSource(state).getCollisionShape(level, pos, context);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return toSource(state).canSurvive(level, pos);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level,
                                     BlockPos pos, BlockPos neighbourPos) {
        BlockState updated = toSource(state).updateShape(direction, neighbour, level, pos, neighbourPos);
        return updated.is(source) ? fromSource(updated) : updated;
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return toSource(state).getFluidState();
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return fromSource(toSource(state).rotate(rotation));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return fromSource(toSource(state).mirror(mirror));
    }

    /** An igniter relights it, unless flames die here. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(Extinguishing.IGNITERS)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (Extinguishing.snuffsFlames(level, pos)) {
            if (level instanceof ServerLevel server) Extinguishing.fizzle(server, pos);
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!level.isClientSide) {
            level.setBlock(pos, toSource(state), Block.UPDATE_ALL_IMMEDIATE);
            level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1f,
                    level.getRandom().nextFloat() * 0.4f + 0.8f);
            if (stack.isDamageableItem()) {
                stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
            } else {
                stack.consume(1, player);
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }
}
