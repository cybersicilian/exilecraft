package com.cybersicilian.exile_core.stock;

import com.cybersicilian.exile.rules.work.Rung;
import com.cybersicilian.exile.rules.work.Stock;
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
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * What metal stock works into (docs/progression/processing-ladders.md, metal stock; #2337). Every rung reads the recipe
 * the machine above it runs for the same step, so any metal those machines (or an addon) take works here too:
 * <ul>
 *   <li>beating: an ingot ({@code #c:ingots}) gives its {@code create:pressing} recipe's result (Create's sheets, the
 *       {@code #c:plates} forms);</li>
 *   <li>drawing: an ingot yields rods and a plate yields wire. Prefer the rolling mill, then a matching
 *       powered saw cut, so an ingot rolled for sheet still has a rod route;</li>
 *   <li>filing: a metal rod ({@link #RODS}) gives {@link Stock#SCREWS_PER_ROD} of the first {@code #c:screws} item.</li>
 * </ul>
 * Recipes are read by type id, so Exile Core needs no Create or Additions classes; without them nothing beats or draws.
 * Answers are kept per recipe manager (a reload makes a new one).
 */
public final class MetalStock {
    public static final TagKey<Item> PLATES = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "plates"));
    private static final TagKey<Item> WIRES = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "wires"));
    public static final TagKey<Item> SCREWS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "screws"));
    /** Metal rods that take a thread: {@code #c:rods} less the wooden, blaze and breeze ones. */
    public static final TagKey<Item> RODS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "metal_stock/rods"));
    /** Files ({@code #exile_core:tools/files}; the Tinkers file, #2333). */
    public static final TagKey<Item> FILES = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "tools/files"));
    static final ResourceLocation PRESSING = ResourceLocation.fromNamespaceAndPath("create", "pressing");
    private static final ResourceLocation CUTTING = ResourceLocation.fromNamespaceAndPath("create", "cutting");
    static final ResourceLocation ROLLING = ResourceLocation.fromNamespaceAndPath("createaddition", "rolling");

    private static RecipeManager known;
    private static final Map<Item, ItemStack> PRESSED = new HashMap<>();
    private static final Map<Item, ItemStack> ROLLED = new HashMap<>();

    static {
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> {
            synchronized (MetalStock.class) {
                known = null;
                PRESSED.clear();
                ROLLED.clear();
            }
        });
    }

    private MetalStock() {}

    /** The plate one ingot gives under Create's press, or empty when it doesn't press. */
    public static ItemStack pressed(ServerLevel level, ItemStack ingot) {
        return ingot.is(Tags.Items.INGOTS) ? lookUp(level, ingot, PRESSING, PRESSED) : ItemStack.EMPTY;
    }

    /** The matching rod or wire batch, independent of the order of unrelated mill recipes. */
    public static ItemStack rolled(ServerLevel level, ItemStack piece) {
        return piece.is(Tags.Items.INGOTS) || piece.is(PLATES) ? lookUp(level, piece, ROLLING, ROLLED) : ItemStack.EMPTY;
    }

    /** The screws one rod files into, or empty when it isn't a metal rod or no screw item is known. */
    public static ItemStack filed(ItemStack rod) {
        if (!rod.is(RODS)) return ItemStack.EMPTY;
        return BuiltInRegistries.ITEM.getTag(SCREWS).flatMap(set -> set.stream().findFirst())
                .map(item -> new ItemStack(item.value(), Stock.SCREWS_PER_ROD)).orElse(ItemStack.EMPTY);
    }

    /** Ingots, plates or metal rods, by tag: the cheap test either side can make, before any recipe is looked up. */
    public static boolean isStock(ItemStack stack) {
        return stack.is(Tags.Items.INGOTS) || stack.is(PLATES) || stack.is(RODS);
    }

    public static boolean beats(ServerLevel level, ItemStack ingot) {
        return !pressed(level, ingot).isEmpty();
    }

    public static boolean draws(ServerLevel level, ItemStack piece) {
        return !rolled(level, piece).isEmpty();
    }

    public static boolean files(ItemStack rod) {
        return !filed(rod).isEmpty();
    }

    /** What {@code made} (the machine's result for one piece) comes to at {@code rung}. */
    public static ItemStack at(ItemStack made, Rung rung) {
        return made.isEmpty() ? made : made.copyWithCount(rung.yield(made.getCount()));
    }

    /** An iron ingot, to show as the thing wanted. */
    static ItemStack ingotSample() {
        return new ItemStack(Items.IRON_INGOT);
    }

    private static synchronized ItemStack lookUp(ServerLevel level, ItemStack in, ResourceLocation typeId, Map<Item, ItemStack> cache) {
        RecipeManager recipes = level.getRecipeManager();
        if (recipes != known) {
            known = recipes;
            PRESSED.clear();
            ROLLED.clear();
        }
        return cache.computeIfAbsent(in.getItem(), item -> {
            ItemStack piece = in.copyWithCount(1);
            if (typeId.equals(PRESSING)) return first(level, recipes, piece, PRESSING, PLATES);
            TagKey<Item> form = piece.is(PLATES) ? WIRES : RODS;
            ItemStack drawn = first(level, recipes, piece, ROLLING, form);
            // Aluminium rolls into sheet. Read the rod cut for the vise and shop instead.
            return drawn.isEmpty() ? first(level, recipes, piece, CUTTING, form) : drawn;
        }).copy();
    }

    /** Only single-piece recipes producing the requested form are stock operations. */
    private static ItemStack first(ServerLevel level, RecipeManager recipes, ItemStack in,
                                   ResourceLocation typeId, TagKey<Item> form) {
        Optional<RecipeType<?>> type = BuiltInRegistries.RECIPE_TYPE.getOptional(typeId);
        if (type.isEmpty()) return ItemStack.EMPTY;
        for (RecipeHolder<?> holder : recipes.getRecipes()) {
            Recipe<?> recipe = holder.value();
            if (recipe.getType() != type.get() || recipe.getIngredients().size() != 1) continue;
            if (!recipe.getIngredients().get(0).test(in)) continue;
            ItemStack out = recipe.getResultItem(level.registryAccess());
            if (!out.isEmpty() && out.is(form)) return out.copy();
        }
        return ItemStack.EMPTY;
    }
}
