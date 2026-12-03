package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile.rules.alchemy.AlchemyFinish;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The Alchemy bench: Alchemy's station and the apothecary's hub (Ian, 2026-12-03; {@link ApothecaryBench}). With a
 * bottled brew in the main hand and a finishing ingredient in the other, one vial takes the finish (vials have one
 * slot, two at Alchemy 45, three at 85); with no finisher in the off hand, the bench stands up a card per finish the
 * room can give it. With an empty hand it stands up the remembered brews its room's cauldrons can follow, or shows the
 * parts its room still wants. Any other held item is used as usual, so chests and racks go down against it.
 */
public class AlchemyBenchBlock extends Block implements EntityBlock {
    public AlchemyBenchBlock(Properties props) { super(props); }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new AlchemyBenchBlockEntity(pos, state); }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || stack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(stack.getItem() instanceof BrewItem)) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide()) return ItemInteractionResult.SUCCESS;
        ServerPlayer sp = (ServerPlayer) player;
        ItemStack additive = player.getOffhandItem();
        AlchemyFinish finish = AlchemyTables.finishFor(additive);
        if (finish == null) ApothecaryBench.openFinishes(sp, pos, stack);
        else ApothecaryBench.finish(sp, pos, stack, finish, () -> {
            if (!player.getAbilities().instabuild) additive.shrink(1);
        });
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (player instanceof ServerPlayer sp) ApothecaryBench.use(sp, pos);
        return InteractionResult.CONSUME;
    }
}
