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
 * Save compatibility for pre-.10 mold stacks. Keep both registry IDs and the component codec.
 * An Item Drain returns the original charge and its empty mold. New pours use the Tinkers table
 * directly, whether fed by faucet or pipe. Only legacy saves should supply these stacks.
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
