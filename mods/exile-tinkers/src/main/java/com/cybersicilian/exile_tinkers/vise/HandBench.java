package com.cybersicilian.exile_tinkers.vise;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.IntFunction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import slimeknights.tconstruct.library.recipe.TinkerRecipeTypes;
import slimeknights.tconstruct.library.recipe.material.IMaterialRecipeContainer;
import slimeknights.tconstruct.library.recipe.material.MaterialRecipe;
import slimeknights.tconstruct.library.recipe.tinkerstation.IMutableTinkerStationContainer;

/**
 * A Tinkers table's slots at the vise, for a recipe worked by hand (the modifier worktable's, #2560; the Tinker
 * Station's, #2559): the clamped item in the tool slot, the laid fitting in its key input, and each other input
 * standing for one of the smith's inventory slots, so what the recipe takes comes out of that slot as a smith reaches
 * for it. A stackable fitting brings the smith's matching stack with it (the key input is the laid one plus that
 * stack), so one strike works a whole stack of redstone or ingots in, as a full table slot would. Nothing in the
 * inventory changes until the recipe's {@code updateInputs} runs; {@link #finish} then puts the key input's remainder
 * back.
 */
final class HandBench implements IMutableTinkerStationContainer {
    private final ItemStack held;
    /** Who works it; null for a {@link #probe}, which only asks whether a recipe would match. */
    private final @Nullable ServerPlayer smith;
    private final Level level;
    private final int key;
    /** For each input, the inventory slot it stands for, or -1 for the key input (and an empty one). */
    private final int[] slots;
    /** The inventory slot whose stack joined the laid fitting in the key input, or -1. */
    private final int pack;
    private ItemStack keyStack;

    private HandBench(ItemStack held, @Nullable ServerPlayer smith, Level level, int key, int[] slots, int pack,
                      ItemStack keyStack) {
        this.held = held;
        this.smith = smith;
        this.level = level;
        this.key = key;
        this.slots = slots;
        this.pack = pack;
        this.keyStack = keyStack;
    }

    /**
     * Input slots a bench worked "alone" shows, as the Tinkers anvil's: the laid fitting in the first, the rest empty.
     * Part swapping refuses a tool with more parts than the table has inputs ({@code TOO_MANY_PARTS}), so one slot
     * would never swap a pickaxe's head (#2920).
     */
    private static final int TABLE_INPUTS = 6;

    /** The bench with the laid fitting (and the smith's matching stack) as its one filled input. */
    static HandBench alone(ItemStack held, ItemStack laid, ServerPlayer smith) {
        int pack = packSlot(smith, laid, List.of());
        return new HandBench(held, smith, smith.level(), 0, empties(), pack, merged(smith, laid, pack));
    }

    /** The laid fitting alone, with no smith: for asking whether a recipe would take it, never for working it. */
    static HandBench probe(ItemStack held, ItemStack laid, Level level) {
        return new HandBench(held, null, level, 0, empties(), -1, laid.copy());
    }

    /** A table's inputs standing for no inventory slot: the key input (0) and empty ones. */
    private static int[] empties() {
        int[] slots = new int[TABLE_INPUTS];
        Arrays.fill(slots, -1);
        return slots;
    }

    /**
     * The bench for a recipe of {@code inputs} inputs whose items {@code shown} lists: the laid fitting in input
     * {@code key}, every other input found in the smith's inventory; null when one is missing.
     */
    static @Nullable HandBench gather(int inputs, IntFunction<List<ItemStack>> shown, ItemStack held, ItemStack laid,
                                      int key, ServerPlayer smith) {
        Inventory inventory = smith.getInventory();
        int[] slots = new int[inputs];
        List<Integer> used = new ArrayList<>();
        for (int i = 0; i < inputs; i++) {
            if (i == key) {
                slots[i] = -1;
                continue;
            }
            List<ItemStack> items = shown.apply(i);
            int need = items.stream().mapToInt(ItemStack::getCount).min().orElse(1);
            int found = -1;
            for (int s = 0; s < inventory.items.size() && found < 0; s++) {
                if (!used.contains(s) && accepts(items, inventory.items.get(s), need)) {
                    found = s;
                }
            }
            if (found < 0) {
                return null;
            }
            used.add(found);
            slots[i] = found;
        }
        int pack = packSlot(smith, laid, used);
        return new HandBench(held, smith, smith.level(), key, slots, pack, merged(smith, laid, pack));
    }

    /** The key input once the recipe took its share: back to the stack it came from, the rest to the smith. */
    void finish() {
        if (smith == null) {
            return;
        }
        if (pack >= 0) {
            smith.getInventory().items.set(pack, ItemStack.EMPTY);
        }
        give(smith, keyStack);
        keyStack = ItemStack.EMPTY;
    }

    /** Whether a stack is one of an input's items, with at least {@code atLeast} of it. */
    static boolean accepts(List<ItemStack> shown, ItemStack stack, int atLeast) {
        if (stack.isEmpty() || stack.getCount() < atLeast) {
            return false;
        }
        for (ItemStack s : shown) {
            if (ItemStack.isSameItem(s, stack)) {
                return true;
            }
        }
        return false;
    }

    static void give(ServerPlayer smith, ItemStack stack) {
        if (!stack.isEmpty() && !smith.getInventory().add(stack)) {
            smith.drop(stack, false);
        }
    }

    /** The smith's slot holding more of a stackable fitting (not one of the {@code used} slots), or -1. */
    private static int packSlot(ServerPlayer smith, ItemStack laid, List<Integer> used) {
        if (laid.getMaxStackSize() <= 1) {
            return -1;
        }
        List<ItemStack> items = smith.getInventory().items;
        for (int s = 0; s < items.size(); s++) {
            if (!used.contains(s) && ItemStack.isSameItemSameComponents(items.get(s), laid)) {
                return s;
            }
        }
        return -1;
    }

    private static ItemStack merged(ServerPlayer smith, ItemStack laid, int pack) {
        return pack < 0 ? laid.copy()
                : laid.copyWithCount(laid.getCount() + smith.getInventory().items.get(pack).getCount());
    }

    @Override
    public ItemStack getTinkerableStack() {
        return held;
    }

    @Override
    public ItemStack getInput(int index) {
        if (index < 0 || index >= slots.length) {
            return ItemStack.EMPTY;
        }
        if (index == key) {
            return keyStack;
        }
        return smith == null || slots[index] < 0 ? ItemStack.EMPTY : smith.getInventory().items.get(slots[index]);
    }

    @Override
    public int getInputCount() {
        return slots.length;
    }

    /** The material recipe for an input's item, as the station finds it; null when it is no material. */
    @Override
    public @Nullable MaterialRecipe getInputMaterial(int index) {
        ItemStack stack = getInput(index);
        if (stack.isEmpty()) {
            return null;
        }
        IMaterialRecipeContainer single = () -> stack;
        return level.getRecipeManager().getRecipeFor(TinkerRecipeTypes.MATERIAL.get(), single, level)
                .map(RecipeHolder::value).orElse(null);
    }

    @Override
    public void setInput(int index, ItemStack stack) {
        if (index == key) {
            keyStack = stack;
        } else if (smith != null && index >= 0 && index < slots.length && slots[index] >= 0) {
            smith.getInventory().items.set(slots[index], stack);
        }
    }

    @Override
    public void giveItem(ItemStack stack) {
        if (smith != null) {
            give(smith, stack);
        }
    }
}
