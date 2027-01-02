package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.ToLongBiFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/**
 * Laser power into formed machines (#2347; docs/progression/design-calls-laser-power.md): one beam sink for the formed
 * master block, which hands the beam to the machine's {@link BeamCharge} when its definition takes a beam
 * ({@link #accept}) and takes nothing otherwise. The master is in {@code #oritech:laser_powered}, so a beam on any
 * formed machine's controller is held, not cut; only machines that accept it store anything. Registered through
 * {@link BeamCharge#registerSink(Block, ToLongBiFunction)}, the conditional form: the fork's {@code BeamSinks} keeps one
 * sink a block, and this one chooses by definition.
 */
public final class FormedBeams {
    private static final Map<ResourceLocation, Long> CAPACITY = new ConcurrentHashMap<>();

    private static final Map<ResourceLocation, java.util.function.ToLongBiFunction<FormedMasterBlockEntity, Long>>
            INTAKES = new ConcurrentHashMap<>();

    private FormedBeams() {}

    /** A live store owns both the amount and its current capacity. */
    public static void registerIntake(ResourceLocation id, java.util.function.ToLongBiFunction<FormedMasterBlockEntity, Long> intake) {
        INTAKES.put(id, intake);
    }

    /** The formed machine {@code definition} takes a beam into its charge, up to {@code capacity} FE. */
    public static void accept(ResourceLocation definition, long capacity) { CAPACITY.put(definition, capacity); }

    /** FE the machine took of {@code fe}: 0 for a definition that takes no beam, or when its charge is full. */
    static long sink(BlockEntity be, long fe) {
        if (!(be instanceof FormedMasterBlockEntity master)) return 0;
        var intake = INTAKES.get(master.definition());
        if (intake != null) return intake.applyAsLong(master, fe);
        Long cap = CAPACITY.get(master.definition());
        return cap == null ? 0 : BeamCharge.fill(be, fe, cap);
    }

    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {}

        @SubscribeEvent
        public static void setup(FMLCommonSetupEvent e) { e.enqueueWork(FormedBeams::register); }
    }

    private static void register() {
        if (ModList.get().isLoaded("oritech") && !BeamCharge.registerSink(FormRegistry.MASTER.get(), FormedBeams::sink)) {
            ExileCore.LOGGER.warn("Formed beams: no Oritech laser sink for the formed master; formed machines take no beam");
        }
    }
}
