package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile_core.api.ExileServices;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

/**
 * Roles' one way to the town's stores: Exile Core's stockpiles and item containers ({@code ExileServices.stockpiles()}).
 * Without Core there are no stores: menders and medics wait, haulers keep what they carry.
 */
public final class CoreStores {
    private CoreStores() {
    }

    private static boolean present() {
        return ModList.get().isLoaded("exile_core");
    }

    /** Only fixed, public storage can receive a crew's harvest or lend a tool. */
    public static ItemStack deposit(Level level, BlockPos hall, int range, ItemStack stack, boolean simulate) {
        return present() ? ExileServices.stockpiles().putFixedNear(level, hall, range, stack, simulate) : stack;
    }

    public static ItemStack borrow(Level level, BlockPos hall, int range, Predicate<ItemStack> filter, boolean simulate) {
        return takePublic(level, hall, range, filter, 1, simulate);
    }

    public static Optional<BlockPos> source(Level level, BlockPos hall, int range, Predicate<ItemStack> filter) {
        return present() ? ExileServices.stockpiles().locateFixedNear(level, hall, range, filter) : Optional.empty();
    }

    public static ItemStack takePublic(Level level, BlockPos at, int range, Predicate<ItemStack> filter, int amount, boolean simulate) {
        return present() ? ExileServices.stockpiles().takeFixedNear(level, at, range, filter, amount, simulate) : ItemStack.EMPTY;
    }

    public static boolean bulk(ItemStack stack) {
        return present() && com.cybersicilian.exile_core.storage.StorageRules.isPlaceable(stack);
    }

    public static boolean publicHost(Level level, BlockPos pos) {
        return present() && ExileServices.stockpiles().publicHost(level, pos);
    }

    public static boolean publicPile(Level level, BlockPos pos) {
        return present() && ExileServices.stockpiles().isUnownedStockpile(level, pos);
    }

    public static Map<ResourceLocation, Long> publicStock(Level level, BlockPos hall, int r) {
        return present() ? ExileServices.stockpiles().fixedContents(level, hall.offset(-r, -r, -r),
                hall.offset(r, r, r)).orElse(Map.of()) : Map.of();
    }

    public static int count(Level level, BlockPos near, int radius, Item item) {
        Long n = contents(level, near, radius).get(BuiltInRegistries.ITEM.getKey(item));
        return n == null ? 0 : (int) Math.min(Integer.MAX_VALUE, n);
    }

    /** Everything the stores within {@code radius} hold, by item id, in one scan; empty without Core. */
    public static Map<ResourceLocation, Long> contents(Level level, BlockPos near, int radius) {
        return present() ? ExileServices.stockpiles().contentsNear(level, near, radius) : Map.of();
    }

    /** What the store at exactly {@code pos} holds (a building's chest, #2519), by item id; empty without Core. */
    public static Map<ResourceLocation, Long> contentsAt(Level level, BlockPos pos) {
        return present() ? ExileServices.stockpiles().contents(level, pos, pos) : Map.of();
    }

    /** Takes up to {@code amount} matching items from the stores within {@code radius}; empty if none. */
    public static ItemStack take(Level level, BlockPos near, int radius, Predicate<ItemStack> filter, int amount) {
        return present() ? ExileServices.stockpiles().takeNear(level, near, radius, filter, amount, false) : ItemStack.EMPTY;
    }

    /** Where within {@code radius} a matching item lies, to walk to before taking it; empty if none or without Core. */
    public static Optional<BlockPos> locate(Level level, BlockPos near, int radius, Predicate<ItemStack> filter) {
        return present() ? ExileServices.stockpiles().locateNear(level, near, radius, filter) : Optional.empty();
    }

    /** Puts a stack into the container at {@code crate} (a fed turret's, #1924); returns what didn't fit, all of it if none. */
    public static ItemStack feed(Level level, BlockPos crate, ItemStack stack) {
        net.neoforged.neoforge.items.IItemHandler h = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, crate, null);
        return h == null ? stack : net.neoforged.neoforge.items.ItemHandlerHelper.insertItemStacked(h, stack, false);
    }

    /**
     * Ropes a town's stockpile yard at {@code corner} (Exile Core's {@code Ropes.ropeYard}): a square of ground
     * {@code side} across, stockpiled {@code height} high. False without Core, or where it can't be roped.
     */
    public static boolean ropeYard(net.minecraft.server.level.ServerLevel level, BlockPos corner, int side, int height) {
        return present() && com.cybersicilian.exile_core.storage.Ropes.ropeYard(level, corner, side, height);
    }

    /** Stores a stack within {@code radius}; returns what didn't fit (all of it without Core). */
    public static ItemStack put(Level level, BlockPos near, int radius, ItemStack stack) {
        return present() ? ExileServices.stockpiles().putNear(level, near, radius, stack, false) : stack;
    }
}
