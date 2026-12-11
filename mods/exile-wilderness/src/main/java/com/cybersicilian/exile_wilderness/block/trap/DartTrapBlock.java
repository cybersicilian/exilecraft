package com.cybersicilian.exile_wilderness.block.trap;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DispenseItemBehavior;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A spring-loaded dart trap (#1878, mechanical): fires as a dispenser does, from its own contents (darts and arrows in an
 * arrow corridor, water in a flooding room), on a redstone pulse. A wrench disarms it: the spring is let down and it
 * never fires again; its contents can still be taken. Breaking it drops its contents but nothing of the trap.
 */
public class DartTrapBlock extends DispenserBlock {
    public static final MapCodec<DartTrapBlock> CODEC = simpleCodec(DartTrapBlock::new);

    public DartTrapBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(Traps.DISARMED, false));
    }

    @Override
    public MapCodec<DartTrapBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(Traps.DISARMED);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        return Traps.disarm(stack, state, level, pos, Traps.DISARMS, SoundEvents.CROSSBOW_LOADING_END.value());
    }

    /** As the dispenser's, with this trap's own block entity; a disarmed trap only clicks. */
    @Override
    protected void dispenseFrom(ServerLevel level, BlockState state, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof DartTrapBlockEntity trap)) {
            return;
        }
        int slot = state.getValue(Traps.DISARMED) ? -1 : trap.getRandomSlot(level.random);
        if (slot < 0) {
            level.levelEvent(1001, pos, 0);
            level.gameEvent(GameEvent.BLOCK_ACTIVATE, pos, GameEvent.Context.of(state));
            return;
        }
        ItemStack stack = trap.getItem(slot);
        DispenseItemBehavior behavior = getDispenseMethod(level, stack);
        if (behavior != DispenseItemBehavior.NOOP) {
            trap.setItem(slot, behavior.dispense(new BlockSource(level, pos, state, trap), stack));
        }
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DartTrapBlockEntity(pos, state);
    }
}
