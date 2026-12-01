package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.boost.MachineBoosts;
import com.cybersicilian.exile_core.power.ElectricHeater;
import com.cybersicilian.exile_core.power.GeothermalVents;
import com.cybersicilian.exile_core.power.VentCapBlock;
import com.simibubi.create.api.boiler.BoilerHeater;
import com.simibubi.create.content.equipment.goggles.GogglesItem;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

/**
 * Create (mod id {@code create}). Engineering: placing a machine from {@code machine_xp/create.json} pays its builder
 * (via {@link MachineBuilding}); zinc ore trains Mining ({@code skill_xp/create.json}); seats, toolboxes and the
 * schematic table are furniture ({@code furniture/create.json}). Deployers act as fake players and train nothing.
 * Engineering's diagnose unlock ({@link Diagnose}) counts a held wrench as goggles, so Create's overlay reads machines.
 * Field Repair and Overclock ({@link MachineWrench}) and Percussive Maintenance's thump ({@link Thump}) work on the
 * machines Create pops ({@link CreateBreaks}).
 *
 * <p>TODO(first runs): Create fires no event when a machine finishes a recipe, and its API has no hook for it. The
 * press, mixer, millstone, crushing wheels, fan, spout, deployer and mechanical crafter should each call
 * {@link MachineBuilding#firstRun} with the recipe id when they finish one. That needs mixins into Create's processing
 * block entities (compileOnly against the Create jar), which belong in their own change. Until then Create machines pay
 * only for being built. See docs/wiring.md.
 */
final class CreateCompat {
    private CreateCompat() {}

    static void init(IEventBus modBus, IEventBus game) {
        Diagnose.init(modBus);
        GogglesItem.addIsWearingPredicate(Diagnose::reads);
        MachineWrench.init(game);
        // Drive shards and echo cores (#1116): any kinetic block that draws stress is a machine; it is rushed by extra
        // ticks (Create has no speed multiplier), its stress is scaled in KineticStressMixin.
        MachineBoosts.addAdapter(new MachineBoosts.Adapter() {
            @Override public boolean accepts(BlockEntity be) { return be instanceof KineticBlockEntity k && k.calculateStressApplied() > 0; }
            @Override public boolean extraTicks() { return true; }
            @Override public void changed(BlockEntity be) { MachineWrench.refreshStress(be.getLevel(), be.getBlockPos()); }
        });
        Thump.init(game);
        // Geothermal vents (#1118): a vent cap on a vent is a boiler heater that needs no fuel.
        BoilerHeater capHeat = (level, pos, state) -> VentCapBlock.heat(level, pos);
        BoilerHeater.REGISTRY.registerProvider(block -> block == GeothermalVents.CAP.get() ? capHeat : null);
        // The Electric Heater (#1343) carries Create's heat property, so it registers only with Create; never a boiler heater.
        ElectricHeater.init(modBus);
        modBus.addListener((RegisterGameTestsEvent e) -> {
            e.register(MachineWrenchGameTest.class);
            e.register(CreateBoostGameTest.class);
            e.register(VentCapGameTest.class);
            e.register(ElectricHeaterGameTest.class);
        });
        // Build XP needs no registration: MachineBuilding pays any block in machine_xp (#544). First-run hooks go here.
    }
}
