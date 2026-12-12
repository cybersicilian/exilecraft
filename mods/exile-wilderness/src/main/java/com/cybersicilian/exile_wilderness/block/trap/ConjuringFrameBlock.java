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
import net.minecraft.world.level.block.CrafterBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A conjuring frame (#1878, magical): a warded frame that, on a redstone pulse, conjures what the pattern laid in it
 * makes and casts it out of its face, as a crafter does, so a structure's crafter puzzles and ammunition feeds keep
 * working. It keeps the crafter's own block entity (vanilla's, opened to it by {@link Traps#addBlockEntityBlocks}), so
 * a saved pattern reads as before. A wand of the pack's magic dispels it: it conjures nothing again, and what lies in
 * it can still be taken.
 */
public class ConjuringFrameBlock extends CrafterBlock {
    public static final MapCodec<CrafterBlock> CODEC = simpleCodec(ConjuringFrameBlock::new);

    public ConjuringFrameBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(Traps.DISARMED, false));
    }

    @Override
    protected MapCodec<CrafterBlock> codec() {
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
        return Traps.disarm(stack, state.setValue(CRAFTING, false), level, pos, Traps.DISPELS, SoundEvents.ENDER_EYE_DEATH);
    }

    /** As the crafter's; a dispelled frame only fizzles. */
    @Override
    protected void dispenseFrom(BlockState state, ServerLevel level, BlockPos pos) {
        if (state.getValue(Traps.DISARMED)) {
            level.levelEvent(1050, pos, 0);
            return;
        }
        super.dispenseFrom(state, level, pos);
    }
}
