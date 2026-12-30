package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.cue.Cue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * A container used by hand in the world instead of through its screen (skeuomorphic first, #498), through the block's
 * own sided capabilities, so it needs no compile dependency on the mod: buckets and bottles go to its fluid handler;
 * any other held item is laid in one at a time through the top (the inputs); an empty hand takes what the sides give
 * (the finished goods), and when there is none, takes back the last thing laid in. A mod hook calls {@link #use} where
 * the block would open its screen (the keg: {@code KegHandUseMixin}). A vessel that takes some inputs only through its
 * sides (Vinery's barrel lays fruit in from the side, Farm & Charm's stove its fuel) names the faces to lay in through.
 */
public final class HandFed {
    private HandFed() {}

    /** Server side. True when something moved. */
    public static boolean use(Level level, BlockPos pos, Player player, InteractionHand hand) {
        return use(level, pos, player, hand, false);
    }

    /**
     * As {@link #use(Level, BlockPos, Player, InteractionHand)}; when {@code stir} (a vessel on the fire), an empty hand
     * with nothing finished to take stirs what is in it ({@link Cue#stirred}) instead of taking the last thing back.
     * Stirring moves nothing; it still returns true.
     */
    public static boolean use(Level level, BlockPos pos, Player player, InteractionHand hand, boolean stir) {
        return use(level, pos, player, hand, stir, Direction.UP);
    }

    /**
     * As {@link #use(Level, BlockPos, Player, InteractionHand, boolean)}, laying a held item in through {@code faces} in
     * turn until one takes it: for a vessel that takes some inputs only through its sides (Vinery's barrel its fruit,
     * Farm & Charm's stove its fuel), its hook names the faces in the order that fits what is held
     * ({@link #fuelFirst}). Taking still goes by the bottom, then the top.
     */
    public static boolean use(Level level, BlockPos pos, Player player, InteractionHand hand, boolean stir,
                              Direction... faces) {
        ItemStack held = player.getItemInHand(hand);
        if (!held.isEmpty()) {
            if (FluidUtil.interactWithFluidHandler(player, hand, level, pos, Direction.UP)) return true;
            for (Direction face : faces) if (layIn(level, pos, player, held, face)) return true;
            return false;
        }
        IItemHandler top = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.UP);
        ItemStack taken = take(level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.DOWN), false, false);
        if (!taken.isEmpty() && player instanceof net.minecraft.server.level.ServerPlayer server)
            com.cybersicilian.exile_core.food.larder.CellarDrink.bottled(server,pos,taken);
        if (taken.isEmpty() && stir && !take(top, true, true).isEmpty()) {
            if (level instanceof ServerLevel server) Cue.stirred(server, pos);
            Beats.beat(player, WorkBeat.STIR, "kitchen");   // the body's beat (#2884)
            return true;
        }
        if (taken.isEmpty()) taken = take(top, true, false);
        if (taken.isEmpty()) return false;
        player.setItemInHand(hand, taken);
        level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.5F, 1.0F);
        return true;
    }

    /**
     * The top and {@code side}, fuel through {@code side} first, so it reaches a firebox before an ingredient slot that
     * takes anything; anything else through the top first.
     */
    public static Direction[] fuelFirst(ItemStack held, Direction side) {
        return held.getBurnTime(RecipeType.SMELTING) > 0
                ? new Direction[] {side, Direction.UP} : new Direction[] {Direction.UP, side};
    }

    private static boolean layIn(Level level, BlockPos pos, Player player, ItemStack held, Direction face) {
        IItemHandler in = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, face);
        if (in == null || !ItemHandlerHelper.insertItem(in, held.copyWithCount(1), false).isEmpty()) return false;
        if (!player.getAbilities().instabuild) held.shrink(1);
        level.playSound(null, pos, SoundEvents.BARREL_CLOSE, SoundSource.BLOCKS, 0.4F, 1.4F);
        return true;
    }

    /** The whole stack of the first (or, {@code last}, the last) slot that gives anything; {@code simulate} leaves it. */
    private static ItemStack take(IItemHandler handler, boolean last, boolean simulate) {
        if (handler == null) return ItemStack.EMPTY;
        int n = handler.getSlots();
        for (int i = 0; i < n; i++) {
            int slot = last ? n - 1 - i : i;
            ItemStack out = handler.extractItem(slot, handler.getStackInSlot(slot).getCount(), simulate);
            if (!out.isEmpty()) return out;
        }
        return ItemStack.EMPTY;
    }
}
