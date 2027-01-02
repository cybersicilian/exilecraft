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

/** No reactor initialization, fuel, operation or native field writes. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ReactorMonitorFaultGameTest {
    private ReactorMonitorFaultGameTest() {}

    @GameTest(template = "empty", batch = "reactor_monitor_fault")
    public static void unavailableAndObstructedMonitorReportFault(GameTestHelper h) {
        h.assertTrue(ModList.get().isLoaded("oritech"), "Oritech required");
        var level = h.getLevel();
        var root = h.absolutePos(new BlockPos(5, 2, 5));
        var controller = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("oritech:reactor_controller")).orElseThrow();
        var layout = NativeFrames.get("oritech:reactor_controller" + ServicePosts.SUFFIX + "/0");
        h.assertTrue(layout != null, "reactor layout missing");
        var out = ServicePosts.outward(layout);
        var face = out.getClockWise();
        var panel = root.relative(out, 3).relative(face);
        level.setBlockAndUpdate(root, controller.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, out));
        var entity = level.getBlockEntity(root);
        h.assertTrue(entity != null, "controller entity missing");
        var before = entity.saveWithoutMetadata(level.registryAccess());
        h.assertTrue(ServicePosts.reactorPanelFault(level, root, layout, panel, face).contains("unavailable"),
                "uninitialized reactor must not appear valid");
        level.setBlockAndUpdate(panel.relative(face), Blocks.STONE.defaultBlockState());
        h.assertTrue(ServicePosts.reactorPanelFault(level, root, layout, panel, face).contains("Clear"),
                "obstructed face must report clearance");
        h.assertTrue(before.equals(entity.saveWithoutMetadata(level.registryAccess())), "inspection changed controller");
        level.removeBlock(panel.relative(face), false);
        level.setBlockAndUpdate(root, Blocks.STONE.defaultBlockState());
        h.assertTrue(layout.drawing().site().fault(level, root, out) != null,
                "replacement owner must fail the existing site check");
        h.succeed();
    }
}
