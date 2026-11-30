package com.cybersicilian.exile_core.compat.resonance;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

/** What every Resonance face GameTest shares: the spots, a Create tank of Liquid Resonance, and the checks. */
public final class ResonanceTestKit {
    public static final BlockPos VESSEL = new BlockPos(1, 2, 1);
    public static final BlockPos TANK = new BlockPos(3, 2, 1);
    private static final ResourceLocation CREATE_TANK = ResourceLocation.fromNamespaceAndPath("create", "fluid_tank");

    private ResonanceTestKit() {}

    /** The block's fluid face from above, or null when it has none. */
    public static IFluidHandler face(GameTestHelper helper, BlockPos pos) {
        return helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(pos), Direction.UP);
    }

    public static IFluidHandler faceOrFail(GameTestHelper helper, BlockPos pos, String what) {
        IFluidHandler face = face(helper, pos);
        if (face == null) throw new GameTestAssertException(what + " has no fluid face");
        return face;
    }

    /** Places a Create fluid tank; its capability is there once it has ticked (it finds its controller then). */
    public static void placeCreateTank(GameTestHelper helper) {
        helper.setBlock(TANK, BuiltInRegistries.BLOCK.get(CREATE_TANK));
    }

    /** The Create tank's face, filled with {@code mb} of Liquid Resonance. */
    public static IFluidHandler filledCreateTank(GameTestHelper helper, int mb) {
        IFluidHandler tank = faceOrFail(helper, TANK, "The Create tank");
        expect(mb, tank.fill(LiquidResonance.stack(mb), FluidAction.EXECUTE), "mB into the Create tank");
        return tank;
    }

    public static void expect(long want, long got, String what) {
        if (want != got) throw new GameTestAssertException(what + ": " + got + ", not " + want);
    }

    public static void expectTrue(boolean ok, String what) {
        if (!ok) throw new GameTestAssertException(what);
    }
}
