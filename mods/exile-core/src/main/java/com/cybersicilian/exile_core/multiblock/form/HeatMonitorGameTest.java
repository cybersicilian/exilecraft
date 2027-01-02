package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** Safe offline-world checks: never fuel, initialize, or operate the reactor. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class HeatMonitorGameTest {
    private static final String HOST = "oritech:reactor_controller";
    private HeatMonitorGameTest() {}

    @GameTest(template = "empty", batch = "heat_monitor")
    public static void uninitializedReactorRejectsPaidFittings(GameTestHelper h) {
        h.assertTrue(ModList.get().isLoaded("oritech"), "Oritech must be loaded in this test pack");
        var controller = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(HOST)).orElseThrow();
        var frame = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:duratium_machine_frame")).orElseThrow();
        var world = h.getLevel();
        var root = h.absolutePos(new BlockPos(5, 2, 5));
        var state = controller.defaultBlockState();
        h.assertTrue(state.hasProperty(BlockStateProperties.HORIZONTAL_FACING), "controller has no horizontal facing");
        for (int turn = 0; turn < 4; turn++) {
            var layout = NativeFrames.get(HOST + ServicePosts.SUFFIX + "/" + turn);
            h.assertTrue(layout != null && layout.service(), "missing reactor service drawing " + turn);
            var out = ServicePosts.outward(layout);
            world.setBlockAndUpdate(root, state.setValue(BlockStateProperties.HORIZONTAL_FACING, out));
            for (var offset : layout.frames()) world.setBlockAndUpdate(root.offset(offset), frame.defaultBlockState());
            h.assertTrue(layout.fits(world, root), "reactor frame does not fit at turn " + turn);
            h.assertTrue(ServicePosts.anchor(world, root, layout), "front approach not recognized " + turn);
            h.assertTrue(!ContainmentStation.valid(world, root, out), "uninitialized reactor reported valid");
            h.assertTrue(ContainmentStation.report(world, root, out.getOpposite()) == null,
                    "wrong-facing reactor reported valid");
            var upright = root.relative(out, 3).relative(out.getClockWise());
            var side = out.getClockWise();
            h.assertTrue(layout.allows(upright.subtract(root), side, Role.RECEIVER), "missing receiver socket");
            h.assertTrue(NativeFrames.prepare(world, upright, side, Role.RECEIVER) == null,
                    "uninitialized reactor accepted receiver");
            h.assertTrue(!ServicePosts.available(world, root, layout, Role.PANEL), "uninitialized reactor accepted panel");
            for (var offset : layout.frames()) world.removeBlock(root.offset(offset), false);
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "heat_monitor")
    public static void rejectedFittingKeepsItsItem(GameTestHelper h) {
        h.assertTrue(ModList.get().isLoaded("oritech"), "Oritech must be loaded in this test pack");
        var world = h.getLevel();
        var root = h.absolutePos(new BlockPos(5, 2, 5));
        var controller = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(HOST)).orElseThrow();
        var frame = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:duratium_machine_frame")).orElseThrow();
        var layout = NativeFrames.get(HOST + ServicePosts.SUFFIX + "/0");
        h.assertTrue(layout != null, "missing reactor service drawing");
        var out = ServicePosts.outward(layout);
        world.setBlockAndUpdate(root, controller.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, out));
        for (var offset : layout.frames()) world.setBlockAndUpdate(root.offset(offset), frame.defaultBlockState());
        var side = out.getClockWise();
        var upright = root.relative(out, 3).relative(side);
        h.runAfterDelay(3, () -> {
            var player = MockPlayers.join(h, "HeatMonitorFitter");
            try {
                player.setPos(upright.relative(side, 2).getBottomCenter());
                var item = FacadeItem.stack(Role.RECEIVER, PanelGrade.DURATIUM);
                player.setItemInHand(InteractionHand.MAIN_HAND, item);
                var hit = new BlockHitResult(upright.getCenter().relative(side, .5), side, upright, false);
                world.getBlockState(upright).useItemOn(item, world, player, InteractionHand.MAIN_HAND, hit);
                h.assertTrue(item.getCount() == 1 && !MachineFrame.staged(world.getBlockState(upright)),
                        "rejected fitting consumed or staged");
                h.assertTrue(world.getBlockState(root).is(controller) && world.getBlockState(root.relative(out)).is(Blocks.AIR),
                        "rejection changed controller or aisle");
            } finally {
                MockPlayers.leave(player);
            }
            h.succeed();
        });
    }
}
