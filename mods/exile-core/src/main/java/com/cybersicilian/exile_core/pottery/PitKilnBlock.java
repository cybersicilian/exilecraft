package com.cybersicilian.exile_core.pottery;

import com.cybersicilian.exile_core.part.Waits;
import com.cybersicilian.exile_core.fire.FuelTable;
import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import com.cybersicilian.exile_core.work.Worker;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A pit kiln (By hand tab): a one-block pit lined with non-flammable blocks. Sneak-use unfired pieces on its floor to
 * set them in (up to four), then pack it with kindling and anything that burns until it holds the energy the firing
 * needs ({@link PitKilnBlockEntity}; stages 1 to 3 show how full it is), and light it. It burns
 * for most of a day; rain puts it out (and the fuel is spent), and embers can catch nearby wood. When it burns down
 * the pieces are fired; take them out by hand, and the pit is left as ash.
 */
public class PitKilnBlock extends BaseEntityBlock {
    public static final MapCodec<PitKilnBlock> CODEC = simpleCodec(PitKilnBlock::new);
    /** Stages 0 to 3 are the fill level (empty, under half, half or more, ready); the names are the models'. */
    public static final int PIECES = 0, GRASS = 1, STICKS = 2, FUELLED = 3, BURNING = 4, FIRED = 5;
    public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 5);
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    private static final VoxelShape[] SHAPES = {
            box(0, 0, 0, 16, 4, 16), box(0, 0, 0, 16, 6, 16), box(0, 0, 0, 16, 9, 16),
            box(0, 0, 0, 16, 14, 16), box(0, 0, 0, 16, 14, 16), box(0, 0, 0, 16, 3, 16)};

    public PitKilnBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(STAGE, PIECES).setValue(LIT, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(STAGE, LIT); }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPES[state.getValue(STAGE)];
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new PitKilnBlockEntity(pos, state); }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide || !state.getValue(LIT) ? null
                : createTickerHelper(type, PotteryRegistry.PIT_KILN_BE.get(), PitKilnBlockEntity::serverTick);
    }

    /** Lined: every side and the floor is sturdy and won't burn. */
    /** The neighbours that keep the kiln from being lined (open, flammable or not solid), for pointing them out. */
    public static java.util.List<BlockPos> gaps(Level level, BlockPos pos) {
        java.util.List<BlockPos> out = new java.util.ArrayList<>();
        for (Direction d : Direction.values()) {
            if (d == Direction.UP) continue;
            BlockPos n = pos.relative(d);
            BlockState s = level.getBlockState(n);
            if (!s.isFaceSturdy(level, n, d.getOpposite()) || s.isFlammable(level, n, d.getOpposite())) out.add(n);
        }
        return out;
    }

    public static boolean lined(Level level, BlockPos pos) {
        for (Direction d : Direction.values()) {
            if (d == Direction.UP) continue;
            BlockPos n = pos.relative(d);
            BlockState s = level.getBlockState(n);
            if (!s.isFaceSturdy(level, n, d.getOpposite()) || s.isFlammable(level, n, d.getOpposite())) return false;
        }
        return true;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof PitKilnBlockEntity kiln)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        int stage = state.getValue(STAGE);
        // Fuel is energy: anything that burns goes in (FuelTable.burnable agrees on both sides: synced burn times
        // and tags); an igniter lights a ready kiln; a firable piece is set in before any fuel.
        boolean ignite = stage == FUELLED && stack.is(PotteryRegistry.IGNITERS);
        boolean piece = !ignite && stage == PIECES && !kiln.filled() && KilnRecipes.firable(level, stack, false)
                && !FuelTable.burnable(stack);
        boolean fuel = !ignite && !piece && stage <= FUELLED && FuelTable.burnable(stack);
        if (!ignite && !piece && !fuel) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        // a bow drill lights it by its draw and roll, as on a campfire (KilnHearths, #2551)
        if (ignite && KilnHearths.drill(stack)) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide()) return ItemInteractionResult.SUCCESS;
        // The same calls a townsperson working the pit makes (Workable.Station; docs/station-work.md).
        Worker who = Worker.of((ServerPlayer) player);
        if (ignite) kiln.ignite(who, stack);
        else kiln.offer(who, stack);
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (level.getBlockEntity(pos) instanceof PitKilnBlockEntity kiln && player instanceof ServerPlayer sp) kiln.handUse(Worker.of(sp));
        return InteractionResult.CONSUME;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && !level.isClientSide() && level.getBlockEntity(pos) instanceof PitKilnBlockEntity kiln) {
            kiln.dropAll(state.getValue(STAGE) < BURNING);
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (state.getValue(LIT) && entity instanceof LivingEntity) entity.hurt(level.damageSources().inFire(), 1.0f);
        super.stepOn(level, pos, state, entity);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(STAGE) == FIRED) Waits.ready(level, pos.getX() + 0.5, pos.getY() + 0.35, pos.getZ() + 0.5, 0.3, random);
        if (!state.getValue(LIT) || !(level.getBlockEntity(pos) instanceof PitKilnBlockEntity kiln)) return;
        double x = pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.8;
        double z = pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.8;
        float share = Waits.share(kiln, kiln.progress(), kiln.burnLeft(), true, level.getGameTime());
        if (!com.cybersicilian.exile_core.food.campfire.Flues.vented(level, pos))
            Waits.smoke(level, x, pos.getY() + 0.9, z, share, random);
        if (random.nextFloat() < 0.5f - 0.35f * share) level.addParticle(ParticleTypes.FLAME, x, pos.getY() + 0.8, z, 0, 0.01, 0);
    }
}
