package com.cybersicilian.exile_core.loot.find;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.work.Step;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * A find (docs/loot-finds.md): what a structure kept for a player, to search and take from, never a container. Used,
 * it opens on the player's own share, rolled from its loot table the first time they search it
 * ({@link FindBlockEntity}); nothing can be put in. It breaks only while sneaking, and comes apart: the breaker's
 * untaken share spills out with a little rubble (its block loot table), never the find itself. It has no item.
 */
public class FindBlock extends BaseEntityBlock implements Tell.Source {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    /** The four looks: what a find is made of, its shape and its sounds. */
    public enum Look {
        /** A battered crate of weathered planks, nailed shut: chests and barrels, by default. */
        CRATE("crate", MapColor.WOOD, SoundType.WOOD, Block.box(0, 0, 0, 16, 16, 16), SoundEvents.BARREL_OPEN),
        /** A slumped hide sack, tied at the neck: among bedding, wool and hay (camps, tents, holds). */
        SACK("sack", MapColor.COLOR_BROWN, SoundType.WOOL, Block.box(2, 0, 2, 14, 9, 14), SoundEvents.ARMOR_EQUIP_LEATHER.value()),
        /** A sealed clay urn: urns, amphorae and pots. */
        URN("urn", MapColor.TERRACOTTA_ORANGE, SoundType.DECORATED_POT, Block.box(3, 0, 3, 13, 12, 13), SoundEvents.DECORATED_POT_HIT),
        /** A low iron-bound coffer: shulker boxes, crypt chests and vaults of dressed stone. */
        COFFER("coffer", MapColor.COLOR_GRAY, SoundType.WOOD, Block.box(1, 0, 2, 15, 10, 14), SoundEvents.CHEST_OPEN);

        public final String id;
        final MapColor color;
        final SoundType sound;
        final VoxelShape shape;
        final VoxelShape turned;
        final SoundEvent open;

        Look(String id, MapColor color, SoundType sound, VoxelShape shape, SoundEvent open) {
            this.id = id;
            this.color = color;
            this.sound = sound;
            this.shape = shape;
            this.turned = Block.box(shape.min(Direction.Axis.Z) * 16, shape.min(Direction.Axis.Y) * 16, shape.min(Direction.Axis.X) * 16,
                    shape.max(Direction.Axis.Z) * 16, shape.max(Direction.Axis.Y) * 16, shape.max(Direction.Axis.X) * 16); // centred: a turn swaps x and z
            this.open = open;
        }
    }

    private final Look look;
    private final MapCodec<FindBlock> codec;

    public FindBlock(Look look, Properties properties) {
        super(properties);
        this.look = look;
        this.codec = simpleCodec(p -> new FindBlock(look, p));
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH));
    }

    public Look look() {
        return look;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return codec;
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
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return state.getValue(FACING).getAxis() == Direction.Axis.X ? look.turned : look.shape;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FindBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof FindBlockEntity find) {
            if (!find.holdsAnything()) {
                Cue.no(sp, pos, com.cybersicilian.exile_core.cue.Why.EMPTY); // set dressing: a dull knock, nothing inside
                return InteractionResult.CONSUME;
            }
            find.open(sp, getName());
            level.playSound(null, pos, look.open, SoundSource.BLOCKS, 0.7f, 0.9f + level.random.nextFloat() * 0.2f);
        }
        return InteractionResult.CONSUME;
    }

    /** Only a sneaking player can break a find (as Lootr's chests); standing, it doesn't give at all. */
    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return player.isShiftKeyDown() ? super.getDestroyProgress(state, player, level, pos) : 0f;
    }

    /** Coming apart, a find spills what its breaker hadn't taken; the rubble is its block loot table. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (player instanceof ServerPlayer sp && !sp.isCreative() && level.getBlockEntity(pos) instanceof FindBlockEntity find) {
            for (ItemStack stack : find.takeAll(sp)) {
                popResource(level, pos, stack);
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** Read at rest (cue/Tell): a find always says it can be searched, with the TAKE mark and no dial. */
    @Override
    public @Nullable Tell tellAt(ServerLevel level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof FindBlockEntity find && find.holdsAnything()
                ? Tell.Reading.of(null, new Step.Take(ItemStack.EMPTY)) : null;
    }
}
