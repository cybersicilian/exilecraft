package com.cybersicilian.exile_core.garbage;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Why;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A landfill (design bible: Garbage needs a place to go): a pit that takes garbage by hand or through a hopper until
 * it is full. Its capacity, and whether it is lined (takes tailings too), come from the sink row in
 * {@code data/<ns>/exile/garbage}; empty-handed use shows how full it is. The Nullium bin (#1077) is the same block on
 * a sink row that unmakes: it takes garbage and tailings, destroys them, and its dial never rises.
 */
public final class LandfillBlock extends BaseEntityBlock implements Tell.Source {
    public static final MapCodec<LandfillBlock> CODEC = simpleCodec(LandfillBlock::new);

    public LandfillBlock(Properties props) { super(props); }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new LandfillBlockEntity(pos, state); }

    /** Bind an accessible legacy pit, or select a different pit owned by this character. */
    public static java.util.function.BiConsumer<ServerPlayer,LandfillBlockEntity> select = (player,pit) -> {};

    /** Report only garbage actually accepted by a pit. Automation, tailings and disposal bins do not earn haul credit. */
    public static java.util.function.BiConsumer<ServerPlayer,Integer> hauled = (player,count) -> {};

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof LandfillBlockEntity landfill)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        boolean offered = held.is(GarbageRegistry.GARBAGE_ITEMS) || held.is(GarbageRegistry.TAILINGS_ITEMS);
        if (!offered) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        ItemStack rest = landfill.insert(held, false);
        int taken = held.getCount() - rest.getCount();
        if (taken > 0) {
            boolean garbage = held.is(GarbageRegistry.GARBAGE_ITEMS);
            if (!player.getAbilities().instabuild) {
                held.shrink(taken);
                if (garbage && !landfill.unmakes() && player instanceof ServerPlayer sp) hauled.accept(sp,taken);
            }
            com.cybersicilian.exile_core.event.NicheActs.credit(player, com.cybersicilian.exile_core.event.NicheActs.LANDFILL, null, taken);
            glance(player, pos, landfill, held);
        } else if (player instanceof ServerPlayer sp) {
            Cue.no(sp, pos, Why.FULL);   // full, or the pit still wants its lining
        }
        return ItemInteractionResult.CONSUME;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (level.getBlockEntity(pos) instanceof LandfillBlockEntity l) {
            if (player instanceof ServerPlayer sp && sp.isShiftKeyDown() && sp.getMainHandItem().isEmpty()
                    && sp.getOffhandItem().isEmpty() && sp.mayBuild() && level.mayInteract(sp,pos)
                    && sp.mayUseItemAt(pos,hit.getDirection(),ItemStack.EMPTY)
                    && !com.cybersicilian.exile_core.lockpick.Locks.keepsOut(sp.serverLevel(),pos,sp))
                select.accept(sp,l);
            glance(player, pos, l, ItemStack.EMPTY);
        }
        return InteractionResult.CONSUME;
    }

    /** How full the landfill is: the fill dial over it (the figures are in the Ledger). */
    private static void glance(Player player, BlockPos pos, LandfillBlockEntity l, ItemStack holds) {
        if (player instanceof ServerPlayer sp) {
            Cue.glance(sp, pos, Cue.Gauge.FILL, l.fraction(), holds);
        }
    }

    /** Read at rest while a player looks (cue/Tell, #2624): the landfill shows how full it is, as a click shows. */
    @Override
    public Tell tellAt(net.minecraft.server.level.ServerLevel level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof LandfillBlockEntity l)) return null;
        return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.FILL, l.fraction()));
    }
}
