package com.cybersicilian.exile_tinkers.molten;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Create's pour for every molten metal (docs/progression/design-calls-mod-wave-1201-d.md): a spout fills Create:
 * Molten Metals' ingot mold with 90 mB of any {@code #c:molten_<metal>}, a fan's splashing quenches it into the ingot
 * and gives the mold back, and an item drain pours it out again. The port ships one filled mold per metal for its own
 * fourteen fluids only; this one item carries the fluid it holds ({@link #MOLD_FLUID}) instead, so the same three
 * recipes, generated per metal by {@code tools/progression/generators/_waves/fit_wave_1201_molten.py}, cover every
 * metal the pack melts, on Tinkers' fluids at Tinkers' 90 mB an ingot. The recipe also sets
 * {@code minecraft:dyed_color} to the metal's colour, which tints the molten face ({@code client.MoldPourClient}).
 *
 * <p>Kept apart from the rest of Exile Tinkers: one call, {@link #register}, from the mod's constructor.
 */
public final class MoldPour {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileTinkers.MODID);
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileTinkers.MODID);

    /** The molten fluid a filled mold holds, a fluid id. Recipes match on it ({@code neoforge:components}). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ResourceLocation>> MOLD_FLUID =
            COMPONENTS.registerComponentType("mold_fluid",
                    b -> b.persistent(ResourceLocation.CODEC).networkSynchronized(ResourceLocation.STREAM_CODEC));

    /** An ingot mold holding one ingot's worth of molten metal. Molten metal doesn't stack. */
    public static final DeferredItem<FilledMold> FILLED_INGOT_MOLD =
            ITEMS.register("filled_ingot_mold", () -> new FilledMold(new Item.Properties().stacksTo(1)));

    private MoldPour() {
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        COMPONENTS.register(modBus);
    }

    /** The fluid a stack holds, or empty when it names none or one that isn't registered. */
    public static Fluid fluidOf(ItemStack stack) {
        ResourceLocation id = stack.get(MOLD_FLUID.get());
        return id == null ? Fluids.EMPTY : BuiltInRegistries.FLUID.get(id);
    }

    /** Named for what it holds: "Molten Cobalt Ingot Mold". */
    public static final class FilledMold extends Item {
        public FilledMold(Properties properties) {
            super(properties);
        }

        @Override
        public Component getName(ItemStack stack) {
            Fluid fluid = fluidOf(stack);
            if (fluid == Fluids.EMPTY) return super.getName(stack);
            return Component.translatable(getDescriptionId() + ".of", fluid.getFluidType().getDescription());
        }
    }
}
