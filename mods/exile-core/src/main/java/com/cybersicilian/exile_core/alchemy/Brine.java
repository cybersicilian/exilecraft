package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Brine (#1246): water and salt stirred in a Create mixer ({@code data/exile_core/recipe/mixing/brine.json}). It is
 * the alchemy cauldron's brine base (tag {@code exile_core:alchemy_bases/brine}) and the lithium road's feed (#946).
 * One fluid, its bucket and the block a poured bucket leaves; pumps, tanks, spouts and drains take it like any fluid,
 * and a source never multiplies (no infinite brine). It draws as tinted water ({@code client/AlchemyClient}).
 */
public final class Brine {
    /** Sea-grey green, murkier than water (ARGB). */
    public static final int TINT = 0xFF4E8A96;

    static final DeferredRegister<FluidType> TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, ExileCore.MODID);
    static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(BuiltInRegistries.FLUID, ExileCore.MODID);

    public static final DeferredHolder<FluidType, FluidType> TYPE = TYPES.register("brine", () -> new FluidType(
            FluidType.Properties.create().descriptionId("fluid_type." + ExileCore.MODID + ".brine").density(1100)
                    .canExtinguish(true).supportsBoating(true).canHydrate(true)
                    .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
                    .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)));
    public static final DeferredHolder<Fluid, BaseFlowingFluid.Source> SOURCE = DeferredHolder.create(Registries.FLUID, id("brine"));
    public static final DeferredHolder<Fluid, BaseFlowingFluid.Flowing> FLOWING = DeferredHolder.create(Registries.FLUID, id("flowing_brine"));

    public static final DeferredBlock<LiquidBlock> BLOCK = AlchemyRegistry.BLOCKS.register("brine",
            () -> new LiquidBlock(SOURCE.get(), BlockBehaviour.Properties.ofFullCopy(Blocks.WATER).mapColor(MapColor.WARPED_NYLIUM)));
    public static final DeferredItem<BucketItem> BUCKET = AlchemyRegistry.ITEMS.register("brine_bucket",
            () -> new BucketItem(SOURCE.get(), new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1)));

    private static final BaseFlowingFluid.Properties PROPS =
            new BaseFlowingFluid.Properties(TYPE, SOURCE, FLOWING).bucket(BUCKET).block(BLOCK);   // read lazily

    static {
        FLUIDS.register("brine", () -> new BaseFlowingFluid.Source(PROPS));
        FLUIDS.register("flowing_brine", () -> new BaseFlowingFluid.Flowing(PROPS));
    }

    private Brine() {}

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path); }

    /** Registers the fluid; the block and bucket ride on {@link AlchemyRegistry}'s registers. */
    static void init(IEventBus modBus) {
        TYPES.register(modBus);
        FLUIDS.register(modBus);
    }
}
