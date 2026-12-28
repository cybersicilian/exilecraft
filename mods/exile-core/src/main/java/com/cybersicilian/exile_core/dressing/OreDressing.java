package com.cybersicilian.exile_core.dressing;

import com.cybersicilian.exile.rules.work.Rung;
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
 * What ore dresses into (docs/progression/processing-ladders.md, ore; #2336). Every rung reads the recipe Create's own
 * machine runs for the same step, so any ore Create (or an addon) crushes and washes dresses here too, and the yield
 * follows that recipe by the rung's {@link Rung#yield}:
 * <ul>
 *   <li>breaking: a raw ore ({@code #c:raw_materials}) gives its {@code create:crushing} recipe's first, guaranteed
 *       result (Create's {@code crushed_raw_*});</li>
 *   <li>washing: a crushed ore ({@code #create:crushed_raw_materials}) gives its {@code create:splashing} recipe's
 *       first, guaranteed result (nuggets); the chance extras stay the fan's.</li>
 * </ul>
 * Recipes are read by type id, so Exile Core needs no Create classes; without Create nothing dresses. Answers are kept
 * per recipe manager (a reload makes a new one).
 */
public final class OreDressing {
    public static final TagKey<Item> CRUSHED = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("create", "crushed_raw_materials"));
    static final ResourceLocation CRUSHING = ResourceLocation.fromNamespaceAndPath("create", "crushing");
    static final ResourceLocation SPLASHING = ResourceLocation.fromNamespaceAndPath("create", "splashing");

    private static RecipeManager known;
    private static final Map<Item, ItemStack> BROKEN = new HashMap<>();
    private static final Map<Item, ItemStack> WASHED = new HashMap<>();

    static {
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> {
            synchronized (OreDressing.class) {
                known = null;
                BROKEN.clear();
                WASHED.clear();
            }
        });
    }

    private OreDressing() {}

    /** A raw ore, by tag: the cheap test, before any recipe is looked up. */
    public static boolean isRaw(ItemStack stack) {
        return stack.is(Tags.Items.RAW_MATERIALS);
    }

    /** A crushed ore, by tag. */
    public static boolean isCrushed(ItemStack stack) {
        return stack.is(CRUSHED);
    }

    /** The crushed ore one raw ore gives on Create's wheels (guaranteed result), or empty when it doesn't break. */
    public static ItemStack handBroken(ServerLevel level, ItemStack raw) {
        return isRaw(raw) ? lookUp(level, raw, CRUSHING, BROKEN) : ItemStack.EMPTY;
    }

    /** What one crushed ore washes into at Create's fan (guaranteed result), or empty when it doesn't wash. */
    public static ItemStack handWashed(ServerLevel level, ItemStack crushed) {
        return isCrushed(crushed) ? lookUp(level, crushed, SPLASHING, WASHED) : ItemStack.EMPTY;
    }

    public static boolean breaks(ServerLevel level, ItemStack raw) {
        return !handBroken(level, raw).isEmpty();
    }

    public static boolean washes(ServerLevel level, ItemStack crushed) {
        return !handWashed(level, crushed).isEmpty();
    }

    /** The crushed ore one raw ore gives at {@code rung}. */
    public static ItemStack broken(ServerLevel level, ItemStack raw, Rung rung) {
        return at(handBroken(level, raw), rung);
    }

    /** What one crushed ore washes into at {@code rung}. */
    public static ItemStack washed(ServerLevel level, ItemStack crushed, Rung rung) {
        return at(handWashed(level, crushed), rung);
    }

    /** A crushed ore to show as the thing wanted (the tag's first; raw iron when Create is absent). */
    public static ItemStack crushedSample() {
        return BuiltInRegistries.ITEM.getTag(CRUSHED).flatMap(set -> set.stream().findFirst())
                .map(item -> new ItemStack(item.value())).orElseGet(() -> new ItemStack(Items.RAW_IRON));
    }

    /** {@code count} gangue: gravel, the rock that comes away from the ore. */
    public static ItemStack gangue(int count) {
        return count <= 0 ? ItemStack.EMPTY : new ItemStack(Items.GRAVEL, count);
    }

    private static ItemStack at(ItemStack hand, Rung rung) {
        return hand.isEmpty() ? hand : hand.copyWithCount(rung.yield(hand.getCount()));
    }

    private static synchronized ItemStack lookUp(ServerLevel level, ItemStack in, ResourceLocation typeId, Map<Item, ItemStack> cache) {
        RecipeManager recipes = level.getRecipeManager();
        if (recipes != known) {
            known = recipes;
            BROKEN.clear();
            WASHED.clear();
        }
        return cache.computeIfAbsent(in.getItem(), item -> first(level, recipes, in.copyWithCount(1), typeId)).copy();
    }

    private static ItemStack first(ServerLevel level, RecipeManager recipes, ItemStack in, ResourceLocation typeId) {
        Optional<RecipeType<?>> type = BuiltInRegistries.RECIPE_TYPE.getOptional(typeId);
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
