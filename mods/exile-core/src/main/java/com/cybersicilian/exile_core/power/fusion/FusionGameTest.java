package com.cybersicilian.exile_core.power.fusion;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.multiblock.form.Bays;
import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile_core.multiblock.form.FormGameTest;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The fusion road's done criteria (#2342), one machine at a time (the GameTest frame builds one pattern):
 * <ul>
 *   <li>The daylight breeder forms from its own file; a stone block doesn't load on the blanket, lithium does; one
 *       breeding turns one lithium into one tritium, which {@link DaylightBreeder#draw} hands out once; breaking a
 *       collector unforms it and drops the lithium left. Skipped with a log line where no item is in
 *       {@code #c:dusts/lithium} or {@code #c:ingots/lithium}.</li>
 *   <li>The fusion reactor forms; with no beam charge it won't light ({@link Why#MISSING}); with the ignition's charge
 *       but no breeder at the fuel port it still won't, and the charge is kept; unlit it makes nothing. With the charge
 *       and tritium (a stand-in {@link FusionReactor.Fuel}, since the frame builds one pattern) it lights, spends the
 *       charge, burns a unit and makes power, and goes out when the tritium is gone; breaking the frame unforms it.</li>
 * </ul>
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FusionGameTest {
    private FusionGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "fusion", timeoutTicks = 100)
    public static void aDaylightBreederTurnsLithiumIntoTritium(GameTestHelper h) {
        Optional<Item> lithium = first();
        if (!FormGameTest.placeable(DaylightBreeder.ID) || lithium.isEmpty()) {
            ExileCore.LOGGER.warn("Daylight breeder GameTest skipped: not placeable here, or no lithium item");
            h.succeed();
            return;
        }
        ServerLevel level = h.getLevel();
        FormGameTest.Frame f = FormGameTest.build(h, DaylightBreeder.ID, FormGameTest.hammer());
        try {
            h.assertTrue(FormGameTest.strike(h, f) == FormService.Outcome.FORMED, "the breeder didn't form");
            BlockPos controller = h.absolutePos(f.controller());
            if (!(level.getBlockEntity(controller) instanceof FormedMasterBlockEntity m)) throw new AssertionError("no master at the blanket");
            h.assertTrue(DaylightBreeder.load(m, DaylightBreeder.stock(m), new ItemStack(Items.STONE, 2)) == 0, "the blanket takes no stone");
            h.assertTrue(DaylightBreeder.load(m, DaylightBreeder.stock(m), new ItemStack(lithium.get(), 3)) == 3, "lithium loads on the blanket");
            h.assertTrue(DaylightBreeder.breed(m), "one breeding with lithium on the blanket");
            h.assertTrue(DaylightBreeder.tritium(m) == 1, "one lithium bred one tritium: " + DaylightBreeder.tritium(m));
            h.assertTrue(DaylightBreeder.draw(m, 5) == 1 && DaylightBreeder.draw(m, 1) == 0, "the tritium is drawn once");
            var activity = MachineActivity.events(m.data(), level.getGameTime());
            h.assertTrue(activity.stream().filter(e -> "breed".equals(e.getString("type")) && e.getLong("value") == 1).count() == 1
                    && activity.stream().filter(e -> "tritium_out".equals(e.getString("type")) && e.getInt("count") == 1).count() == 1,
                    "the breeder recorded an unpaid or duplicate fuel movement");
            level.destroyBlock(controller.above(), false);
            h.assertFalse(level.getBlockState(controller).is(FormRegistry.MASTER.get()), "breaking a collector unforms the breeder");
            h.succeed();
        } finally {
            FormGameTest.clear(h, f);
        }
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "fusion", timeoutTicks = 100)
    public static void aFusionReactorNeedsTheBeamAndTritiumToLight(GameTestHelper h) {
        if (!FormGameTest.placeable(FusionReactor.ID)) {
            ExileCore.LOGGER.warn("Fusion reactor GameTest skipped: {} not placeable here", FusionReactor.ID);
            h.succeed();
            return;
        }
        ServerLevel level = h.getLevel();
        FormGameTest.Frame f = FormGameTest.build(h, FusionReactor.ID, FormGameTest.hammer());
        try {
            h.assertTrue(FormGameTest.strike(h, f) == FormService.Outcome.FORMED, "the reactor didn't form");
            BlockPos controller = h.absolutePos(f.controller());
            if (!(level.getBlockEntity(controller) instanceof FormedMasterBlockEntity m)) throw new AssertionError("no master at the laser port");
            int[] tritium = {2};
            FusionReactor.Fuel fuel = new FusionReactor.Fuel() {
                @Override public int held() { return tritium[0]; }

                @Override public int draw(int n) { int got = Math.min(n, tritium[0]); tritium[0] -= got; return got; }
            };
            h.assertTrue(FusionReactor.cannotIgnite(m, fuel).equals(Optional.of(Why.MISSING)), "no beam charge, no ignition");
            BeamCharge.fill(m, FusionReactor.igniteFe(), 2L * FusionReactor.igniteFe());
            h.assertFalse(FusionReactor.ignite(m, FusionReactor.fuel(m)), "no breeder at the fuel port, no ignition");
            h.assertTrue(BeamCharge.get(m) >= FusionReactor.igniteFe(), "a failed ignition keeps the charge");
            h.assertTrue(FusionReactor.burn(m, 20, fuel) == 0, "unlit, the reactor makes nothing");
            h.assertTrue(FusionReactor.ignite(m, fuel) && FusionReactor.lit(m), "the beam's charge and tritium light the plasma");
            h.assertTrue(BeamCharge.get(m) < FusionReactor.igniteFe(), "the ignition spent the charge");
            h.assertTrue(FusionReactor.burn(m, 20, fuel) == 20L * FusionReactor.fePerTick() && tritium[0] == 1, "lit, it burns a unit and makes power");
            var powerAt = FusionReactor.cell(m, FusionReactor.POWER_PORT).orElseThrow();
            var cable = level.getCapability(Capabilities.EnergyStorage.BLOCK, powerAt, null);
            h.assertTrue(cable != null && cable.canExtract() && !cable.canReceive(), "power port direction");
            long now = level.getGameTime();
            var ignition = MachineActivity.events(m.data(), now);
            h.assertTrue(ignition.stream().anyMatch(e -> "fusion_ignite".equals(e.getString("type"))
                    && e.getLong("value") == FusionReactor.igniteFe())
                    && ignition.stream().anyMatch(e -> "fusion_fuel".equals(e.getString("type")) && e.getInt("count") == 1)
                    && ignition.stream().anyMatch(e -> "fusion_generate".equals(e.getString("type"))
                    && e.getLong("value") == FusionReactor.energy(m)), "ignition, fuel draw or generation missing");
            h.assertTrue(cable.extractEnergy(1, true) == 1 && MachineActivity.events(m.data(), now).equals(ignition),
                    "quoted export moved FE");
            FusionReactor.burn(m, FusionReactor.burnTicks(), fuel);
            int left = m.data().getInt(FusionReactor.BURN);
            h.assertTrue(cable.getEnergyStored() == cable.getMaxEnergyStored()
                    && FusionReactor.burn(m, 20, fuel) == 0 && m.data().getInt(FusionReactor.BURN) == left
                    && tritium[0] == 1, "a full buffer spent tritium");
            for (int i = 0; i < 2 * FusionReactor.burnTicks() && FusionReactor.lit(m); i++) {
                h.assertTrue(cable.extractEnergy(Integer.MAX_VALUE, false) > 0, "the power port lost stored FE");
                FusionReactor.burn(m, FusionReactor.burnTicks(), fuel);
            }
            h.assertTrue(tritium[0] == 0 && !FusionReactor.lit(m), "with the tritium gone the plasma goes out");
            h.assertTrue(MachineActivity.events(m.data(), now).stream()
                    .anyMatch(e -> "fusion_export".equals(e.getString("type")) && e.getLong("value") > 0)
                    && !MachineActivity.state(m.data()).contains("generated"), "stale burn or missing export");
            // Add a complete torus. An ignition paid at the old rate cannot light it.
            String[] rows = {"MGFGM", "W   W", "W   W", "W   W", "FSFSF"};
            try {
                for (int z = 0; z < rows.length; z++) for (int x = 0; x < 5; x++) {
                    String id = switch (rows[z].charAt(x)) {
                        case 'M' -> "oritech:accelerator_motor";
                        case 'G' -> "oritech:accelerator_ring";
                        case 'F' -> "oritech:reactor_wall";
                        case 'W' -> "exile_core:resonance_coil";
                        case 'S' -> "exile_core:lead_glass";
                        default -> "minecraft:air";
                    };
                    var block = BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse(id));
                    level.setBlockAndUpdate(Bays.at(m, x - 2, 1, z - 4), block.defaultBlockState());
                }
                tritium[0] = 3;
                long unit = FusionReactor.igniteFe();
                BeamCharge.fill(m, unit, 2 * unit);
                h.assertFalse(FusionReactor.ignite(m, fuel), "two rings need double ignition");
                BeamCharge.fill(m, unit, 2 * unit);
                h.assertTrue(FusionReactor.ignite(m, fuel), "full charge lights both rings");
                m.data().putLong(FusionReactor.ENERGY, 0);
                h.assertTrue(FusionReactor.burn(m, 10, fuel) == 20L * FusionReactor.fePerTick()
                        && tritium[0] == 1, "two rings pay two fuel for twice the power");
                level.removeBlock(Bays.at(m, 0, 1, 0), false);
                h.assertTrue(FusionReactor.burn(m, 10, fuel) == 0 && !FusionReactor.lit(m)
                        && tritium[0] == 1, "broken ring extinguishes without further fuel use");
            } finally {
                for (int z = -4; z <= 0; z++) for (int x = -2; x <= 2; x++)
                    level.removeBlock(Bays.at(m, x, 1, z), false);
            }
            level.destroyBlock(controller.west(), false);
            h.assertFalse(level.getBlockState(controller).is(FormRegistry.MASTER.get()), "breaking the frame unforms the reactor");
            h.succeed();
        } finally {
            FormGameTest.clear(h, f);
        }
    }

    private static Optional<Item> first() {
        for (var tag : new net.minecraft.tags.TagKey[] {DaylightBreeder.LITHIUM_DUST, DaylightBreeder.LITHIUM_INGOT}) {
            @SuppressWarnings("unchecked") var key = (net.minecraft.tags.TagKey<Item>) tag;
            Optional<Item> i = BuiltInRegistries.ITEM.getTag(key).flatMap(s -> s.stream().findFirst()).map(x -> x.value());
            if (i.isPresent()) return i;
        }
        return Optional.empty();
    }
}
