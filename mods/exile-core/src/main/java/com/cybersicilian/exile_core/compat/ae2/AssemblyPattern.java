package com.cybersicilian.exile_core.compat.ae2;

import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsTooltip;
import appeng.api.ids.AEComponents;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.blockentity.crafting.IMolecularAssemblerSupportedPattern;
import appeng.crafting.pattern.AECraftingPattern;
import com.cybersicilian.exile.rules.CraftGrid;
import com.cybersicilian.exile_core.crafting.GridShapedRecipe;
import java.util.List;
import java.util.Objects;
import javax.annotation.Nullable;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;

/** The pattern stores every cell. The assembler holds counted stacks and validates them before spending one batch. */
public final class AssemblyPattern implements IMolecularAssemblerSupportedPattern {
    private final AEItemKey definition;
    private final RecipeHolder<?> holder;
    private final GridShapedRecipe recipe;
    private final PackedGrid<AEItemKey> grid;
    private final Input[] inputs;
    private final List<GenericStack> outputs;
    private final ItemStack[] returns;

    static boolean supports(@Nullable RecipeHolder<?> holder) {
        return holder != null && holder.value().getClass() == GridShapedRecipe.class
                && !holder.value().canCraftInDimensions(CraftGrid.HAND_MAX, CraftGrid.HAND_MAX)
                && holder.value().canCraftInDimensions(CraftGrid.MAX, CraftGrid.MAX);
    }

    AssemblyPattern(AEItemKey definition, Level level) {
        this.definition = definition;
        var data = Objects.requireNonNull(definition.get(AEComponents.ENCODED_CRAFTING_PATTERN));
        holder = level.getRecipeManager().byKey(data.recipeId()).orElseThrow();
        if (!supports(holder) || data.containsMissingContent()) throw new IllegalArgumentException("Unavailable assembly");
        recipe = (GridShapedRecipe) holder.value();
        if (data.inputs().size() != recipe.getWidth() * recipe.getHeight()
                || data.inputs().stream().anyMatch(s -> !s.isEmpty() && s.getCount() != 1))
            throw new IllegalArgumentException("Invalid assembly layout");
        var original = CraftingInput.of(recipe.getWidth(), recipe.getHeight(), data.inputs());
        if (!recipe.matches(original, level)) throw new IllegalArgumentException("Changed assembly ingredients");
        var output = recipe.assemble(original, level.registryAccess());
        if (output.isEmpty() || !ItemStack.matches(output, data.result()))
            throw new IllegalArgumentException("Changed assembly output");
        outputs = List.of(Objects.requireNonNull(GenericStack.fromItemStack(output)));
        grid = new PackedGrid<>(data.inputs().stream().map(AEItemKey::of).toList(),
                AECraftingPattern.CRAFTING_GRID_SLOTS, AEItemKey::getMaxStackSize);
        var left = recipe.getRemainingItems(original);
        inputs = new Input[grid.bill().size()];
        returns = new ItemStack[inputs.length];
        for (int i = 0; i < inputs.length; i++) {
            var slot = grid.bill().get(i);
            ItemStack rest = left.get(slot.firstCell());
            int quantity = rest.getCount() * slot.count();
            if (!rest.isEmpty() && (rest.getCount() != 1 || quantity > rest.getMaxStackSize()))
                throw new IllegalArgumentException("Remainder does not fit");
            returns[i] = rest.copyWithCount(quantity);
            inputs[i] = new Input(slot.key(), slot.count(), AEItemKey.of(rest));
        }
    }

    private record Input(AEItemKey key, int count, @Nullable AEItemKey remainder) implements IPatternDetails.IInput {
        @Override public GenericStack[] getPossibleInputs() { return new GenericStack[]{new GenericStack(key, 1)}; }
        @Override public long getMultiplier() { return count; }
        @Override public boolean isValid(AEKey candidate, Level level) { return key.equals(candidate); }
        @Override public AEKey getRemainingKey(AEKey candidate) { return key.equals(candidate) ? remainder : null; }
    }

    RecipeHolder<?> holder() { return holder; }
    boolean current(Level level) { return level.getRecipeManager().byKey(holder.id()).orElse(null) == holder; }
    @Override public AEItemKey getDefinition() { return definition; }
    @Override public IInput[] getInputs() { return inputs; }
    @Override public List<GenericStack> getOutputs() { return outputs; }
    @Override public int hashCode() { return definition.hashCode(); }
    @Override public boolean equals(Object o) { return o instanceof AssemblyPattern p && definition.equals(p.definition); }
    @Override public boolean isSlotEnabled(int slot) { return slot >= 0 && slot < inputs.length; }
    public int slotLimit(int slot) { return isSlotEnabled(slot) ? inputs[slot].count : 1; }
    @Override public boolean isItemValid(int slot, AEItemKey item, Level level) {
        return isSlotEnabled(slot) && inputs[slot].key.equals(item);
    }

    /** Check the whole delivery before either machine commits to the job or drains a counter. */
    boolean accepts(KeyCounter[] table) {
        if (table.length != inputs.length) return false;
        for (int i = 0; i < table.length; i++) {
            var input = inputs[i];
            if (table[i] == null || table[i].get(input.key) != input.count) return false;
            for (var entry : table[i])
                if (entry.getLongValue() != 0 && !entry.getKey().equals(input.key)) return false;
        }
        return true;
    }

    @Override public void fillCraftingGrid(KeyCounter[] table, CraftingGridAccessor target) {
        if (!accepts(table)) throw new IllegalArgumentException("Wrong assembly delivery");
        for (int i = 0; i < inputs.length; i++) {
            var input = inputs[i];
            table[i].remove(input.key, input.count);
            target.set(i, input.key.toStack(input.count));
        }
    }

    @Override public ItemStack assemble(CraftingInput packed, Level level) {
        if (!current(level) || packed.size() < inputs.length) return ItemStack.EMPTY;
        for (int i = 0; i < packed.size(); i++) {
            var stack = packed.getItem(i);
            if (i >= inputs.length ? !stack.isEmpty() : !grid.matches(i, AEItemKey.of(stack), stack.getCount()))
                return ItemStack.EMPTY;
        }
        var cells = NonNullList.withSize(recipe.getWidth() * recipe.getHeight(), ItemStack.EMPTY);
        for (int i = 0; i < cells.size(); i++) {
            int slot = grid.slot(i);
            if (slot >= 0) cells.set(i, packed.getItem(slot).copyWithCount(1));
        }
        var full = CraftingInput.of(recipe.getWidth(), recipe.getHeight(), cells);
        return recipe.matches(full, level) ? recipe.assemble(full, level.registryAccess()) : ItemStack.EMPTY;
    }

    @Override public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        var result = NonNullList.withSize(input.size(), ItemStack.EMPTY);
        for (int i = 0; i < returns.length; i++) result.set(i, returns[i].copy());
        return result;
    }

    @Override public PatternDetailsTooltip getTooltip(Level level, TooltipFlag flags) {
        var tooltip = new PatternDetailsTooltip(PatternDetailsTooltip.OUTPUT_TEXT_CRAFTS);
        tooltip.addInputsAndOutputs(this);
        tooltip.addProperty(Component.literal(recipe.getWidth() + " × " + recipe.getHeight()));
        return tooltip;
    }
}
