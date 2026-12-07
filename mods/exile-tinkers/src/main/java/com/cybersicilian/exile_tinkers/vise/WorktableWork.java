package com.cybersicilian.exile_tinkers.vise;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.recipe.ITinkerableContainer;
import slimeknights.tconstruct.library.recipe.RecipeResult;
import slimeknights.tconstruct.library.recipe.TinkerRecipeTypes;
import slimeknights.tconstruct.library.recipe.worktable.IModifierWorktableRecipe;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.LazyToolStack;
import slimeknights.tconstruct.tools.recipe.EnchantmentConvertingRecipe;

/**
 * The Tinkers modifier worktable's work at the gunsmith's vise, by hand (#2560; the worktable's menu is retired by
 * Exile Core's {@code RetiredStations}). Every {@code tconstruct:modifier_worktable} recipe runs here as it is, so a
 * pack or mod recipe joins without code: clamp a Tinkers piece (or an enchanted book), lay the recipe's first input
 * on it (a wet sponge or venom to strip a modifier, a slime crystal to extract one into a crystal or to read a book's
 * enchantments into crystals, a compass to sort) and strike with a hammer. Only the first input picks the recipe, so
 * a sponge always strips and a crystal always extracts. The recipe's other inputs (a wet sponge, lapis, gold,
 * dragon's breath) come from the smith's inventory, as a smith reaches for them; what the recipe gives back (crystals,
 * a plain book, the sponge dried) goes to the inventory too.
 *
 * <p>Where the menu offers a list of modifiers to pick from, the vise works the last one (the newest on the piece,
 * as prying takes the last gem): strip or extract again to reach an older one. Book conversion takes the book; a
 * tool's own enchantments are never converted here, so a laid crystal can't eat a clamped tool.
 */
public final class WorktableWork implements ItemFitter {
    public static final WorktableWork INSTANCE = new WorktableWork();

    private WorktableWork() {
    }

    @Override
    public boolean handles(ItemStack held) {
        return held.getItem() instanceof IModifiable || held.is(Items.ENCHANTED_BOOK);
    }

    /** Whether some worktable recipe takes the fitting as one of its inputs (the rest are checked on the strike). */
    @Override
    public boolean fits(ItemStack held, ItemStack fitting) {
        if (!handles(held) || fitting.isEmpty()) {
            return false;
        }
        return recipes().stream().anyMatch(r -> applies(r, held) && keySlot(r, fitting) >= 0);
    }

    @Override
    public boolean seat(ItemStack held, ItemStack fitting, ServerPlayer smith) {
        return false;   // the work may turn the clamped item into another: seatInto does it
    }

    @Override
    public Optional<ItemStack> seatInto(ItemStack held, ItemStack fitting, ServerPlayer smith) {
        if (!handles(held)) {
            return Optional.empty();
        }
        for (IModifierWorktableRecipe recipe : recipes()) {
            if (!applies(recipe, held)) {
                continue;
            }
            Optional<ItemStack> done = work(recipe, held, fitting, smith);
            if (done.isPresent()) {
                return done;
            }
        }
        return Optional.empty();
    }

    @Override
    public ItemStack unseat(ItemStack held, ServerPlayer smith) {
        return ItemStack.EMPTY;   // stripping a modifier costs the recipe's remover: it is laid and struck
    }

    /** One recipe tried with the laid fitting as its key input: what the jaws hold after, or empty if it won't go. */
    private static Optional<ItemStack> work(IModifierWorktableRecipe recipe, ItemStack held, ItemStack fitting,
                                            ServerPlayer smith) {
        int key = keySlot(recipe, fitting);
        if (key < 0) {
            return Optional.empty();
        }
        Slots bench = Slots.gather(recipe, held, fitting.copy(), key, smith);
        if (bench == null || !recipe.matches(bench, smith.level())) {
            return Optional.empty();
        }
        List<ModifierEntry> options = recipe.getModifierOptions(bench);
        if (options.isEmpty()) {
            return Optional.empty();
        }
        ModifierEntry chosen = options.getLast();
        RecipeResult<LazyToolStack> result = recipe.getResult(bench, chosen);
        if (!result.isSuccess()) {
            return Optional.empty();
        }
        LazyToolStack made = result.getResult();
        ItemStack out = made.getStack();
        int shrink = recipe.shrinkToolSlotBy(made);
        recipe.updateInputs(made, bench, chosen, true);
        bench.returnLaid();
        if (ItemStack.isSameItem(out, held)) {
            return Optional.of(out);   // the piece itself, worked
        }
        give(smith, out);   // a crystal out of a book: the jaws keep what is left of what they held
        return Optional.of(held.getCount() > shrink ? held.copyWithCount(held.getCount() - shrink) : ItemStack.EMPTY);
    }

