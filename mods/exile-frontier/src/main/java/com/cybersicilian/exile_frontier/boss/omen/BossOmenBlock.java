package com.cybersicilian.exile_frontier.boss.omen;

import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * The block under a boss omen ({@link BossOmenBlockEntity}): nothing of its own to see or bump into, only the boss it
 * shows, standing on it and facing the way it was placed (toward whoever placed it). Its outline shows to a player
 * holding an omen, as a light block's does. A redstone pulse plays the summon again. A builder's piece: unbreakable in
 * survival, no drops, hidden from the Ledger.
 */
public class BossOmenBlock extends BaseEntityBlock {
    public static final MapCodec<BossOmenBlock> CODEC = simpleCodec(BossOmenBlock::new);
    /** The way the boss faces. */
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    public BossOmenBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POWERED, false));
    }

    /** The omen of {@code boss}, as the creative tab holds it: placed, it shows that boss. */
    public static ItemStack stack(EntityType<?> boss) {
        ItemStack stack = new ItemStack(FrontierRegistries.BOSS_OMEN_ITEM.get());
        CompoundTag tag = new CompoundTag();
        tag.putString(BossOmenBlockEntity.BOSS, BuiltInRegistries.ENTITY_TYPE.getKey(boss).toString());
        BlockEntity.addEntityType(tag, FrontierRegistries.BOSS_OMEN_ENTITY.get());
        stack.set(DataComponents.BLOCK_ENTITY_DATA, CustomData.of(tag));
        stack.set(DataComponents.ITEM_NAME,
                Component.translatable("block.exile_frontier.boss_omen.of", boss.getDescription()));
        return stack;
    }

    /** The boss an omen stack shows, or null for a plain one. */
    public static @Nullable EntityType<?> boss(ItemStack stack) {
        CustomData data = stack.get(DataComponents.BLOCK_ENTITY_DATA);
        if (data == null || !data.contains(BossOmenBlockEntity.BOSS)) return null;
        ResourceLocation id = ResourceLocation.tryParse(data.copyTag().getString(BossOmenBlockEntity.BOSS));
        return id == null ? null : BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, POWERED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite())
                .setValue(POWERED, ctx.getLevel().hasNeighborSignal(ctx.getClickedPos()));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return ctx.isHoldingItem(FrontierRegistries.BOSS_OMEN_ITEM.get()) ? Shapes.block() : Shapes.empty();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return Shapes.empty();
    }

    /** A rising redstone edge plays the summon again, on every client that sees the omen. */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block from, BlockPos fromPos,
            boolean moved) {
        boolean powered = level.hasNeighborSignal(pos);
        if (level.isClientSide || powered == state.getValue(POWERED)) return;
        level.setBlock(pos, state.setValue(POWERED, powered), Block.UPDATE_CLIENTS);
        if (powered) level.blockEvent(pos, this, BossOmenBlockEntity.REPLAY, 0);
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        EntityType<?> boss = level.getBlockEntity(pos) instanceof BossOmenBlockEntity omen ? omen.boss() : null;
        return boss == null ? super.getCloneItemStack(level, pos, state) : stack(boss);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BossOmenBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        return level.isClientSide
                ? createTickerHelper(type, FrontierRegistries.BOSS_OMEN_ENTITY.get(), BossOmenBlockEntity::clientTick)
                : null;
    }
}
