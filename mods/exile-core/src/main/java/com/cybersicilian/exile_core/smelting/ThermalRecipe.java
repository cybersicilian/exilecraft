package com.cybersicilian.exile_core.smelting;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.CookingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SimpleCookingSerializer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Pack heat tables. The kiln, hearth and beam share the ingredients, never the vanilla furnace recipe types. */
public final class ThermalRecipe extends AbstractCookingRecipe {
    private static final DeferredRegister<RecipeType<?>> TYPES =
            DeferredRegister.create(Registries.RECIPE_TYPE, ExileCore.MODID);
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, ExileCore.MODID);

    public static final DeferredHolder<RecipeType<?>, RecipeType<ThermalRecipe>> FIRING =
            TYPES.register("firing", () -> RecipeType.simple(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "firing")));
    public static final DeferredHolder<RecipeType<?>, RecipeType<ThermalRecipe>> BLAST =
            TYPES.register("blast", () -> RecipeType.simple(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "blast")));

    private static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<ThermalRecipe>> FIRING_CODEC =
            SERIALIZERS.register("firing", () -> serializer(FIRING.get(), 200));
    private static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<ThermalRecipe>> BLAST_CODEC =
            SERIALIZERS.register("blast", () -> serializer(BLAST.get(), 100));

    static void init(IEventBus bus) {
        TYPES.register(bus);
        SERIALIZERS.register(bus);
    }

    private static SimpleCookingSerializer<ThermalRecipe> serializer(RecipeType<ThermalRecipe> type, int ticks) {
        return new SimpleCookingSerializer<>((group, category, ingredient, result, xp, time) ->
                new ThermalRecipe(type, group, category, ingredient, result, xp, time), ticks);
    }

    private ThermalRecipe(RecipeType<ThermalRecipe> type, String group, CookingBookCategory category,
            Ingredient ingredient, ItemStack result, float xp, int ticks) {
        super(type, group, category, ingredient, result, xp, ticks);
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return type == BLAST.get() ? BLAST_CODEC.get() : FIRING_CODEC.get();
    }

    @Override
    public ItemStack getToastSymbol() {
        return new ItemStack(type == BLAST.get() ? SmeltingRegistry.BLAST_FURNACE_ITEM.get()
                : com.cybersicilian.exile_core.pottery.PotteryRegistry.PIT_KILN.get());
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    /** Convert after conditions and removal rules, retaining the parsed ingredient and all result components. */
    public static RecipeHolder<?> migrate(RecipeHolder<?> holder, HolderLookup.Provider registries) {
        if (!(holder.value() instanceof AbstractCookingRecipe source)) return holder;
        RecipeType<?> old = source.getType();
        if (old != RecipeType.SMELTING && old != RecipeType.BLASTING) return holder;
        RecipeType<ThermalRecipe> target = old == RecipeType.BLASTING ? BLAST.get() : FIRING.get();
        ResourceLocation id = holder.id();
        ThermalRecipe recipe = new ThermalRecipe(target, source.getGroup(), source.category(),
                source.getIngredients().getFirst(), source.getResultItem(registries).copy(),
                source.getExperience(), source.getCookingTime());
        return new RecipeHolder<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "thermal/" + id.getNamespace() + "/" + id.getPath()), recipe);
    }
}
