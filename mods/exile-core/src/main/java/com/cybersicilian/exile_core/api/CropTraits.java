package com.cybersicilian.exile_core.api;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What one planted crop can do beyond its block's tags (#54): Exile Genomics installs the live answers from each crop's
 * genes ({@link ExileServices#installCropTraits}). Exile Core's field rules ({@code world.FieldWater}) ask it next to
 * the {@code crops/frost_hardy} and {@code crops/dry} tags. Without Genomics no crop has either. A planter that is not
 * a player (a hired farmhand, #2713) asks it for a pinned seed packet's seed and records what it planted, so the
 * crop keeps its line; without Genomics there is no pin and nothing to record.
 */
public interface CropTraits {
    CropTraits NONE = new CropTraits() {};

    /** The crop at {@code pos} grows through frost. */
    default boolean frostHardy(ServerLevel level, BlockPos pos, BlockState state) { return false; }

    /** The crop at {@code pos} grows unwatered in a dry place, like a dry-band crop. */
    default boolean droughtHardy(ServerLevel level, BlockPos pos, BlockState state) { return false; }

    /**
     * One seed of the pinned line for a crop of {@code seed}'s kind at {@code pos}, paid from the nearest seed packet
     * pinned within reach, genes and all; empty when no pin covers it. Taking it settles that crop's replant: a pin
     * does not replant it a second time.
     */
    default ItemStack pinnedSeed(ServerLevel level, BlockPos pos, Item seed) { return ItemStack.EMPTY; }

    /** Replants a harvested plot from a matching packet. A failed placement leaves the line in the packet. */
    default boolean plantPinned(ServerLevel level, BlockPos pos, BlockState young, Item seed) { return false; }

    /** Identify one plantable seed and show its traits. A newly identified line stays on the tested seed. */
    default boolean identifySeed(net.minecraft.server.level.ServerPlayer player, ItemStack seed) { return false; }

    /** Records that {@code seed} was just planted as {@code state} at {@code pos} by something that fires no place event. */
    default void planted(ServerLevel level, BlockPos pos, BlockState state, ItemStack seed) {}
}
