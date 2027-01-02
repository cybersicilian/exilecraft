package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import java.lang.reflect.Method;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Isolated guard stock predicate checks; does not form or launch a platform. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class LaunchGuardGameTest {
    private LaunchGuardGameTest() {}

    private static int stock(FluidTank tank, String id) {
        try {
            Method method = DockInterlock.class.getDeclaredMethod("stock",
                    net.neoforged.neoforge.fluids.capability.IFluidHandler.class, String.class);
            method.setAccessible(true);
            return (int) method.invoke(null, tank, id);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("Fuel guard predicate unavailable", e);
        }
    }

    public static final class PlatformSample {
        private final FluidTank hydrogen = new FluidTank(1000);
        private final FluidTank oxygen = new FluidTank(1000);
        public int partesGuardadas() { return 3; }
        public int unidadesEnDescarga() { return 17; }
        public FluidTank hidrogeno() { return hydrogen; }
        public FluidTank oxigeno() { return oxygen; }
    }

    @GameTest(template="empty", batch="launch_guard")
    public static void reportsSeparatePlatformStockAndUnloading(GameTestHelper h) {
        var sample = new PlatformSample();
        var oxygen = BuiltInRegistries.FLUID.getOptional(ResourceLocation.parse("celestech:liquid_oxygen")).orElseThrow();
        sample.oxygen.setFluid(new FluidStack(oxygen, 456));
        String report = LaunchDiagnostics.snapshot(sample);
        h.assertTrue(report.contains("stored rocket parts 3") && report.contains("unloading hold 17 items"),
                "parts or unloading quantity missing");
        h.assertTrue(report.contains("platform hydrogen tank 0 mB (empty)")
                && report.contains("platform oxygen tank 456 mB (celestech:liquid_oxygen)"),
                "platform propellant quantities or identity missing");
        h.assertTrue(sample.oxygen.getFluidAmount() == 456, "diagnostics changed stock");
        h.succeed();
    }

    @GameTest(template="empty", batch="launch_guard")
    public static void fuelStockRejectsMissingAndWrongFluids(GameTestHelper h) {
        String hydrogen = "celestech:liquid_hydrogen";
        String oxygen = "celestech:liquid_oxygen";
        var h2 = BuiltInRegistries.FLUID.getOptional(ResourceLocation.parse(hydrogen)).orElseThrow();
        var o2 = BuiltInRegistries.FLUID.getOptional(ResourceLocation.parse(oxygen)).orElseThrow();
        var tank = new FluidTank(1000);
        h.assertTrue(stock(tank, hydrogen) == 0 && stock(tank, oxygen) == 0, "empty tank counted");
        tank.setFluid(new FluidStack(Fluids.WATER, 200));
        h.assertTrue(stock(tank, hydrogen) == 0 && stock(tank, oxygen) == 0, "water counted as propellant");
        tank.setFluid(new FluidStack(h2, 321));
        h.assertTrue(stock(tank, hydrogen) == 321 && stock(tank, oxygen) == 0, "hydrogen identity or stock");
        tank.setFluid(new FluidStack(o2, 456));
        h.assertTrue(stock(tank, oxygen) == 456 && stock(tank, hydrogen) == 0, "oxygen identity or stock");
        h.assertTrue(tank.getFluidAmount() == 456, "observation changed stock");
        h.assertTrue(DockInterlock.canArm(DockInterlock.FUEL, FrameSocket.Role.INPUT)
                && !DockInterlock.canArm(DockInterlock.FUEL, FrameSocket.Role.FLUID), "fuel guard role");
        h.succeed();
    }
}
