package com.cybersicilian.exile_wilderness.block.trap;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DropperBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A spill trap (#1878, mechanical): a sprung hopper that tips one of what it holds out on a redstone pulse, or into the
 * container it faces, as a dropper does, so a temple's sand-fall rooms and item lifts keep working. It keeps the
 * dropper's own block entity (vanilla's, opened to it by {@link Traps#addBlockEntityBlocks}), so a structure's saved
 * load reads as before. A wrench disarms it; its load can still be taken. Breaking it drops its load but nothing of it.
 */
public class SpillTrapBlock extends DropperBlock {
    public static final MapCodec<DropperBlock> CODEC = simpleCodec(SpillTrapBlock::new);

    public SpillTrapBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(Traps.DISARMED, false));
    }

    @Override
    public MapCodec<DropperBlock> codec() {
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

    /** As the dropper's; a disarmed trap only clicks. */
    @Override
    protected void dispenseFrom(ServerLevel level, BlockState state, BlockPos pos) {
        if (state.getValue(Traps.DISARMED)) {
            level.levelEvent(1001, pos, 0);
            level.gameEvent(GameEvent.BLOCK_ACTIVATE, pos, GameEvent.Context.of(state));
            return;
        }
        super.dispenseFrom(level, state, pos);
    }
}
