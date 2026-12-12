package com.hbm.ntm.laser;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.fuel.NuclearFluids;
import com.hbm.ntm.fuel.NuclearItems;
import com.hbm.ntm.rbmk.RbmkRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Slice 8 (#2530) GameTests: SILEX enriches UF6 through both steps on laser beam power (and exposes no EnergyStorage so
 * Oritech's laser delivers to BeamSinks); ICF crushes a D-T pellet on a laser pulse to yield net FE electricity on its
 * faces (with null-side EnergyStorage absent for BeamSinks), and also runs on direct deuterium gas plus tritium cells.
 */
@GameTestHolder(HbmNtm.MODID)
@PrefixGameTestTemplate(false)
public final class LaserSliceGameTest {
    private LaserSliceGameTest() {}

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void silexEnrichesUf6OnLaserBeam(GameTestHelper h) {
        BlockPos rel = new BlockPos(2, 2, 2);
        h.setBlock(rel, LaserRegistry.SILEX.get());
        BlockPos abs = h.absolutePos(rel);
        Silex.Entity silex = (Silex.Entity) h.getLevel().getBlockEntity(abs);

        h.assertTrue(h.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, abs, null) == null,
                "SILEX must keep no EnergyStorage so Oritech's laser delivers via BeamSinks");

        // Pass 1: natural UF6 -> reactor-grade UF6 + depleted uranium tails.
        int filled = silex.fill(new FluidStack(NuclearFluids.URANIUM_HEXAFLUORIDE.source().get(), Silex.FEED_MB), IFluidHandler.FluidAction.EXECUTE);
        h.assertTrue(filled == Silex.FEED_MB, "SILEX refused natural UF6 feed");
        long took = silex.acceptBeam(Silex.WORK_FE);
        h.assertTrue(took == Silex.WORK_FE, "SILEX did not accept full laser pass charge");
        for (int t = 0; t < Silex.TICKS; t++) silex.serverTick();

        h.assertTrue(silex.beamCharge() == 0, "SILEX did not spend its beam charge");
        FluidStack reactor = silex.drain(Silex.PRODUCT_MB, IFluidHandler.FluidAction.EXECUTE);
        h.assertTrue(reactor.getFluid().isSame(NuclearFluids.REACTOR_GRADE_UF6.source().get()) && reactor.getAmount() == Silex.PRODUCT_MB,
                "SILEX pass 1 did not yield reactor-grade UF6");
        h.assertTrue(silex.tails().is(NuclearItems.DEPLETED_URANIUM.get()) && silex.tails().getCount() == Silex.TAILS_COUNT,
                "SILEX pass 1 did not drop depleted uranium tails");

        // Pass 2: reactor-grade UF6 -> weapons-grade UF6 + second tails.
        h.assertTrue(silex.fill(new FluidStack(NuclearFluids.REACTOR_GRADE_UF6.source().get(), Silex.FEED_MB), IFluidHandler.FluidAction.EXECUTE) == Silex.FEED_MB,
                "SILEX refused reactor-grade UF6 feed");
        silex.acceptBeam(Silex.WORK_FE);
        for (int t = 0; t < Silex.TICKS; t++) silex.serverTick();
        FluidStack weapons = silex.drain(Silex.PRODUCT_MB, IFluidHandler.FluidAction.EXECUTE);
        h.assertTrue(weapons.getFluid().isSame(NuclearFluids.WEAPONS_GRADE_UF6.source().get()) && weapons.getAmount() == Silex.PRODUCT_MB,
                "SILEX pass 2 did not yield weapons-grade UF6");
        h.assertTrue(silex.tails().getCount() == Silex.TAILS_COUNT * 2, "SILEX pass 2 did not accumulate tails");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void icfIgnitesPelletAndProducesNetElectricity(GameTestHelper h) {
        BlockPos rel = new BlockPos(4, 2, 2);
        h.setBlock(rel, LaserRegistry.ICF.get());
        BlockPos abs = h.absolutePos(rel);
        Icf.Entity icf = (Icf.Entity) h.getLevel().getBlockEntity(abs);

        h.assertTrue(h.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, abs, null) == null,
                "ICF must keep null-side EnergyStorage absent so Oritech's laser delivers via BeamSinks");
        IEnergyStorage face = h.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, abs, Direction.UP);
        h.assertTrue(face != null && face.canExtract() && !face.canReceive(),
                "ICF faces must expose extract-only FE storage");

        // Pellet shot.
        ItemStack pellet = new ItemStack(LaserRegistry.DT_PELLET.get(), 1);
        h.assertTrue(icf.addPellets(pellet) == 1 && pellet.isEmpty(), "ICF refused a D-T pellet");
        h.assertTrue(icf.acceptBeam(Icf.SHOT_FE) == Icf.SHOT_FE, "ICF refused the laser ignition charge");
        icf.serverTick();

        h.assertTrue(icf.pellets() == 0 && icf.beamCharge() == 0 && icf.shots() == 1, "ICF did not fire its pellet shot");
        h.assertTrue(icf.energy.getEnergyStored() == Icf.SHOT_YIELD_FE && Icf.SHOT_YIELD_FE > Icf.SHOT_FE,
                "ICF did not produce net electricity");

        // Direct tritium + deuterium shot (uses water stand-in in standalone test when CelesTech is absent).
        ItemStack tritium = new ItemStack(RbmkRegistry.TRITIUM_CELL.get(), 1);
        h.assertTrue(icf.addTritium(tritium) == 1, "ICF refused a tritium cell");
        icf.setDeuterium(new FluidStack(Fluids.WATER, Icf.DEUTERIUM_PER_SHOT));
        icf.acceptBeam(Icf.SHOT_FE);
        icf.serverTick();
        h.assertTrue(icf.shots() == 2 && icf.tritium() == 0 && icf.deuterium().isEmpty(),
                "ICF did not fire its direct D-T shot");
        h.assertTrue(icf.energy.getEnergyStored() == Icf.SHOT_YIELD_FE * 2,
                "ICF did not accumulate electricity across shots");
        h.succeed();
    }
}
