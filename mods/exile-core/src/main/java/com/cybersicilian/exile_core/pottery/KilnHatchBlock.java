package com.cybersicilian.exile_core.pottery;

import com.cybersicilian.exile_core.part.Stir;
import com.cybersicilian.exile_core.part.Waits;
import com.cybersicilian.exile.rules.HeatLevel;
import com.cybersicilian.exile.rules.pottery.Chamber;
import com.cybersicilian.exile.rules.pottery.KilnRules;
import com.cybersicilian.exile_core.fire.FuelTable;
import com.cybersicilian.exile_core.heat.Heat;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import com.cybersicilian.exile_core.work.Worker;
import com.mojang.serialization.MapCodec;
import java.util.Optional;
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
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The Kiln Hatch: the copper-hinged door of a built kiln (Act 1; {@link KilnHatchBlockEntity}). Set it in one face of
 * a closed box of {@code #exile_core:kiln_walls} with air inside; its front faces you. Use pieces on it to load them
 * (sneak loads the whole stack), fuel to pack it, an igniter to light it; an empty hand takes fired pieces or says
 * what is wrong with the chamber (and puffs smoke where the gap is). Lit, it is Fire heat ({@link Heat}).
 */
public class KilnHatchBlock extends BaseEntityBlock implements Heat.Source {
    public static final MapCodec<KilnHatchBlock> CODEC = simpleCodec(KilnHatchBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    public KilnHatchBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING, LIT); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new KilnHatchBlockEntity(pos, state); }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide || !state.getValue(LIT) ? null
                : createTickerHelper(type, PotteryRegistry.KILN_HATCH_BE.get(), KilnHatchBlockEntity::serverTick);
    }

    @Override
    public Optional<HeatLevel> heat(Level level, BlockPos pos, BlockState state) {
        return state.getValue(LIT) ? Optional.of(HeatLevel.FIRE) : Optional.empty();
    }

    /** The chamber behind a hatch at {@code pos} facing {@code front}: the inside starts one block back. */
    public static Chamber.Scan scan(Level level, BlockPos pos, Direction front) {
        BlockPos start = pos.relative(front.getOpposite());
        Chamber.Grid grid = new Chamber.Grid() {
            @Override public boolean open(int x, int y, int z) {
                BlockPos p = new BlockPos(x, y, z);
                return level.isLoaded(p) && level.getBlockState(p).isAir();
            }

            @Override public boolean wall(int x, int y, int z) {
                BlockPos p = new BlockPos(x, y, z);
                return p.equals(pos) || (level.isLoaded(p) && FormedParts.originalState(level, p).is(PotteryRegistry.KILN_WALLS));
            }
        };
        return Chamber.box(grid, start.getX(), start.getY(), start.getZ(), KilnRules.MAX_INNER);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof KilnHatchBlockEntity kiln)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        boolean ignite = stack.is(PotteryRegistry.IGNITERS) && !state.getValue(LIT);
        boolean fuel = !ignite && FuelTable.burnable(stack) && !kiln.pieces().isEmpty() && !kiln.fired();
        // Anything else that isn't a piece passes, so you can still build against the hatch.
        if (!ignite && !fuel && !KilnRecipes.firable(level, stack, true)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        // a bow drill lights it by its draw and roll, as on a campfire (KilnHearths, #2551)
        if (ignite && KilnHearths.drill(stack)) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide()) return ItemInteractionResult.SUCCESS;
        // The same calls a townsperson working the kiln makes (Workable.Station; docs/station-work.md).
        Worker who = Worker.of((ServerPlayer) player);
        if (ignite) kiln.ignite(who, stack);
        else if (kiln.offer(who, stack)) Stir.at(level, pos, Stir.Kind.THUMP);
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (level.getBlockEntity(pos) instanceof KilnHatchBlockEntity kiln && player instanceof ServerPlayer sp) {
            int held = kiln.pieces().size();
            kiln.handUse(Worker.of(sp));
            if (kiln.pieces().size() != held) Stir.at(level, pos, Stir.Kind.THUMP);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && !level.isClientSide() && level.getBlockEntity(pos) instanceof KilnHatchBlockEntity kiln) {
            kiln.dropAll();
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!(level.getBlockEntity(pos) instanceof KilnHatchBlockEntity kiln) || !state.getValue(LIT) && !kiln.fired()) return;
        Direction f = state.getValue(FACING);
        double x = pos.getX() + 0.5 + f.getStepX() * 0.52 + (random.nextDouble() - 0.5) * 0.5 * Math.abs(f.getStepZ());
        double z = pos.getZ() + 0.5 + f.getStepZ() * 0.52 + (random.nextDouble() - 0.5) * 0.5 * Math.abs(f.getStepX());
        double y = pos.getY() + 0.2 + random.nextDouble() * 0.5;
        if (kiln.fired()) {
            Waits.ready(level, x, y, z, 0, random);
            return;
        }
        float share = Waits.share(kiln, (float) kiln.progress(), kiln.burnLeft(), !kiln.damped(), level.getGameTime());
        if (random.nextInt(3) == 0) level.addParticle(ParticleTypes.SMALL_FLAME, x, y, z, 0, 0.01, 0);
        if (!com.cybersicilian.exile_core.food.campfire.Flues.vented(level, pos))
            Waits.smoke(level, x, pos.getY() + 0.9, z, share, random);
    }
}
