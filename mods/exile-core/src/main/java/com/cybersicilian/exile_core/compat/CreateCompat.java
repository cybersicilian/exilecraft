package com.cybersicilian.exile_core.compat;

import com.simibubi.create.content.equipment.goggles.GogglesItem;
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
        Thump.init(game);
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(MachineWrenchGameTest.class));
        // Build XP needs no registration: MachineBuilding pays any block in machine_xp (#544). First-run hooks go here.
    }
}
