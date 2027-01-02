package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile.rules.alchemy.AlchemyFinish;
import com.cybersicilian.exile_core.part.Part;
import com.cybersicilian.exile_core.storage.TableShelf;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The Alchemy bench: Alchemy's station and the apothecary's hub (Ian, 2026-12-03; {@link ApothecaryBench}). With a
 * bottled brew in the main hand and a finishing ingredient in the other, one vial takes the finish (vials have one
 * slot, two at Alchemy 45, three at 85); with no finisher in the off hand, the bench stands up a card per finish the
 * room can give it. With an empty hand it stands up the remembered brews its room's cauldrons can follow, or shows the
 * parts its room still wants. Any other held item is used as usual, so chests and racks go down against it. Its plate
 * opens the apothecary's board, and its courier fills and bottles the room's cauldrons ({@link ApothecaryHub}, #2675).
 * Under the top, from any side, is its shelf ({@link TableShelf#ROUND}, #1863): what the hand holds goes there (a brew
 * too), an empty hand takes it back.
 */
public class AlchemyBenchBlock extends Block implements EntityBlock, Part.Parted {
    private static final List<Part> PARTS = List.of(TableShelf.ROUND.part());

    public AlchemyBenchBlock(Properties props) { super(props); }

    @Override
    public List<Part> parts(BlockState state) { return PARTS; }

    /** The shelf's line, as the benches show it (#2831). */
    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        TableShelf.tip(lines, TableShelf.ROUND);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new AlchemyBenchBlockEntity(pos, state); }

    /** The apothecary's courier and plate (#2675), on the server. */
    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() || type != AlchemyRegistry.BENCH_BE.get() ? null
                : (BlockEntityTicker<T>) (BlockEntityTicker<AlchemyBenchBlockEntity>) AlchemyBenchBlockEntity::serverTick;
    }

    /** Broken mid-carry: what the courier carried is set down, not lost. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level instanceof net.minecraft.server.level.ServerLevel sl
                && level.getBlockEntity(pos) instanceof AlchemyBenchBlockEntity be) {
            ApothecaryHub.spill(sl, pos, new ApothecaryPanel(be).data());
            TableShelf.spill(level, pos, be.shelf());   // and what stood on its shelf (#1863)
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || stack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (Part.is(TableShelf.ROUND.part().name(), state, pos, hit.getLocation())) {
            // under the top: the shelf takes what the hand holds (#1863)
            if (level.isClientSide()) return ItemInteractionResult.SUCCESS;
            if (player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof AlchemyBenchBlockEntity be) {
                TableShelf.use(sp, state, pos, hit.getLocation(), be.shelf());
            }
            return ItemInteractionResult.SUCCESS;
        }
        if (!(stack.getItem() instanceof BrewItem)) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide()) return ItemInteractionResult.SUCCESS;
        ServerPlayer sp = (ServerPlayer) player;
        ItemStack additive = player.getOffhandItem();
        AlchemyFinish finish = AlchemyTables.finishFor(additive);
        if (finish == null) ApothecaryBench.openFinishes(sp, pos, stack);
        else if (ApothecaryBench.finish(sp, pos, stack, finish, () -> {
            if (!player.getAbilities().instabuild) additive.shrink(1);
        })) Beats.beat(sp, WorkBeat.TIP_IN, "apothecary");
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.CONSUME;
        if (level.getBlockEntity(pos) instanceof AlchemyBenchBlockEntity be && TableShelf.use(sp, state, pos, hit.getLocation(), be.shelf())) {
            return InteractionResult.CONSUME;
        }
        ApothecaryBench.use(sp, pos);
        return InteractionResult.CONSUME;
    }
}
