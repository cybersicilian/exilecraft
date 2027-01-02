package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.compat.belt.BeltBodies;
import com.cybersicilian.exile_core.compat.belt.BeltBodyGameTest;
import com.cybersicilian.exile_core.compat.belt.BeltDrives;
import com.cybersicilian.exile_core.compat.create.tank.TankTiers;
import com.cybersicilian.exile_core.compat.create.tank.TierTankGameTest;
import com.cybersicilian.exile_core.body.SicknessSources;
import com.cybersicilian.exile_core.boost.MachineBoosts;
import com.cybersicilian.exile_core.pollution.PollutionTable;
import com.cybersicilian.exile_core.power.ElectricHeater;
import com.cybersicilian.exile_core.power.GeothermalVents;
import com.cybersicilian.exile_core.power.VentCapBlock;
import com.simibubi.create.api.boiler.BoilerHeater;
import com.simibubi.create.content.equipment.armor.BacktankUtil;
import com.simibubi.create.content.equipment.armor.DivingHelmetItem;
import com.simibubi.create.content.equipment.goggles.GogglesItem;
import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

/**
 * Create (mod id {@code create}). Engineering: placing a machine from {@code machine_xp/create.json} pays its builder
 * (via {@link MachineBuilding}); zinc ore trains Mining ({@code skill_xp/create.json}); seats, toolboxes and the
 * schematic table are furniture ({@code furniture/create.json}). Deployers act as fake players and train nothing.
 * Engineering's diagnose unlock ({@link Diagnose}) counts a held wrench as goggles, so Create's overlay reads machines.
 * Field Repair and Overclock ({@link MachineWrench}) and Percussive Maintenance's thump ({@link Thump}) work on the
 * machines Create pops ({@link CreateBreaks}). A diving helmet on a charged backtank is worn air against the Welkin's thin
 * air ({@link SicknessSources#AIR_SUPPLIES}, #1608). A contraption's mounted storage counts as nearby storage
 * ({@link ContraptionStores}, #73). A broken fluid tank block carries its share of the fluid ({@link TankShares}, #2861).
 *
 * <p>First runs (#81): every Create processing recipe rolls its results while its machine ticks, so the press, mixer,
 * millstone, crushing wheels (through the controller between them), fan, spout and deployer report to
 * {@link MachineRuns} from {@code mixin/compat/create/ProcessingOutputMixin}. The mechanical crafter assembles a
 * crafting recipe instead and pays from {@code CrafterFirstRunMixin} ({@link CrafterFirstRunGameTest}, #1378).
 */
final class CreateCompat {
    private CreateCompat() {}

    static void init(IEventBus modBus, IEventBus game) {
        Diagnose.init(modBus);
        GogglesItem.addIsWearingPredicate(Diagnose::reads);
        GogglesItem.addIsWearingPredicate(GoggleSight::sees);   // other gear that sees as goggles (#2503)
        MachineWrench.init(game);
        com.cybersicilian.exile_core.power.bank.BankShaft.init(modBus);
        BeltBodies.init(game);   // belt bodies (#2392)
        BeltDrives.init(modBus, game);   // the drive pulley, Belt Mk1 (#2383)
        com.cybersicilian.exile_core.compat.drill.CarbideHeads.init(modBus, game);   // the carbide drill head (#3295)
        // Drive shards and echo cores (#1116): any kinetic block that draws stress is a machine; it is rushed by extra
        // ticks (Create has no speed multiplier), its stress is scaled in KineticStressMixin.
        MachineBoosts.addAdapter(new MachineBoosts.Adapter() {
            @Override public boolean accepts(BlockEntity be) { return be instanceof KineticBlockEntity k && k.calculateStressApplied() > 0; }
            @Override public boolean extraTicks() { return true; }
            @Override public void changed(BlockEntity be) { MachineWrench.refreshStress(be.getLevel(), be.getBlockPos()); }
        });
        // Smoke (#945, #2490 M19): an engine's "working" pollution row counts only while it turns out speed (the
        // diesel engines' rows in tools/pollution/emitters.csv); a stopped or dry engine stands clean.
        PollutionTable.workProbe(be -> be instanceof GeneratingKineticBlockEntity,
                be -> ((GeneratingKineticBlockEntity) be).getGeneratedSpeed() != 0);
        GasVentPipes.init();   // a gas out of an open pipe goes into the region's air (#954)
        Thump.init(game);
        // A contraption's chests and vaults are mobile storage, read wherever it stands (#73).
        ContraptionStores.init();
        // A broken fluid tank block carries its share of the tank's fluid on its item (#2861).
        TankShares.init();
        TankTiers.init(modBus);   // restore tier tank registrations (#3897)
        // Geothermal vents (#1118): a vent cap on a vent is a boiler heater that needs no fuel.
        BoilerHeater capHeat = (level, pos, state) -> VentCapBlock.heat(level, pos);
        BoilerHeater.REGISTRY.registerProvider(block -> block == GeothermalVents.CAP.get() ? capHeat : null);
        // The Electric Heater (#1343) carries Create's heat property, so it registers only with Create; never a boiler heater.
        ElectricHeater.init(modBus);
        // Beam processing (#1345): a beam crossing a depot or a belt works the items on it.
        BeamDepots.init();
        // Thin air (#1608): a diving helmet on a charged backtank is worn air, spending one air a second while it cuts a
        // dose (the rate Create's own helmet breathes underwater).
        SicknessSources.shielding(SicknessSources.AIR_SUPPLIES,
                p -> DivingHelmetItem.isWornBy(p) && !BacktankUtil.getAllWithAir(p).isEmpty(),
                p -> {
                    List<ItemStack> tanks = BacktankUtil.getAllWithAir(p);
                    if (!tanks.isEmpty()) BacktankUtil.consumeAir(p, tanks.get(0), 1);
                });
        modBus.addListener((RegisterGameTestsEvent e) -> {
            e.register(MachineWrenchGameTest.class);
            e.register(com.cybersicilian.exile_core.compat.create.FreightGameTest.class);
            e.register(CreateBoostGameTest.class);
            e.register(VentCapGameTest.class);
            e.register(ElectricHeaterGameTest.class);
            e.register(BeamWorkGameTest.class);   // #1345
            e.register(CrafterFirstRunGameTest.class);   // #1383
            e.register(PatternGateGameTest.class);   // #2570
            e.register(LargeGridCrafterGameTest.class);   // #700
            e.register(BeltBodyGameTest.class);   // #2392
            e.register(com.cybersicilian.exile_core.compat.drill.CarbideHeadGameTest.class);   // #3295
            e.register(BasinCookingGameTest.class);   // #2924
            e.register(HorseCrankGameTest.class);
            e.register(TierTankGameTest.class);   // #3897
            e.register(TankSharesGameTest.class);   // #2861
        });
        // Build XP needs no registration: MachineBuilding pays any block in machine_xp (#544). First runs are mixins.
    }
}
