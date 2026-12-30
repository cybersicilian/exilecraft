package com.cybersicilian.exile_commons.world;

import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerPlayer;
import java.util.List;
import com.cybersicilian.exile_core.part.Part;
import com.cybersicilian.exile_core.part.FacingEntityBlock;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Containers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

/**
 * Automated selling (#1838): a counting desk with a balance. Goods piped in, or held to it, wait in the tray; what they
 * fetch lies in the dish, and the beam tips toward whichever holds more. Use the dish to take the proceeds and the tray to
 * take the goods back.
 */
public final class TradePostBlock extends FacingEntityBlock implements Part.Parted {
    public static final MapCodec<TradePostBlock> CODEC = simpleCodec(TradePostBlock::new);
    private static final List<Part> PARTS = List.of(Part.of("tray", 3, 9, 2, 8, 10.5, 7), Part.of("dish", 10, 9, 5.5, 14, 10.5, 8.5),
            Part.of("orders", 10, 9, 2, 15, 11, 4));

    public TradePostBlock(Properties properties) { super(Shapes.or(box(1, 0, 2, 15, 9, 14), box(0, 7, 1, 16, 9, 15), box(1, 9, 9, 6, 14, 14), box(10, 9, 2, 15, 11, 4)), properties); }
    @Override public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatableWithFallback("exile_commons.supply.hint",
                "Use the tied scroll to read orders. Use goods on it to fill a shortage."));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Override public List<Part> parts(BlockState state) { return PARTS; }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof TradePostBlockEntity post) || stack.isEmpty()
                || !post.items().isItemValid(0, stack)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide()) return ItemInteractionResult.SUCCESS;
        if (Part.is("orders", state, pos, hit.getLocation()) && player instanceof ServerPlayer seller) {
            SupplyOrders.offer(seller, post, stack);
            return ItemInteractionResult.CONSUME;
        }
        ItemStack left = post.items().insertItem(0, stack.copy(), false);
        if (left.getCount() < stack.getCount()) {
            stack.setCount(left.getCount());
            level.playSound(null, pos, SoundEvents.BUNDLE_INSERT, SoundSource.BLOCKS, 0.6f, 1f);
        } else if (player instanceof ServerPlayer sp) Cue.no(sp, pos, Why.FULL);
        return ItemInteractionResult.CONSUME;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof TradePostBlockEntity post)) return InteractionResult.PASS;
        String part = Part.at(state, pos, hit.getLocation()).map(Part::name).orElse("");
        if (part.equals("orders") && player instanceof ServerPlayer reader) {
            SupplyOrders.read(reader, post);
            return InteractionResult.CONSUME;
        }
        int from = part.equals("tray") ? 0 : 1, to = part.equals("tray") ? 1 : post.items().getSlots();
        boolean took = false;
        long proceeds = 0;
        for (int i = from; i < to; i++) {
            ItemStack got = post.take(i);
            if (got.isEmpty()) continue;
            if (got.getItem() instanceof CoinItem coin) proceeds += (long) coin.kind.value * got.getCount();
            player.getInventory().placeItemBackInInventory(got);
            took = true;
        }
        if (took) {
            level.playSound(null, pos, SoundEvents.SMALL_AMETHYST_BUD_PLACE, SoundSource.BLOCKS, 0.6f, 1.4f);
            com.cybersicilian.exile_core.event.HandActs.traded(player, proceeds);   // Trade for the proceeds taken (#2145)
        } else if (player instanceof ServerPlayer sp) Cue.no(sp, pos, Why.EMPTY);
        return InteractionResult.CONSUME;
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new TradePostBlockEntity(pos, state); }
    @Override public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, CommonsRegistries.TRADE_POST_ENTITY.get(), TradePostBlockEntity::serverTick);
    }
    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!state.is(next.getBlock()) && level.getBlockEntity(pos) instanceof TradePostBlockEntity post) {
            IItemHandler items = post.items();
            for (int i = 0; i < items.getSlots(); i++) Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), items.getStackInSlot(i));
        }
        super.onRemove(state, level, pos, next, moving);
    }
}
