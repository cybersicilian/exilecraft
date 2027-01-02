package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.gametest.Arena;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native incomplete assembly must not consume the engine. Requires Alex's Caves. */
@GameTestHolder("exile_atlas")
@PrefixGameTestTemplate(false)
public final class CavesAssemblyGameTest {
    private CavesAssemblyGameTest() {}

    @GameTest(template = "empty", batch = "caves_assembly", timeoutTicks = 200)
    public static void incompleteEngineRemains(GameTestHelper h) {
        var relative = new BlockPos(3, 24, 3);
        Arena.whenLoaded(h, relative.offset(-6, -4, -6), relative.offset(6, 6, 6), () -> {
            var level = h.getLevel();
            var at = h.absolutePos(relative);
            var block = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("alexscaves:enigmatic_engine"))
                    .orElseThrow();
            h.assertTrue(level.isEmptyBlock(at) && level.setBlockAndUpdate(at, block.defaultBlockState()),
                    "Cannot place engine in empty fixture");
            var owner = level.getBlockEntity(at);
            h.assertTrue(owner != null && owner.getClass().getSimpleName().equals("EnigmaticEngineBlockEntity"),
                    "Engine owner missing");
            try {
                Object result = owner.getClass().getMethod("attemptAssembly").invoke(owner);
                h.assertTrue(Boolean.FALSE.equals(result), "Incomplete engine assembled");
            } catch (ReflectiveOperationException e) {
                throw new AssertionError("Native assembly method unavailable", e);
            }
            h.assertTrue(level.getBlockState(at).is(block) && level.getBlockEntity(at) == owner,
                    "Incomplete assembly consumed or replaced its owner");
            h.succeed();
        });
    }
}
