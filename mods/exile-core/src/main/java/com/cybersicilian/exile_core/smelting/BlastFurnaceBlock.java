package com.cybersicilian.exile_core.smelting;

import com.cybersicilian.exile.rules.HeatLevel;
import com.cybersicilian.exile.rules.pottery.BlastRules;
import com.cybersicilian.exile.rules.pottery.Chamber;
import com.cybersicilian.exile_core.alchemy.AlchemyRegistry;
import com.cybersicilian.exile_core.heat.Heat;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import com.cybersicilian.exile_core.pottery.KilnRecipes;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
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
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The Blast Furnace (Act 1): a hearth at the foot of a shaft of {@code #exile_core:blast_furnace_walls}, 3 to 8
 * open blocks tall and open at the top ({@link BlastFurnaceBlockEntity}). Charge it from the top; pump the bellows on
 * the hearth; its face shows the heat, dark to white ({@link #HEAT}); tap it with an empty hand. A Create deployer
 * holding bellows pumps it too. At white it is Hot heat ({@link Heat}).
 */
public class BlastFurnaceBlock extends BaseEntityBlock implements Heat.Source {
    public static final MapCodec<BlastFurnaceBlock> CODEC = simpleCodec(BlastFurnaceBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    /** 0 dark, 1 red, 2 orange, 3 white ({@link BlastRules#stage}). */
    public static final IntegerProperty HEAT = IntegerProperty.create("heat", 0, 3);

    public BlastFurnaceBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HEAT, 0));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING, HEAT); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new BlastFurnaceBlockEntity(pos, state); }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, SmeltingRegistry.BLAST_FURNACE_BE.get(), BlastFurnaceBlockEntity::serverTick);
    }

    @Override
    public Optional<HeatLevel> heat(Level level, BlockPos pos, BlockState state) {
        if (level.getBlockEntity(pos) instanceof BlastFurnaceBlockEntity be) return Optional.ofNullable(BlastRules.level(be.celsius()));
        return state.getValue(HEAT) == 3 ? Optional.of(HeatLevel.HOT) : Optional.empty();
    }

    /** The shaft above a hearth: open cells walled on four sides, open at the top. */
    public static Chamber.Scan scan(Level level, BlockPos pos) {
        Chamber.Grid grid = new Chamber.Grid() {
            @Override public boolean open(int x, int y, int z) {
                BlockPos p = new BlockPos(x, y, z);
                return level.isLoaded(p) && level.getBlockState(p).getCollisionShape(level, p).isEmpty();
            }

            @Override public boolean wall(int x, int y, int z) {
                BlockPos p = new BlockPos(x, y, z);
                return level.isLoaded(p) && FormedParts.originalState(level, p).is(SmeltingRegistry.BLAST_WALLS);
            }
        };
        return Chamber.shaft(grid, pos.getX(), pos.getY(), pos.getZ(), BlastRules.MIN_HEIGHT, BlastRules.MAX_HEIGHT);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof BlastFurnaceBlockEntity be)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        boolean bellows = stack.is(AlchemyRegistry.BELLOWS.get());
        // Recipes are synced, so both sides agree on what counts as a charge; anything else passes (build against it).
        if (!bellows && !stack.is(SmeltingRegistry.BLAST_FUELS) && KilnRecipes.metal(level, stack).isEmpty()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level.isClientSide()) return ItemInteractionResult.SUCCESS;
        ServerPlayer sp = (ServerPlayer) player;
        if (bellows) {
            be.pump(sp);
            player.swing(hand, true);
            return ItemInteractionResult.SUCCESS;
        }
        // A charge handed in at the hearth goes in as if dropped down the shaft (fewer steps up a ladder).
        be.scan();
        if (!be.offer(Worker.of(sp), stack)) be.handUse(sp);
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (level.getBlockEntity(pos) instanceof BlastFurnaceBlockEntity be && player instanceof ServerPlayer sp) be.handUse(sp);
        return InteractionResult.CONSUME;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && !level.isClientSide() && level.getBlockEntity(pos) instanceof BlastFurnaceBlockEntity be) {
            be.dropAll();
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (state.getValue(HEAT) >= 2 && entity instanceof LivingEntity) entity.hurt(level.damageSources().hotFloor(), 1.0f);
        super.stepOn(level, pos, state, entity);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        int heat = state.getValue(HEAT);
        if (heat == 0) return;
        Direction f = state.getValue(FACING);
        double x = pos.getX() + 0.5 + f.getStepX() * 0.52, z = pos.getZ() + 0.5 + f.getStepZ() * 0.52;
        if (random.nextInt(4 - heat) == 0) level.addParticle(ParticleTypes.SMALL_FLAME, x, pos.getY() + 0.3, z, 0, 0.01, 0);
        if (heat >= 2) level.addParticle(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 0, 0.05, 0);
    }
}
