package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Cold observation only: no reactor initialization, fuel, or operation. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class Fitted04GameTest {
    private Fitted04GameTest() {}

    @GameTest(template = "empty", batch = "fitted04_missing_frame")
    public static void reactorServiceRejectsMissingFrame(GameTestHelper h) {
        h.assertTrue(ModList.get().isLoaded("oritech"), "Oritech required");
        var controller = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("oritech:reactor_controller")).orElseThrow();
        var frame = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:duratium_machine_frame")).orElseThrow();
        var layout = NativeFrames.get("oritech:reactor_controller" + ServicePosts.SUFFIX + "/0");
        h.assertTrue(layout != null && layout.service() && !layout.frames().isEmpty(), "reactor service layout missing");
        var level = h.getLevel();
        var root = h.absolutePos(new BlockPos(5, 2, 5));
        var out = ServicePosts.outward(layout);
        var state = controller.defaultBlockState();
        h.assertTrue(state.hasProperty(BlockStateProperties.HORIZONTAL_FACING), "controller facing missing");
        level.setBlockAndUpdate(root, state.setValue(BlockStateProperties.HORIZONTAL_FACING, out));
        var entity = level.getBlockEntity(root);
        h.assertTrue(entity != null, "controller entity missing");
        var missing = layout.frames().iterator().next();
        for (var offset : layout.frames()) {
            if (!offset.equals(missing)) level.setBlockAndUpdate(root.offset(offset), frame.defaultBlockState());
        }
        h.assertTrue(level.getBlockState(root.offset(missing)).isAir(), "missing frame position occupied");
        h.assertTrue(ServicePosts.link(level, root, layout) != null, "service link prerequisite missing");
        var before = entity.saveWithoutMetadata(level.registryAccess());
        h.assertTrue(!layout.fits(level, root), "layout accepted a missing frame member");
        h.assertTrue(before.equals(entity.saveWithoutMetadata(level.registryAccess())), "incomplete-frame inspection changed controller");
        level.setBlockAndUpdate(root.offset(missing), frame.defaultBlockState());
        before = entity.saveWithoutMetadata(level.registryAccess());
        h.assertTrue(layout.fits(level, root), "complete frame must fit");
        h.assertTrue(before.equals(entity.saveWithoutMetadata(level.registryAccess())), "inspection changed controller");
        h.succeed();
    }
}
