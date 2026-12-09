package com.hbm.ntm.cycle;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.api.ContaminationSink;
import com.hbm.ntm.rbmk.FuelRodItem;
import com.hbm.ntm.rbmk.RbmkRegistry;
import com.hbm.ntm.rbmk.sim.Rod;
import com.hbm.ntm.rbmk.sim.RodSpec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The back of the fuel cycle in a world (#2526's done-when, the port's half): PUREX parts a spent MEU rod into
 * uranium, plutonium and waste; a dry waste drum spills into land contamination and a pond-cooled one doesn't; a pile
 * channel next to a source through graphite breeds its natural uranium, and a control rod between them stops it; an
 * RTG gives FE with nothing fed to it and runs down with its pellets' age. Blocks are stepped by their own calls, not
 * by waiting out ticks.
 */
@GameTestHolder(HbmNtm.MODID)
@PrefixGameTestTemplate(false)
public final class CycleGameTest {
    private CycleGameTest() {}

    /** How many of {@code stacks} are any of {@code ids}. */
    private static int count(Iterable<ItemStack> stacks, java.util.List<String> ids) {
        int n = 0;
        for (ItemStack s : stacks) if (ids.contains(BuiltInRegistries.ITEM.getKey(s.getItem()).toString())) n += s.getCount();
        return n;
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void purexPartsASpentRodIntoUraniumPlutoniumAndWaste(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 1, 1);
        h.setBlock(at, CycleRegistry.PUREX.get());
        Purex.Entity purex = (Purex.Entity) h.getLevel().getBlockEntity(h.absolutePos(at));
        ItemStack fresh = new ItemStack(RbmkRegistry.ROD_ITEMS.get(RodSpec.MEU).get());
        h.assertFalse(purex.isItemValid(0, fresh), "PUREX took a fresh rod");
        ItemStack spent = FuelRodItem.stackOf(new Rod(RodSpec.MEU, 0, 0, 20, 20));
        h.assertTrue(purex.isItemValid(0, spent) && purex.insertRod(spent), "PUREX refused a spent, cold MEU rod");
        purex.setAcid(Reprocessing.ACID);
        purex.energy.set(Reprocessing.FE_PER_TICK * Reprocessing.TICKS);
        for (int t = 0; t < Reprocessing.TICKS; t++) purex.serverTick();
        h.assertTrue(purex.acid() == 0 && purex.energy.getEnergyStored() == 0, "the batch did not take its acid and power");
        h.assertTrue(count(purex.outputs(), Reprocessing.WASTE) == 2, "a spent MEU rod gave " + count(purex.outputs(), Reprocessing.WASTE) + " waste, not 2");
        if (ModList.get().isLoaded("chemlib")) {
            h.assertTrue(count(purex.outputs(), Reprocessing.URANIUM) == 4, "a spent MEU rod gave back no uranium");
            h.assertTrue(count(purex.outputs(), Reprocessing.PLUTONIUM) == 1, "a spent MEU rod gave no plutonium");
            h.assertTrue(count(purex.outputs(), Reprocessing.NEPTUNIUM) == 1, "a spent MEU rod gave no neptunium");
        }
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void aDryDrumSpillsAndAPondedOneHolds(GameTestHelper h) {
        double[] written = {0};
        ContaminationSink was = ContaminationSink.get();
        ContaminationSink.install(new ContaminationSink() {
            @Override
            public void contaminate(ServerLevel level, BlockPos pos, Kind kind, double amount) { if (kind == Kind.SPILL) written[0] += amount; }

            @Override
            public double levelAt(ServerLevel level, BlockPos pos) { return written[0]; }
        });
        try {
            BlockPos dryAt = new BlockPos(1, 2, 1), wetAt = new BlockPos(5, 2, 5);
            h.setBlock(dryAt, CycleRegistry.WASTE_DRUM.get());
            h.setBlock(wetAt, CycleRegistry.WASTE_DRUM.get());
            for (Direction d : Direction.Plane.HORIZONTAL) h.setBlock(wetAt.relative(d), Blocks.WATER);
            WasteDrum.Entity dry = (WasteDrum.Entity) h.getLevel().getBlockEntity(h.absolutePos(dryAt));
            WasteDrum.Entity wet = (WasteDrum.Entity) h.getLevel().getBlockEntity(h.absolutePos(wetAt));
            h.assertTrue(dry.fill(DrumRules.CAPACITY) == DrumRules.CAPACITY && wet.fill(DrumRules.CAPACITY) == DrumRules.CAPACITY, "a drum took less than it holds");
            h.assertTrue(wet.waterFaces() >= DrumRules.waterNeeded(wet.heat()), "four water faces should cool a full drum");
            for (int s = 0; s < DrumRules.BOIL_DRY; s++) {
                dry.second();
                wet.second();
            }
            h.assertTrue(dry.waste() == 0, "the dry drum never spilled");
            h.assertTrue(Math.abs(written[0] - DrumRules.CAPACITY * DrumRules.SPILL_PER_WASTE) < 1e-6,
                    "the spill wrote " + written[0] + ", not " + DrumRules.CAPACITY * DrumRules.SPILL_PER_WASTE);
            h.assertTrue(wet.waste() == DrumRules.CAPACITY && wet.dry() == 0, "the ponded drum boiled");
            h.setBlock(wetAt, Blocks.AIR);   // breaking a drum with waste in it spills it too
            h.assertTrue(written[0] > DrumRules.CAPACITY * DrumRules.SPILL_PER_WASTE, "breaking a full drum spilled nothing");
        } finally {
            ContaminationSink.install(was);
        }
        h.succeed();
    }

    /** Lays a row of channels along x at y 1: source, an empty channel (graphite), then the given middle, then fuel. */
    private static Pile.Entity[] row(GameTestHelper h, int z, Pile.Content middle) {
        Pile.Content[] contents = {Pile.Content.SOURCE, Pile.Content.EMPTY, middle, Pile.Content.FUEL};
        Pile.Entity[] out = new Pile.Entity[contents.length];
        for (int x = 0; x < contents.length; x++) {
            BlockPos rel = new BlockPos(x + 1, 1, z);
            h.setBlock(rel, CycleRegistry.PILE_CHANNEL.get());
            out[x] = (Pile.Entity) h.getLevel().getBlockEntity(h.absolutePos(rel));
            ItemStack loaded = contents[x] == Pile.Content.SOURCE ? new ItemStack(RbmkRegistry.ROD_ITEMS.get(RodSpec.RA226BE).get())
                    : contents[x] == Pile.Content.CONTROL ? new ItemStack(CycleRegistry.PILE_CONTROL_ROD.get()) : ItemStack.EMPTY;
            if (contents[x] != Pile.Content.EMPTY) h.assertTrue(out[x].load(contents[x], loaded), "a channel refused its load");
        }
        return out;
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void aPileBreedsNaturalUraniumAndAControlRodStopsIt(GameTestHelper h) {
        Pile.Entity[] open = row(h, 1, Pile.Content.EMPTY), held = row(h, 4, Pile.Content.CONTROL);
        int seconds = (int) Math.ceil(PileRules.BREED_DOSE / PileRules.SOURCE_EMIT) + 5;
        for (int s = 0; s < seconds; s++) {
            for (Pile.Entity e : open) e.pulse();
            for (Pile.Entity e : held) e.pulse();
        }
        h.assertTrue(open[3].content() == Pile.Content.BRED, "the slug took " + Math.round(open[3].bred()) + " of " + PileRules.BREED_DOSE + " and did not breed");
        h.assertTrue(open[3].heat() < PileRules.MELT, "one source melted a slug");
        h.assertTrue(held[3].bred() == 0 && held[3].content() == Pile.Content.FUEL, "neutrons got past an inserted control rod");
        ItemStack out = open[3].take();
        h.assertTrue(out.is(CycleRegistry.IRRADIATED_URANIUM.get()), "the bred slug came out as " + out);
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void anRtgGivesPowerWithNoFuelAndRunsDown(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 1, 1);
        h.setBlock(at, CycleRegistry.RTG.get());
        Rtg.Entity rtg = (Rtg.Entity) h.getLevel().getBlockEntity(h.absolutePos(at));
        long now = h.getLevel().getGameTime();
        h.assertTrue(rtg.insert(now), "the RTG took no pellet");
        h.assertTrue(rtg.output() == RtgDecay.FRESH_FE, "a fresh pellet gives " + rtg.output() + " FE/t");
        for (int t = 0; t < 20; t++) rtg.serverTick();
        h.assertTrue(rtg.energy.getEnergyStored() >= 19 * RtgDecay.FRESH_FE, "the RTG stored " + rtg.energy.getEnergyStored() + " FE in a second");
        h.assertTrue(rtg.energy.extractEnergy(100, true) == 100, "a wire can't draw from the RTG");
        rtg.takeOldest();
        rtg.insert(now - RtgDecay.HALF_LIFE);
        h.assertTrue(rtg.output() == RtgDecay.FRESH_FE / 2, "a pellet one half-life old gives " + rtg.output() + " FE/t");
        rtg.takeOldest();
        rtg.insert(now - 4 * RtgDecay.HALF_LIFE);
        h.assertTrue(rtg.output() == 0, "a pellet eight years old still gives " + rtg.output() + " FE/t");
        h.succeed();
    }
}
