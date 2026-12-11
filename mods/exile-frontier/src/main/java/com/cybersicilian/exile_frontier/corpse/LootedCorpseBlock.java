package com.cybersicilian.exile_frontier.corpse;

import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.work.Step;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * A corpse that can be searched: a skeleton slumped where it fell, facing {@link #FACING}, its back to whatever it
 * leant on. Searched (used), it opens on what it carried, rolled from its loot table for each player apart, like a
 * Lootr chest ({@link LootedCorpseBlockEntity}). A structure places one with {@link #place}; it is scenery, so it
 * can't be broken and nothing bumps into it. Looked at, it shows the TAKE mark, so a player knows it can be searched
 * ({@link #tellAt}). The first one lies outside the Wake Library's door with an atlas.
 */
public class LootedCorpseBlock extends BaseEntityBlock implements Tell.Source {
    public static final MapCodec<LootedCorpseBlock> CODEC = simpleCodec(LootedCorpseBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 11, 14);

    public LootedCorpseBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH));
    }

    /** Lays a corpse at {@code at} facing {@code facing}, carrying a roll of {@code table} for each player. */
    public static void place(ServerLevel level, BlockPos at, Direction facing, ResourceKey<LootTable> table) {
        place(level, at, facing, table, null);
    }

    /**
     * The same, holding {@code keepsake} where it can be seen (in its lap) until each player takes it from their own
     * share; {@code table} should roll it.
     */
    public static void place(ServerLevel level, BlockPos at, Direction facing, ResourceKey<LootTable> table,
                             @Nullable net.minecraft.world.item.Item keepsake) {
        level.setBlock(at, com.cybersicilian.exile_frontier.registry.FrontierRegistries.LOOTED_CORPSE.get()
                .defaultBlockState().setValue(FACING, facing), Block.UPDATE_ALL);
        if (level.getBlockEntity(at) instanceof LootedCorpseBlockEntity corpse) {
            corpse.setLootTable(table);
            corpse.setKeepsake(keepsake);
        }
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED; // the skeleton is drawn by client.CorpseRenderer
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LootedCorpseBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof LootedCorpseBlockEntity corpse) {
            var share = corpse.shareOf(sp);
            sp.openMenu(new SimpleMenuProvider((id, inv, p) -> new ChestMenu(
                    net.minecraft.world.inventory.MenuType.GENERIC_9x1, id, inv, share, 1),
                    Component.translatable("block.exile_frontier.looted_corpse")));
            level.playSound(null, pos, SoundEvents.SKELETON_STEP, SoundSource.BLOCKS, 0.8f, 0.8f);
        }
        return InteractionResult.CONSUME;
    }

    /** Read at rest (cue/Tell): a corpse always says it can be searched, with the TAKE mark and no dial. */
    @Override
    public @Nullable Tell tellAt(ServerLevel level, BlockPos pos) {
        return Tell.Reading.of(null, new Step.Take(net.minecraft.world.item.ItemStack.EMPTY));
    }
}
