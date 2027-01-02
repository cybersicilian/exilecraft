package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Passive inspection of the native chamber's sided port authority. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FitFunction23GameTest {
    private FitFunction23GameTest() {}

    @GameTest(template = "empty", batch = "fit_function23")
    public static void nativePortPermissions(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(3, 3, 3));
        var chamber = BuiltInRegistries.BLOCK.getOptional(
                ResourceLocation.parse("celestech:supernova_chamber")).orElseThrow();
        level.setBlockAndUpdate(pos, chamber.defaultBlockState());
        var owner = level.getBlockEntity(pos);
        h.assertTrue(owner != null && owner.getClass().getName().equals(
                "com.crist.celestech.supernova.CamaraSupernovaBE"), "native chamber missing or unexpected");
        for (var face : Direction.values()) {
            var items = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, face);
            var fluid = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, face);
            h.assertTrue(SupernovaChamberAccess.permits(owner, face, FrameSocket.Role.INPUT) == (items != null),
                    "input permission differs from native side " + face);
            h.assertTrue(SupernovaChamberAccess.permits(owner, face, FrameSocket.Role.OUTPUT) == (items != null),
                    "output permission differs from native side " + face);
            h.assertTrue(SupernovaChamberAccess.permits(owner, face, FrameSocket.Role.DRAIN) == (fluid != null),
                    "drain permission differs from native side " + face);
            h.assertTrue(SupernovaChamberAccess.fluids(fluid, true) == null,
                    "native output exposed as fluid supply " + face);
            h.assertTrue((SupernovaChamberAccess.fluids(fluid, false) != null) == (fluid != null),
                    "native drain availability changed " + face);
        }
        h.succeed();
    }
}
