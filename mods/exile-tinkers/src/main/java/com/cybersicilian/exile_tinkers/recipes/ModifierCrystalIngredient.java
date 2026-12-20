package com.cybersicilian.exile_tinkers.recipes;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.mojang.serialization.MapCodec;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.crafting.ICustomIngredient;
import net.neoforged.neoforge.common.crafting.IngredientType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.tools.TinkerModifiers;
import slimeknights.tconstruct.tools.item.ModifierCrystalItem;

/**
 * Tinkers requires a regular input even for a crystal-only modifier. Mantle decodes that input without
 * registry access, so serialize just the modifier ID and resolve the crystal item at use time (#3312).
 */
public record ModifierCrystalIngredient(ModifierId modifier) implements ICustomIngredient {
    private static final MapCodec<ModifierCrystalIngredient> CODEC = ResourceLocation.CODEC.fieldOf("modifier")
            .xmap(id -> new ModifierCrystalIngredient(new ModifierId(id)), ModifierCrystalIngredient::modifier);
    private static final DeferredRegister<IngredientType<?>> TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.INGREDIENT_TYPES, ExileTinkers.MODID);
    private static final Supplier<IngredientType<ModifierCrystalIngredient>> TYPE =
            TYPES.register("modifier_crystal", () -> new IngredientType<>(CODEC));

    public static void register(IEventBus bus) {
        TYPES.register(bus);
    }

    @Override
    public boolean test(ItemStack stack) {
        return stack.is(TinkerModifiers.modifierCrystal.asItem())
                && modifier.equals(ModifierCrystalItem.getModifier(stack));
    }

    @Override
    public Stream<ItemStack> getItems() {
        return Stream.of(ModifierCrystalItem.withModifier(modifier));
    }

    @Override
    public boolean isSimple() {
        return false; // Crystals share an item ID but carry different modifiers.
    }

    @Override
    public IngredientType<?> getType() {
        return TYPE.get();
    }
}
