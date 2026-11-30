package com.cybersicilian.exile_core.compat.vitae;

import static com.cybersicilian.exile_core.compat.resonance.ResonanceTestKit.*;

import com.breakinblocks.neovitae.common.fluid.NVFluids;
import com.cybersicilian.exile_core.compat.resonance.LiquidResonance;
import com.cybersicilian.exile_core.compat.resonance.RelabelledFluidHandler;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

/**
 * Altar bodies of {@code ResonanceFaceGameTest}; only loaded when Neo Vitae is. The altar is read through its own
 * fluid handler (its tanks, in Essentia Vitae), so the checks lean on no Neo Vitae internals.
 */
public final class AltarChecks {
    private static final ResourceLocation ALTAR = ResourceLocation.fromNamespaceAndPath("neovitae", "ara_vitae");

    private AltarChecks() {}

    /** The altar's own handler: Neo Vitae's tile is one. */
    private static IFluidHandler altar(GameTestHelper helper) {
        helper.setBlock(VESSEL, BuiltInRegistries.BLOCK.get(ALTAR));
        if (helper.getBlockEntity(VESSEL) instanceof IFluidHandler own) return own;
        throw new GameTestAssertException("No altar at the test spot");
    }

    /** LP across the altar's tanks, all Essentia Vitae. */
    private static int blood(IFluidHandler own) {
        int sum = 0;
        for (int t = 0; t < own.getTanks(); t++) {
            FluidStack inside = own.getFluidInTank(t);
            if (inside.isEmpty()) continue;
            expectTrue(inside.getFluid() == NVFluids.ESSENTIA_VITAE_SOURCE.get(), "Altar tank " + t + " holds " + inside.getFluid());
            sum += inside.getAmount();
        }
        return sum;
    }

    /**
     * 500 mB of Liquid Resonance from a Create tank becomes 500 LP of Essentia Vitae in the altar; once the altar has
     * moved some to its output tank, a pipe drains it back as Liquid Resonance, and no LP is made or lost.
     */
    public static void createTankPumpsIntoTheAltarAndBack(GameTestHelper helper) {
        IFluidHandler own = altar(helper);
        placeCreateTank(helper);
        helper.runAfterDelay(2, () -> {
            IFluidHandler tank = filledCreateTank(helper, 500);
            IFluidHandler face = faceOrFail(helper, VESSEL, "The altar");
            // NeoForge hands out the first provider registered: Core's, because Core loads before Neo Vitae.
            expectTrue(face instanceof RelabelledFluidHandler, "The altar's face is Neo Vitae's own, not Core's: " + face);

            expect(500, FluidUtil.tryFluidTransfer(face, tank, 500, true).getAmount(), "mB pumped into the altar");
            expect(500, blood(own), "LP in the altar");
            expect(0, tank.getFluidInTank(0).getAmount(), "mB left in the Create tank");

            // The altar moves blood input -> main -> output on its own tick; wait for some to be drainable.
            helper.startSequence()
                    .thenWaitUntil(() -> expectTrue(!face.drain(500, FluidAction.SIMULATE).isEmpty(),
                            "Nothing drainable from the altar yet"))
                    .thenExecute(() -> {
                        int ready = face.drain(500, FluidAction.SIMULATE).getAmount();
                        FluidStack out = FluidUtil.tryFluidTransfer(tank, face, ready, true);
                        expectTrue(LiquidResonance.is(tank.getFluidInTank(0)), "The tank got " + tank.getFluidInTank(0).getFluid());
                        expect(ready, out.getAmount(), "mB drained from the altar");
                        expect(500, blood(own) + tank.getFluidInTank(0).getAmount(), "LP in the altar plus mB in the tank");
                    })
                    .thenSucceed();
        });
    }

    /** Essentia Vitae still goes in as itself, and the face shows it as Liquid Resonance. */
    public static void essentiaVitaeStillGoesIn(GameTestHelper helper) {
        IFluidHandler own = altar(helper);
        IFluidHandler face = faceOrFail(helper, VESSEL, "The altar");
        expect(200, face.fill(new FluidStack(NVFluids.ESSENTIA_VITAE_SOURCE.get(), 200), FluidAction.EXECUTE),
                "mB of Essentia Vitae the altar takes");
        expect(200, blood(own), "LP in the altar");
        boolean shown = false;
        for (int t = 0; t < face.getTanks(); t++) {
            FluidStack inside = face.getFluidInTank(t);
            if (inside.isEmpty()) continue;
            expectTrue(LiquidResonance.is(inside), "Tank " + t + " shows " + inside.getFluid());
            shown = true;
        }
        expectTrue(shown, "No tank shows the altar's blood");
        helper.succeed();
    }
}
