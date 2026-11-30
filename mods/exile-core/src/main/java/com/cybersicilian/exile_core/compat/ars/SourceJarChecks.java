package com.cybersicilian.exile_core.compat.ars;

import static com.cybersicilian.exile_core.compat.resonance.ResonanceTestKit.*;

import com.cybersicilian.exile_core.compat.resonance.LiquidResonance;
import com.hollingsworth.arsnouveau.api.source.AbstractSourceMachine;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

/** Source jar bodies of {@code ResonanceFaceGameTest}; only loaded when Ars Nouveau is. */
public final class SourceJarChecks {
    private SourceJarChecks() {}

    private static AbstractSourceMachine jar(GameTestHelper helper) {
        helper.setBlock(VESSEL, BlockRegistry.SOURCE_JAR.get());
        if (helper.getBlockEntity(VESSEL) instanceof AbstractSourceMachine jar) return jar;
        throw new GameTestAssertException("No Source jar at the test spot");
    }

    /** 1000 mB from a Create tank into a jar is 1000 Source; then the same 1000 mB back out. */
    public static void createTankPumpsIntoAJarAndBack(GameTestHelper helper) {
        AbstractSourceMachine jar = jar(helper);
        placeCreateTank(helper);
        helper.runAfterDelay(2, () -> {
            IFluidHandler tank = filledCreateTank(helper, 1000);
            IFluidHandler face = faceOrFail(helper, VESSEL, "The Source jar");

            expect(1000, FluidUtil.tryFluidTransfer(face, tank, 1000, true).getAmount(), "mB pumped into the jar");
            expect(1000, jar.getSource(), "Source in the jar");
            expect(jar.getMaxSource(), face.getTankCapacity(0), "The jar's capacity in mB");

            expect(1000, FluidUtil.tryFluidTransfer(tank, face, 1000, true).getAmount(), "mB pumped back out");
            expect(0, jar.getSource(), "Source left in the jar");
            expect(1000, tank.getFluidInTank(0).getAmount(), "mB back in the Create tank");
            helper.succeed();
        });
    }

    /** A full jar refuses the rest. */
    public static void aFullJarRefusesTheRest(GameTestHelper helper) {
        AbstractSourceMachine jar = jar(helper);
        IFluidHandler face = faceOrFail(helper, VESSEL, "The Source jar");
        int room = jar.getMaxSource();
        expect(room, face.fill(LiquidResonance.stack(room + 500), FluidAction.EXECUTE), "mB a jar takes");
        expect(room, jar.getSource(), "Source in the full jar");
        expect(0, face.fill(LiquidResonance.stack(500), FluidAction.EXECUTE), "mB a full jar takes");
        helper.succeed();
    }

    /** The creative jar would be an endless tap. */
    public static void creativeJarHasNoFace(GameTestHelper helper) {
        helper.setBlock(VESSEL, BlockRegistry.CREATIVE_SOURCE_JAR.get());
        expectTrue(face(helper, VESSEL) == null, "The creative Source jar has a fluid face");
        helper.succeed();
    }
}
