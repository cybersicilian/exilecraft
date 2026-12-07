package com.cybersicilian.exile_core.lumber;

import com.cybersicilian.exile.rules.work.Rung;
import com.cybersicilian.exile_core.ExileCore;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;

/**
 * What a log saws into (docs/progression/processing-ladders.md, wood). Every rung starts from the log's own planks
 * recipe in the grid, so any wood with a planks recipe saws, modded woods included, and the yield follows that recipe
 * by the rung's {@link Rung#yield}. Sawdust is {@code #c:dusts/wood} (Almost Unified's one item), the fuel table's
 * wood chips.
 */
public final class Sawing {
    /** Hand saws: anything that saws on a sawhorse ({@code #exile_core:tools/saws}; the Tinkers saw). */
    public static final TagKey<Item> SAWS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "tools/saws"));
    /** Sawdust. */
    public static final TagKey<Item> SAWDUST = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "dusts/wood"));

    private Sawing() {}

    /** A log, by tag: the cheap test for loading, before any recipe is looked up. */
    public static boolean isLog(ItemStack stack) {
        return stack.is(ItemTags.LOGS);
    }

    /** The planks one {@code log} gives in the grid, or empty when it has no planks recipe (it doesn't saw). */
    public static ItemStack handPlanks(ServerLevel level, ItemStack log) {
        if (!isLog(log)) return ItemStack.EMPTY;
        CraftingInput in = CraftingInput.of(1, 1, List.of(log.copyWithCount(1)));
        return level.getRecipeManager().getRecipesFor(RecipeType.CRAFTING, in, level).stream()
                .map(h -> h.value().assemble(in, level.registryAccess()))
                .filter(s -> s.is(ItemTags.PLANKS))
                .findFirst().orElse(ItemStack.EMPTY);
    }

    /** True when {@code log} saws: a log with a planks recipe. */
    public static boolean saws(ServerLevel level, ItemStack log) {
        return !handPlanks(level, log).isEmpty();
    }

    /** The planks one log gives at {@code rung}. */
    public static ItemStack planks(ServerLevel level, ItemStack log, Rung rung) {
        ItemStack hand = handPlanks(level, log);
        return hand.isEmpty() ? hand : hand.copyWithCount(rung.yield(hand.getCount()));
    }

    /** {@code count} sawdust, or empty when no item is tagged sawdust (the mod that makes it is not installed). */
    public static ItemStack sawdust(int count) {
        if (count <= 0) return ItemStack.EMPTY;
        return BuiltInRegistries.ITEM.getTag(SAWDUST)
                .flatMap(set -> set.stream().findFirst())
                .map(item -> new ItemStack(item, count))
                .orElse(ItemStack.EMPTY);
    }
}