    /** Whether the recipe works on this clamped item at the vise: a book's enchantments, never a tool's. */
    private static boolean applies(IModifierWorktableRecipe recipe, ItemStack held) {
        return !(recipe instanceof EnchantmentConvertingRecipe) || held.is(Items.ENCHANTED_BOOK);
    }

    /**
     * The input slot the laid fitting fills: the recipe's first, when the fitting is one of its items; else -1. Only
     * the first, so a wet sponge laid strips (its own recipe) rather than extracting (where it is the second input).
     */
    private static int keySlot(IModifierWorktableRecipe recipe, ItemStack fitting) {
        return recipe.getInputCount() > 0 && accepts(recipe.getDisplayItems(0), fitting, 1) ? 0 : -1;
    }

    /** Whether a stack is one of an input's items, with at least {@code atLeast} of it. */
    private static boolean accepts(List<ItemStack> shown, ItemStack stack, int atLeast) {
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

    private static List<IModifierWorktableRecipe> recipes() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return List.of();
        }
        RecipeManager manager = server.getRecipeManager();
        return manager.getAllRecipesFor(TinkerRecipeTypes.MODIFIER_WORKTABLE.get()).stream()
                .map(RecipeHolder::value).toList();
    }

    private static void give(ServerPlayer smith, ItemStack stack) {
        if (!stack.isEmpty() && !smith.getInventory().add(stack)) {
            smith.drop(stack, false);
        }
    }

    /**
     * The worktable's slots at the vise: the clamped item, the laid fitting in its key slot, and each other input
     * standing for one of the smith's inventory slots, so what the recipe takes comes out of that slot.
     */
    private static final class Slots implements ITinkerableContainer.Mutable {
        private final ItemStack held;
        private final ServerPlayer smith;
        private final int key;
        /** For each input, the inventory slot it stands for, or -1 for the laid fitting. */
        private final int[] slots;
        private ItemStack laid;

        private Slots(ItemStack held, ServerPlayer smith, int key, int[] slots, ItemStack laid) {
            this.held = held;
            this.smith = smith;
            this.key = key;
            this.slots = slots;
            this.laid = laid;
        }

        /** The bench for a recipe, its other inputs found in the smith's inventory; null when one is missing. */
        static Slots gather(IModifierWorktableRecipe recipe, ItemStack held, ItemStack laid, int key,
                            ServerPlayer smith) {
            Inventory inventory = smith.getInventory();
            int[] slots = new int[recipe.getInputCount()];
            List<Integer> used = new ArrayList<>();
            for (int i = 0; i < slots.length; i++) {
                if (i == key) {
                    slots[i] = -1;
                    continue;
                }
                List<ItemStack> shown = recipe.getDisplayItems(i);
                int need = shown.stream().mapToInt(ItemStack::getCount).min().orElse(1);
                int found = -1;
                for (int s = 0; s < inventory.items.size() && found < 0; s++) {
                    if (!used.contains(s) && accepts(shown, inventory.items.get(s), need)) {
                        found = s;
                    }
                }
                if (found < 0) {
                    return null;
                }
                used.add(found);
                slots[i] = found;
            }
            return new Slots(held, smith, key, slots, laid);
        }

        /** What is left of the laid fitting once the recipe took its share goes back to the smith. */
        void returnLaid() {
            give(smith, laid);
            laid = ItemStack.EMPTY;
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
            return index == key ? laid : smith.getInventory().items.get(slots[index]);
        }

        @Override
        public int getInputCount() {
            return slots.length;
        }

        @Override
        public void setInput(int index, ItemStack stack) {
            if (index == key) {
                laid = stack;
            } else if (index >= 0 && index < slots.length) {
                smith.getInventory().items.set(slots[index], stack);
            }
        }

        @Override
        public void giveItem(ItemStack stack) {
            give(smith, stack);
        }
    }
}
