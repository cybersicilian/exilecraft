package com.cybersicilian.exile_core.food.larder;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import org.jetbrains.annotations.Nullable;

/**
 * Brewin' and Chewin's fermenting recipes as the keg's worker reads them (#2806, {@link KegWork}), with no compile
 * dependency on the mod: the item inputs through the vanilla {@link Recipe#getIngredients}, the result through
 * {@link Recipe#getResultItem} (a drink, for a fluid result, as {@code KegFermentingMixin} reads it), and the base fluid
 * (water, milk, a spirit) by encoding the recipe with its own serializer's codec, which writes the same
 * {@code base_fluid} a recipe file has.
 */
final class KegBrews {
    static final ResourceLocation FERMENTING = ResourceLocation.fromNamespaceAndPath("brewinandchewin", "fermenting");

    /** A recipe's base fluid: which fluids do, how many mB a batch takes, and a filled bucket to show a worker. */
    record Base(Predicate<Fluid> fluid, int mb, ItemStack ghost) {
        boolean holds(FluidStack tank) {
            return !tank.isEmpty() && fluid.test(tank.getFluid());
        }

        /** A bucket or bottle of a fluid this base takes. */
        boolean fills(ItemStack s) {
            return FluidUtil.getFluidContained(s).filter(f -> fluid.test(f.getFluid())).isPresent();
        }
    }

    /** One batch: its recipe, its item inputs (none empty) and its base fluid, if it has one. */
    record Brew(RecipeHolder<?> recipe, List<Ingredient> inputs, Optional<Base> base) {}

    /** The recipe each ordered item was last found to be made by, checked again on each use (recipes reload). */
    private static final Map<Item, ResourceLocation> BY_ORDER = new ConcurrentHashMap<>();
    /** Each recipe's base fluid, by the recipe object (a reload makes new ones). */
    private static final Map<Recipe<?>, Optional<Base>> BASES = Collections.synchronizedMap(new WeakHashMap<>());

    private KegBrews() {}

    /** The fermenting recipe that turns out {@code order} (the first by id when several do), else empty. */
    static Optional<Brew> forOrder(ServerLevel level, ItemStack order) {
        RecipeType<?> type = type();
        if (type == null || order.isEmpty()) return Optional.empty();
        ResourceLocation known = BY_ORDER.get(order.getItem());
        Optional<RecipeHolder<?>> hit = known == null ? Optional.empty() : level.getRecipeManager().byKey(known)
                .filter(h -> makes(level, h, type, order));
        if (hit.isEmpty()) {
            hit = level.getRecipeManager().getRecipes().stream().filter(h -> makes(level, h, type, order))
                    .min(Comparator.comparing(h -> h.id().toString()));
            hit.ifPresent(h -> BY_ORDER.put(order.getItem(), h.id()));
        }
        return hit.map(h -> brew(level, h));
    }

    /** The fermenting recipe {@code id} (the keg's last batch), else empty. */
    static Optional<Brew> byId(ServerLevel level, @Nullable ResourceLocation id) {
        RecipeType<?> type = type();
        if (type == null || id == null) return Optional.empty();
        return level.getRecipeManager().byKey(id).filter(h -> h.value().getType() == type).map(h -> brew(level, h));
    }

    private static @Nullable RecipeType<?> type() {
        return BuiltInRegistries.RECIPE_TYPE.getOptional(FERMENTING).orElse(null);
    }

    private static boolean makes(ServerLevel level, RecipeHolder<?> h, RecipeType<?> type, ItemStack order) {
        return h.value().getType() == type && h.value().getResultItem(level.registryAccess()).is(order.getItem());
    }

    private static Brew brew(ServerLevel level, RecipeHolder<?> h) {
        List<Ingredient> inputs = h.value().getIngredients().stream().filter(i -> !i.isEmpty()).toList();
        return new Brew(h, inputs, BASES.computeIfAbsent(h.value(), r -> base(level, r)));
    }

    /** The recipe's {@code base_fluid}, read through its own codec; empty when it has none or it can't be read. */
    private static Optional<Base> base(ServerLevel level, Recipe<?> recipe) {
        JsonObject json;
        try {
            json = encode(level, recipe).getAsJsonObject();
        } catch (RuntimeException e) {
            return Optional.empty();
        }
        if (!json.has("base_fluid") || !json.get("base_fluid").isJsonObject()) return Optional.empty();
        JsonObject b = json.getAsJsonObject("base_fluid");
        int mb = GsonHelper.getAsInt(b, "amount", 1000);
        JsonObject in = b.has("ingredient") && b.get("ingredient").isJsonObject() ? b.getAsJsonObject("ingredient") : b;
        String tag = GsonHelper.getAsString(in, "tag", null);
        if (tag != null) {
            TagKey<Fluid> t = TagKey.create(Registries.FLUID, ResourceLocation.parse(tag.startsWith("#") ? tag.substring(1) : tag));
            Fluid shown = BuiltInRegistries.FLUID.getTag(t).flatMap(n -> n.stream().findFirst()).map(h -> h.value()).orElse(Fluids.EMPTY);
            return Optional.of(new Base(f -> f.defaultFluidState().is(t), mb, bucket(shown)));
        }
        String id = GsonHelper.getAsString(in, "id", GsonHelper.getAsString(in, "fluid", null));
        if (id == null) return Optional.empty();
        Optional<Fluid> exact = BuiltInRegistries.FLUID.getOptional(ResourceLocation.parse(id));
        return exact.map(fl -> new Base(f -> f.isSame(fl), mb, bucket(fl)));
    }

    /** The recipe's {@code temperature} (1 freezing to 5 hot), else 3, room, when it names none or can't be read. */
    static int temperature(ServerLevel level, Recipe<?> recipe) {
        try {
            return GsonHelper.getAsInt(encode(level, recipe).getAsJsonObject(), "temperature", 3);
        } catch (RuntimeException e) {
            return 3;
        }
    }

    private static ItemStack bucket(Fluid f) {
        Item b = f.getBucket();
        return b == Items.AIR ? ItemStack.EMPTY : new ItemStack(b);
    }

    @SuppressWarnings("unchecked")
    private static <R extends Recipe<?>> JsonElement encode(ServerLevel level, R recipe) {
        RecipeSerializer<R> s = (RecipeSerializer<R>) recipe.getSerializer();
        return s.codec().codec().encodeStart(level.registryAccess().createSerializationContext(JsonOps.INSTANCE), recipe)
                .getOrThrow();
    }
}
