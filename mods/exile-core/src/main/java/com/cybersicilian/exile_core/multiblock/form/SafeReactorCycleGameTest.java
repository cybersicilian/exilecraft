package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Observation only: no formation, fuel, native field mutation or reactor operation. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SafeReactorCycleGameTest {
    private SafeReactorCycleGameTest() {}

    @GameTest(template = "empty", batch = "safe_reactor_cycle")
    public static void uninitializedAndInvalidOwnerRemainIsolated(GameTestHelper h) {
        h.assertTrue(ModList.get().isLoaded("oritech"), "pinned Oritech required");
        var level = h.getLevel();
        var root = h.absolutePos(new BlockPos(5, 2, 5));
        var controller = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("oritech:reactor_controller")).orElseThrow();
        var state = controller.defaultBlockState();
        h.assertTrue(state.hasProperty(BlockStateProperties.HORIZONTAL_FACING), "controller facing missing");
        level.setBlockAndUpdate(root, state.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
        var entity = level.getBlockEntity(root);
        h.assertTrue(entity != null, "controller entity missing");
        var before = entity.saveWithoutMetadata(level.registryAccess());
        var reading = EquipmentOR02.read(level, root, Direction.SOUTH);
        h.assertTrue(reading != null && reading.contains("initialized: no")
                && reading.contains("safety unknown"), "uninitialized instrumentation must remain uncertain");
        h.assertTrue(ContainmentStation.report(level, root, Direction.SOUTH) == null,
                "uninitialized owner accepted for paid monitoring");
        h.assertTrue(ContainmentStation.report(level, root, Direction.NORTH) == null,
                "wrong facing accepted");
        h.assertTrue(before.equals(entity.saveWithoutMetadata(level.registryAccess())),
                "instrumentation changed native controller state");
        level.setBlockAndUpdate(root, Blocks.STONE.defaultBlockState());
        h.assertTrue(ContainmentStation.report(level, root, Direction.SOUTH) == null
                && EquipmentOR02.read(level, root, Direction.SOUTH) == null,
                "invalid owner yielded a reading");
        h.succeed();
    }
}
