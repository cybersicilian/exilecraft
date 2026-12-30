package com.cybersicilian.exile_core.api;

import java.util.Map;
import java.util.Optional;
import java.util.function.ObjLongConsumer;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * The one way any mod reads or moves what is stored (design bible: Storage). Exile Core owns stockpiles; crafting
 * from nearby storage, town economies (Exile Commons, which maps a settlement to its bounds) and logistics all go
 * through this. Areas are boxes from {@code min} to {@code max}, inclusive. The live instance is
 * {@link ExileServices#stockpiles()}; Exile Core's {@code storage.StockpileService} implements it (#16): blocks
 * standing in stockpiles plus items in item containers ({@code #exile_core:items_only}) inside the box.
 */
public interface StockpileAccess {
    /** Everything stored in the box, by item id. */
    Map<ResourceLocation, Long> contents(Level level, BlockPos min, BlockPos max);

    /** Takes up to {@code amount} matching items from the box; returns what was taken. */
    ItemStack take(Level level, BlockPos min, BlockPos max, Predicate<ItemStack> filter, int amount, boolean simulate);

    /** Stores a stack in the box; returns the remainder that did not fit. */
    ItemStack put(Level level, BlockPos min, BlockPos max, ItemStack stack, boolean simulate);

    /** The cube of {@code radius} blocks around {@code center} (craft from nearby: radius 4 at Act 0). */
    default Map<ResourceLocation, Long> contentsNear(Level level, BlockPos center, int radius) {
        return contents(level, center.offset(-radius, -radius, -radius), center.offset(radius, radius, radius));
    }

    default ItemStack takeNear(Level level, BlockPos center, int radius, Predicate<ItemStack> filter, int amount, boolean simulate) {
        return take(level, center.offset(-radius, -radius, -radius), center.offset(radius, radius, radius), filter, amount, simulate);
    }

    /**
     * Transfer into fixed local storage, excluding personal yards, packs, portable contents and remote stores.
     * Implementations without the distinction decline the transfer and return all items.
     */
    default ItemStack putFixedNear(Level level, BlockPos center, int radius, ItemStack stack, boolean simulate) {
        return stack;
    }

    /** May a district worker use this particular on-site box? Both halves must be public and loaded. */
    default boolean publicHost(Level level, BlockPos pos) {
        return false;
    }

    /** Fixed public items in an inclusive box, with variants counted by item id.
     * Empty Optional means the provider cannot isolate these stores. Never infer a loss in that case. */
    default Optional<Map<ResourceLocation, Long>> fixedContents(Level level, BlockPos min, BlockPos max) {
        return Optional.empty();
    }

    /** Visit each fixed public lot with its components intact, a detached sample and a separate quantity.
     * False means no census was available. Callers must not mutate storage while visiting. */
    default boolean visitFixed(Level level, BlockPos min, BlockPos max, ObjLongConsumer<ItemStack> visit) {
        return false;
    }

    /**
     * Visit public stock outside a previous survey. A joined container is already counted only
     * if both halves were in the earlier area. The predicate describes positions, not item types.
     * An implementer without this distinction declines the survey.
     */
    default boolean visitNewFixed(Level level, BlockPos min, BlockPos max, Predicate<BlockPos> known,
                                  ObjLongConsumer<ItemStack> visit) {
        return false;
    }

    /** Take a quantity across all acceptable variants. Never manufacture a mixed ItemStack.
     * A single-variant caller must use takeFixed instead. */
    default int withdrawFixed(Level level, BlockPos min, BlockPos max, Predicate<ItemStack> filter,
                              int amount, boolean simulate) {
        return 0;
    }

    /** The same fixed stores, preserving the full height of the caller's box. */
    default ItemStack takeFixed(Level level, BlockPos min, BlockPos max, Predicate<ItemStack> filter,
                                int amount, boolean simulate) {
        return ItemStack.EMPTY;
    }

    default ItemStack putFixed(Level level, BlockPos min, BlockPos max, ItemStack stack, boolean simulate) {
        return stack;
    }

    /** Removable plain goods in fixed public stores, by exact item. Does not mix variants or enumerate packs. */
    default Map<net.minecraft.world.item.Item, Integer> fixedAvailable(Level level, BlockPos center, int radius) {
        return Map.of();
    }

    /** Find a loaded public source a worker can walk to before takeFixedNear. No private areas, packs or links. */
    default Optional<BlockPos> locateFixedNear(Level level, BlockPos center, int radius, Predicate<ItemStack> filter) {
        return Optional.empty();
    }

    /** Match putFixedNear. A provider that cannot exclude remote or private stores supplies nothing. */
    default ItemStack takeFixedNear(Level level, BlockPos center, int radius, Predicate<ItemStack> filter,
                                    int amount, boolean simulate) {
        return ItemStack.EMPTY;
    }

    /** For one synchronous quick-stack action only. Callers must not retain this beyond the action. */
    interface Deposit {
        Map<ResourceLocation, Long> contents();
        ItemStack put(ItemStack stack);
    }

    default Deposit depositNear(Level level, BlockPos center, int radius) {
        return new Deposit() {
            public Map<ResourceLocation, Long> contents() { return contentsNear(level, center, radius); }
            public ItemStack put(ItemStack stack) { return putNear(level, center, radius, stack, false); }
        };
    }

    default ItemStack putNear(Level level, BlockPos center, int radius, ItemStack stack, boolean simulate) {
        return put(level, center.offset(-radius, -radius, -radius), center.offset(radius, radius, radius), stack, simulate);
    }

    /**
     * Where in the box a matching item lies (a stockpile cell or a container), for a worker who walks there before
     * taking it; empty when nothing matches, or when these stores can't say where.
     */
    default Optional<BlockPos> locate(Level level, BlockPos min, BlockPos max, Predicate<ItemStack> filter) {
        return Optional.empty();
    }

    default Optional<BlockPos> locateNear(Level level, BlockPos center, int radius, Predicate<ItemStack> filter) {
        return locate(level, center.offset(-radius, -radius, -radius), center.offset(radius, radius, radius), filter);
    }

    /** True when {@code pos} lies inside a roped/fixed stockpile with no player owner (e.g. a town's yard). */
    default boolean isUnownedStockpile(Level level, BlockPos pos) {
        return false;
    }

    /** Player character UUID that owns the stockpile containing {@code pos}, if player-roped. */
    default Optional<java.util.UUID> stockpileOwner(Level level, BlockPos pos) {
        return Optional.empty();
    }

    /** Assigns or clears the player owner of the stockpile containing {@code pos}. */
    default void setStockpileOwner(Level level, BlockPos pos, @javax.annotation.Nullable java.util.UUID owner) {}

    /** Until stockpiles ship: nothing stored, nothing moves. */
    StockpileAccess NONE = new StockpileAccess() {
        public Map<ResourceLocation, Long> contents(Level l, BlockPos a, BlockPos b) { return Map.of(); }

        public ItemStack take(Level l, BlockPos a, BlockPos b, Predicate<ItemStack> f, int n, boolean sim) { return ItemStack.EMPTY; }

        public ItemStack put(Level l, BlockPos a, BlockPos b, ItemStack s, boolean sim) { return s; }
    };
}
