package com.cybersicilian.exile_core.pottery;

import com.cybersicilian.exile_core.part.Waits;
import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A fired crucible (By hand tab: first metal). Set it on a lit fire (a campfire, or a burning pit kiln) and drop in
 * native copper, copper nuggets or ore bits by using them on it: they melt one by one into molten metal, up to four
 * ingots' worth. With an empty hand, use its mouth (the top) to look in and see what it holds, or take it by its
 * side to lift it, metal and all, and pour it into a clay mould on the ground (#1842: where you take hold of it, not
 * a sneak mode). Its parts go by the face you use, since it sits down into its fire by {@link #seat}.
 *
 * <p>Set on a heat source lower than a block (a campfire is 7 px tall), it sits down onto it instead of floating over
 * it: its shape and its drawing ({@code PotteryRenderers.Crucible}) drop by {@link #seat}. The pot is drawn by its
 * renderer, so it can sit in the fire, show the metal rising and the pieces still melting.
 */
public class CrucibleBlock extends BaseEntityBlock {
    public static final MapCodec<CrucibleBlock> CODEC = simpleCodec(CrucibleBlock::new);
    /** By how many pixels it has sat down, 0 to 15. */
    private static final VoxelShape[] SHAPES = new VoxelShape[16];
    static {
        // Two raised ears remain easy to grab from above even with the pot sunk into a campfire.
        for (int d = 0; d < SHAPES.length; d++) {
            SHAPES[d] = Shapes.or(box(4, -d, 4, 12, 8 - d, 12),
                    box(2, 6 - d, 6, 4, 11 - d, 10), box(12, 6 - d, 6, 14, 11 - d, 10));
        }
    }

    public CrucibleBlock(Properties props) { super(props); }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.ENTITYBLOCK_ANIMATED; }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPES[seat(level, pos)];
    }

    /**
     * How far, in pixels, the crucible sits down into the heat source under it: to that block's top, so it rests on a
     * campfire's logs or a pit kiln's fuel. Nothing but a heat source lowers it.
     */
    public static int seat(BlockGetter level, BlockPos pos) {
        BlockPos at = pos.below();
        BlockState below = level.getBlockState(at);
        if (!below.is(PotteryRegistry.CRUCIBLE_HEAT)) return 0;
        VoxelShape shape = below.getShape(level, at);
        double top = shape.isEmpty() ? 0 : shape.max(net.minecraft.core.Direction.Axis.Y);
        return net.minecraft.util.Mth.clamp((int) Math.round((1 - top) * 16), 0, SHAPES.length - 1);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new CrucibleBlockEntity(pos, state); }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, PotteryRegistry.CRUCIBLE_BE.get(), CrucibleBlockEntity::serverTick);
    }

    /** Over a lit heat source (campfires and kilns must be lit). */
    public static boolean heated(Level level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        if (!below.is(PotteryRegistry.CRUCIBLE_HEAT)) return false;
        return !below.hasProperty(BlockStateProperties.LIT) || below.getValue(BlockStateProperties.LIT);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide()) {
            return stack.getItem() instanceof net.minecraft.world.item.BlockItem
                    ? ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION : ItemInteractionResult.SUCCESS;
        }
        if (!(level.getBlockEntity(pos) instanceof CrucibleBlockEntity c) || PotteryTables.melting(stack) == null) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        c.addCharge((ServerPlayer) player, stack);
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof CrucibleBlockEntity c) || !(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
        // Default block interaction also runs for unrecognised held items. Never replace one with the pot.
        if (!sp.getMainHandItem().isEmpty()) {
            c.status(sp);
            return InteractionResult.CONSUME;
        }
        double x = hit.getLocation().x - pos.getX();
        if (hit.getDirection() == Direction.UP && x >= 0.25 && x <= 0.75) {   // mouth, between the ears
            c.status(sp);
            return InteractionResult.CONSUME;
        }
        // taken by the side, it lifts: the metal goes with it as item data, unmelted pieces back to the hand
        ItemStack charge = c.takeCharge();
        ItemStack item = new ItemStack(PotteryRegistry.CRUCIBLE_ITEM.get());
        Molten m = c.molten();
        if (m != null) item.set(PotteryRegistry.MOLTEN.get(), m);
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        // Occupy the selected slot first. Otherwise add() can put the solids there and the pot erases them.
        sp.setItemInHand(InteractionHand.MAIN_HAND, item);
        if (!charge.isEmpty() && !sp.getInventory().add(charge)) sp.drop(charge, false);
        level.playSound(null, pos, net.minecraft.sounds.SoundEvents.DECORATED_POT_PLACE,
                net.minecraft.sounds.SoundSource.BLOCKS, 0.55f, 1.25f);
        return InteractionResult.CONSUME;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && !level.isClientSide() && level.getBlockEntity(pos) instanceof CrucibleBlockEntity c) {
            ItemStack charge = c.takeCharge();
            if (!charge.isEmpty()) popResource(level, pos, charge);
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!(level.getBlockEntity(pos) instanceof CrucibleBlockEntity c) || c.amount() <= 0) return;
        if (c.charge().isEmpty() && heated(level, pos)) Waits.ready(level, pos.getX() + 0.5, pos.getY() + 0.6 - seat(level, pos) / 16.0, pos.getZ() + 0.5, 0.15, random);
        if (random.nextInt(4) != 0) return;
        level.addParticle(ParticleTypes.SMOKE, pos.getX() + 0.4 + random.nextDouble() * 0.2, pos.getY() + 0.55 - seat(level, pos) / 16.0,
                pos.getZ() + 0.4 + random.nextDouble() * 0.2, 0, 0.02, 0);
    }
}
