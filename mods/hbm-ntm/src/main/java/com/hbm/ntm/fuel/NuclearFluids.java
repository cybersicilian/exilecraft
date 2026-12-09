package com.hbm.ntm.fuel;

import com.hbm.ntm.HbmNtm;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * The fuel cycle's fluids (#2523): hydrogen fluoride and uranium hexafluoride at three grades. Upstream UF6 was
 * {@code Fluids.UF6} in NTM's own fluid system (HF is new: upstream fluorinates with fluorite directly); here each is a
 * NeoForge fluid, so pumps, pipes, tanks and Oritech's centrifuge carry it like any other. Neither may be poured into the world: no block, and the
 * bucket is sealed ({@link SealedBucketItem}). One grade per fluid lets the cascade pipe one centrifuge into the next.
 */
public final class NuclearFluids {
    static final DeferredRegister<FluidType> TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, HbmNtm.MODID);
    static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(BuiltInRegistries.FLUID, HbmNtm.MODID);

    /** One registered fluid: its type, source and flowing forms, its sealed bucket and the tint it draws in (ARGB). */
    public record Chemical(String id, DeferredHolder<FluidType, FluidType> type,
                           DeferredHolder<Fluid, BaseFlowingFluid.Source> source,
                           DeferredHolder<Fluid, BaseFlowingFluid.Flowing> flowing,
                           DeferredItem<SealedBucketItem> bucket, int tint) {}

    /** HF: a fuming liquid, kept cold. Made from fluorspar and sulfuric acid; recovered when UF6 is deconverted. */
    public static final Chemical HYDROGEN_FLUORIDE = register("hydrogen_fluoride", 0xFFD8E8E0, 1150, 290);
    /** Natural UF6, straight from fluorination: the cascade's feed. A heavy gas, carried warm. */
    public static final Chemical URANIUM_HEXAFLUORIDE = register("uranium_hexafluoride", 0xFFE8E0B0, 5100, 340);
    public static final Chemical REACTOR_GRADE_UF6 = register("reactor_grade_uranium_hexafluoride", 0xFFC8E070, 5100, 340);
    public static final Chemical WEAPONS_GRADE_UF6 = register("weapons_grade_uranium_hexafluoride", 0xFF90E040, 5100, 340);

    public static final List<Chemical> ALL = List.of(HYDROGEN_FLUORIDE, URANIUM_HEXAFLUORIDE, REACTOR_GRADE_UF6, WEAPONS_GRADE_UF6);

    /** UF6 by grade; depleted tails leave the centrifuge as a solid, so they have none. */
    public static final Map<UraniumGrade, Chemical> UF6 = Map.of(
            UraniumGrade.NATURAL, URANIUM_HEXAFLUORIDE,
            UraniumGrade.REACTOR, REACTOR_GRADE_UF6,
            UraniumGrade.WEAPONS, WEAPONS_GRADE_UF6);

    private NuclearFluids() {}

    private static Chemical register(String id, int tint, int density, int temperature) {
        DeferredHolder<FluidType, FluidType> type = TYPES.register(id, () -> new FluidType(FluidType.Properties.create()
                .descriptionId("fluid_type." + HbmNtm.MODID + "." + id).density(density).temperature(temperature)
                .canExtinguish(false).canHydrate(false).canDrown(false).canSwim(false).supportsBoating(false)
                .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
                .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)));
        DeferredHolder<Fluid, BaseFlowingFluid.Source> source = DeferredHolder.create(Registries.FLUID, HbmNtm.id(id));
        DeferredHolder<Fluid, BaseFlowingFluid.Flowing> flowing = DeferredHolder.create(Registries.FLUID, HbmNtm.id("flowing_" + id));
        DeferredItem<SealedBucketItem> bucket = NuclearItems.ITEMS.register(id + "_bucket",
                () -> new SealedBucketItem(source.get(), new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1)));
        BaseFlowingFluid.Properties props = new BaseFlowingFluid.Properties(type, source, flowing).bucket(bucket);   // no block
        FLUIDS.register(id, () -> new BaseFlowingFluid.Source(props));
        FLUIDS.register("flowing_" + id, () -> new BaseFlowingFluid.Flowing(props));
        return new Chemical(id, type, source, flowing, bucket, tint);
    }

    public static void init(IEventBus modBus) {
        TYPES.register(modBus);
        FLUIDS.register(modBus);
    }
}
