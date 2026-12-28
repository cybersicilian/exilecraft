package com.cybersicilian.exile_core.quern;

import com.cybersicilian.exile.rules.work.Rung;
import com.cybersicilian.exile_core.ExileCore;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * What grain grinds into at the quern (docs/progression/processing-ladders.md, grain; #2331). A grain is an item in
 * {@code #exile_core:quern_grain} (wheat and the other cereal crops; the millstone's dyes and bone meal are not a
 * quern's work), and it gives the first, guaranteed result of its {@code create:milling} recipe, as the ore rungs read
 * Create's crushing ({@code dressing/OreDressing}): any cereal Create or an addon mills grinds here too, at the same
 * yield, and the millstone keeps its chance extras. Recipes are read by type id, so Exile Core needs no Create
 * classes; without Create nothing grinds. Answers are kept per recipe manager (a reload makes a new one).
 */
public final class Grinding {
    public static final TagKey<Item> GRAIN = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "quern_grain"));
    static final ResourceLocation MILLING = ResourceLocation.fromNamespaceAndPath("create", "milling");

    private static RecipeManager known;
    private static final Map<Item, ItemStack> GROUND = new HashMap<>();

    static {
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> {
            synchronized (Grinding.class) {
                known = null;
                GROUND.clear();
            }
        });
    }

    private Grinding() {}

    /** A grain, by tag: the cheap test, before any recipe is looked up. */
    public static boolean isGrain(ItemStack stack) { return stack.is(GRAIN); }

    /** The meal one grain gives at Create's millstone (guaranteed result), or empty when it doesn't grind. */
    public static ItemStack handGround(ServerLevel level, ItemStack grain) {
        return isGrain(grain) ? lookUp(level, grain) : ItemStack.EMPTY;
    }

    public static boolean grinds(ServerLevel level, ItemStack grain) { return !handGround(level, grain).isEmpty(); }

    /** The meal one grain gives at {@code rung}. */
    public static ItemStack ground(ServerLevel level, ItemStack grain, Rung rung) {
        ItemStack hand = handGround(level, grain);
        return hand.isEmpty() ? hand : hand.copyWithCount(rung.yield(hand.getCount()));
    }

    private static synchronized ItemStack lookUp(ServerLevel level, ItemStack in) {
        RecipeManager recipes = level.getRecipeManager();
        if (recipes != known) {
            known = recipes;
            GROUND.clear();
        }
        return GROUND.computeIfAbsent(in.getItem(), item -> first(level, recipes, in.copyWithCount(1))).copy();
    }

    private static ItemStack first(ServerLevel level, RecipeManager recipes, ItemStack in) {
        Optional<RecipeType<?>> type = BuiltInRegistries.RECIPE_TYPE.getOptional(MILLING);
        if (type.isEmpty()) return ItemStack.EMPTY;
        for (RecipeHolder<?> holder : recipes.getRecipes()) {
            Recipe<?> recipe = holder.value();
            if (recipe.getType() != type.get() || recipe.getIngredients().size() != 1) continue;
            if (!recipe.getIngredients().get(0).test(in)) continue;
            ItemStack out = recipe.getResultItem(level.registryAccess());
            if (!out.isEmpty()) return out.copy();
        }
        return ItemStack.EMPTY;
    }
}
