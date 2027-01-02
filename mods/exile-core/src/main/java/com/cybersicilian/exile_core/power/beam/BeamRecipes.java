package com.cybersicilian.exile_core.power.beam;

import com.cybersicilian.exile_core.ExileCore;
import com.mojang.serialization.MapCodec;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeSerializer;
import com.cybersicilian.exile_core.smelting.ThermalRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The beam recipe type, and what a beam makes of one item: its beam recipe, else its blasting or smelting result. */
public final class BeamRecipes {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "beam");

    private static final DeferredRegister<RecipeType<?>> TYPES = DeferredRegister.create(Registries.RECIPE_TYPE, ExileCore.MODID);
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, ExileCore.MODID);

    public static final DeferredHolder<RecipeType<?>, RecipeType<BeamRecipe>> TYPE = TYPES.register(ID.getPath(), () -> RecipeType.simple(ID));
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<BeamRecipe>> SERIALIZER =
            SERIALIZERS.register(ID.getPath(), () -> new RecipeSerializer<>() {
                @Override
                public MapCodec<BeamRecipe> codec() { return BeamRecipe.CODEC; }

                @Override
                public StreamCodec<RegistryFriendlyByteBuf, BeamRecipe> streamCodec() { return BeamRecipe.STREAM_CODEC; }
            });

    private BeamRecipes() {}

    static void init(IEventBus modBus) {
        TYPES.register(modBus);
        SERIALIZERS.register(modBus);
    }

    /**
     * What a beam makes of one of {@code stack}: its {@code exile_core:beam} recipe's result; else, blasting falling back
     * to smelting, the result of either; empty when neither takes it. Food is left alone (the campfire and the kitchen
     * cook it), as the kiln leaves it.
     */
    public static ItemStack result(Level level, ItemStack stack) {
        if (stack.isEmpty()) return ItemStack.EMPTY;
        SingleRecipeInput in = new SingleRecipeInput(stack);
        RecipeManager recipes = level.getRecipeManager();
        Optional<RecipeHolder<BeamRecipe>> beam = recipes.getRecipeFor(TYPE.get(), in, level);
        if (beam.isPresent()) return beam.get().value().assemble(in, level.registryAccess());
        Optional<? extends RecipeHolder<? extends AbstractCookingRecipe>> cook = recipes.getRecipeFor(ThermalRecipe.BLAST.get(), in, level);
        if (cook.isEmpty()) cook = recipes.getRecipeFor(ThermalRecipe.FIRING.get(), in, level);
        ItemStack out = cook.map(h -> h.value().assemble(in, level.registryAccess())).orElse(ItemStack.EMPTY);
        return stack.has(DataComponents.FOOD) || out.has(DataComponents.FOOD) ? ItemStack.EMPTY : out;
    }
}
