package com.cybersicilian.exile_frontier.boss.dreadlich;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The lectern of the Sepulchre (docs/bosses/28-dread-lich.md § Summon and arena; #3201). The Sexton's Register laid
 * open on it calls the Dread Lich out of the court's central grave ({@link Sepulchre#call}). The book stays on the
 * lectern ({@link #REGISTER}) while he stands: a court left empty puts him back under with the Register still here,
 * and a bare hand on it calls him again; a kill spends it.
 */
public class SextonsLecternBlock extends Block {
    public static final BooleanProperty REGISTER = BooleanProperty.create("register");

    public SextonsLecternBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(REGISTER, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(REGISTER);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (state.getValue(REGISTER) || !stack.is(DreadLichRegistry.SEXTONS_REGISTER.get())) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!(level instanceof ServerLevel server)) return ItemInteractionResult.SUCCESS;
        if (Sepulchre.call(server, player, pos) == null) {
            if (player instanceof ServerPlayer sp) Cue.no(sp, Why.PLACE);
            return ItemInteractionResult.FAIL;
        }
        stack.consume(1, player);
        server.setBlock(pos, state.setValue(REGISTER, true), Block.UPDATE_ALL);
        return ItemInteractionResult.SUCCESS;
    }

    /** The Register is still here and he is not: a bare hand turns the page and calls him again. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!state.getValue(REGISTER)) return InteractionResult.PASS;
        if (level instanceof ServerLevel server && !Sepulchre.standing(server, pos)) Sepulchre.call(server, player, pos);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** The Register is spent (he fell): the lectern stands empty. */
    static void spend(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof SextonsLecternBlock && state.getValue(REGISTER)) {
            level.setBlock(pos, state.setValue(REGISTER, false), Block.UPDATE_ALL);
        }
    }
}
