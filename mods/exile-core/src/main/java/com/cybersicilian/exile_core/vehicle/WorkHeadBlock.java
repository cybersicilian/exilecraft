package com.cybersicilian.exile_core.vehicle;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.fire.FuelTable;
import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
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

/**
 * A vehicle work head block (#3071): mounted on a Sable contraption (or actuated directly / by redstone).
 * <ul>
 *   <li>Right-click with fuel ({@link FuelTable}) stokes {@code loader_bucket} / {@code excavator_bucket} and flashes a
 *   diegetic {@link Cue.Gauge#FUEL} glance (no HUD).</li>
 *   <li>Right-click with a block item loads {@code dump_bed} and flashes {@link Cue.Gauge#FILL}.</li>
 *   <li>Right-click empty-handed triggers one scoop/dig stroke on a bucket (or glances load on a dump bed); sneak-use
 *   unloads a bucket into an adjacent dump bed or stockpile, or tips a dump bed into nearby stockpiles / ground.</li>
 *   <li>A rising redstone edge actuates a bucket stroke or tips a dump bed.</li>
 * </ul>
 */
public final class WorkHeadBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final MapCodec<WorkHeadBlock> CODEC = simpleCodec(p -> new WorkHeadBlock(WorkHeads.Kind.LOADER, p));
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    private final WorkHeads.Kind kind;

    public WorkHeadBlock(WorkHeads.Kind kind, Properties properties) {
        super(properties);
        this.kind = kind;
        registerDefaultState(stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(POWERED, false));
    }

    public WorkHeads.Kind kind() {
        return kind;
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, POWERED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection());
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WorkHeadBlockEntity(pos, state);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof WorkHeadBlockEntity be)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (kind.burnsFuel && FuelTable.burnable(stack)) {
            if (level instanceof ServerLevel server) {
                int added = be.addFuel(FuelTable.energy(stack));
                if (added > 0) {
                    FuelTable.consume(player, stack);
                    server.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.5f, 1.15f);
                }
                if (player instanceof ServerPlayer sp) {
                    Cue.glance(sp, pos, Cue.Gauge.FUEL, be.fuelShare(), stack);
                }
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (kind == WorkHeads.Kind.DUMP_BED && stack.getItem() instanceof BlockItem) {
            if (level instanceof ServerLevel server) {
                ItemStack copy = stack.copy();
                int accepted = be.insert(copy);
                if (accepted > 0) {
                    if (!player.getAbilities().instabuild) stack.shrink(accepted);
                    server.playSound(null, pos, SoundEvents.GRAVEL_PLACE, SoundSource.BLOCKS, 0.6f, 0.9f);
                } else if (player instanceof ServerPlayer sp) {
                    Cue.no(sp, pos, Why.FULL);
                }
                if (player instanceof ServerPlayer sp) {
                    Cue.glance(sp, pos, Cue.Gauge.FILL, be.loadShare(), be.sampleHeld(new ItemStack(this)));
                }
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof WorkHeadBlockEntity be)) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel server) {
            ServerPlayer sp = player instanceof ServerPlayer s ? s : null;
            if (kind == WorkHeads.Kind.DUMP_BED) {
                if (player.isShiftKeyDown()) {
                    int tipped = be.tip(server, state.getValue(FACING));
                    if (tipped > 0) {
                        Cue.done(server, pos);
                    } else if (sp != null) {
                        Cue.no(sp, pos, Why.EMPTY);
                    }
                }
                if (sp != null) {
                    Cue.glance(sp, pos, Cue.Gauge.FILL, be.loadShare(), be.sampleHeld(new ItemStack(this)));
                }
            } else {
                if (player.isShiftKeyDown()) {
                    int moved = be.unloadToBedOrStockpile(server, state.getValue(FACING), true);
                    if (moved > 0) {
                        Cue.done(server, pos);
                    } else if (sp != null) {
                        Cue.no(sp, pos, be.loadCount() == 0 ? Why.EMPTY : Why.FULL);
                    }
                    if (sp != null) {
                        Cue.glance(sp, pos, Cue.Gauge.FILL, be.loadShare(), be.sampleHeld(new ItemStack(this)));
                    }
                } else {
                    if (be.fuel() < kind.fuelPerStroke) {
                        if (sp != null) {
                            Cue.no(sp, pos, Why.EMPTY);
                            Cue.glance(sp, pos, Cue.Gauge.FUEL, be.fuelShare(), new ItemStack(this));
                        }
                    } else {
                        int taken = be.workStroke(server, state.getValue(FACING), sp);
                        if (taken == 0 && sp != null) {
                            Cue.no(sp, pos, Why.EMPTY);
                        }
                        if (sp != null) {
                            Cue.glance(sp, pos, Cue.Gauge.FILL, be.loadShare(), be.sampleHeld(new ItemStack(this)));
                        }
                    }
                }
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor, BlockPos fromPos, boolean movedByPiston) {
        if (!(level instanceof ServerLevel server)) return;
        boolean now = level.hasNeighborSignal(pos);
        boolean was = state.getValue(POWERED);
        if (now != was) {
            level.setBlock(pos, state.setValue(POWERED, now), Block.UPDATE_CLIENTS);
            if (now && level.getBlockEntity(pos) instanceof WorkHeadBlockEntity be) {
                actuate(server, state, be, null);
            }
        }
    }

    private void actuate(ServerLevel server, BlockState state, WorkHeadBlockEntity be, @Nullable ServerPlayer operator) {
        Direction facing = state.getValue(FACING);
        if (kind == WorkHeads.Kind.DUMP_BED) {
            be.tip(server, facing);
            return;
        }
        if (be.loadCount() >= kind.maxItems) {
            be.unloadToBedOrStockpile(server, facing, false);
        } else {
            be.workStroke(server, facing, operator);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof WorkHeadBlockEntity be) {
            for (ItemStack s : be.drainAll()) {
                if (!s.isEmpty()) Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, s);
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
