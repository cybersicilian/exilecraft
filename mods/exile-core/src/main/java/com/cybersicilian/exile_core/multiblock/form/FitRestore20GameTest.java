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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Two fresh GameTest worlds: resume must be a verified copy of the closed save world. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FitRestore20GameTest {
    private static final String HOST = "celestech:plasma_arc_furnace";
    private static final BlockPos ROOT = new BlockPos(88, 74, 88);
    private FitRestore20GameTest() {}

    @GameTest(template = "empty", batch = "fit_restore20", timeoutTicks = 100)
    public static void paidFittingSurvivesRestart(GameTestHelper h) {
        var phase = System.getProperty("exile.test.phase", "");
        h.assertTrue(phase.equals("save") || phase.equals("resume"), "dedicated restart phase required");
        var world = h.getLevel();
        h.assertTrue(h.absolutePos(BlockPos.ZERO).distSqr(ROOT) > 1024, "fixture intersects test structure");
        world.setChunkForced(5, 5, true);
        world.getChunkAt(ROOT);
        if (phase.equals("save")) {
            h.assertTrue(world.getBlockState(ROOT).isAir(), "fresh test world required");
            var block = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(HOST)).orElseThrow();
            var state = block.defaultBlockState();
            if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING))
                state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
            world.setBlockAndUpdate(ROOT, state);
            block.setPlacedBy(world, ROOT, state, null, ItemStack.EMPTY);
            var owner = world.getBlockEntity(ROOT);
            h.assertTrue(owner != null && owner.getClass().getName().equals("com.crist.celestech.procesado.ProcesadoBE"), "native controller missing");
            var layout = NativeFrames.layouts().values().stream()
                    .filter(d -> d.drawing().block().equals(HOST) && d.owner(owner)).findFirst().orElseThrow();
            h.assertTrue(layout.anchor(world, ROOT), "native anchor missing");
            var frame = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:cobalt_machine_frame"))
                    .orElseThrow().defaultBlockState();
            for (var offset : layout.frames()) {
                h.assertTrue(world.isEmptyBlock(ROOT.offset(offset)), "frame overlaps native structure");
                world.setBlockAndUpdate(ROOT.offset(offset), frame);
            }
            BlockPos site = null;
            Direction face = null;
            for (var offset : layout.sockets()) {
                for (var side : Direction.Plane.HORIZONTAL) {
                    if (layout.allows(offset, side, FrameSocket.Role.PANEL) && FrameSocket.clear(world, ROOT.offset(offset), side)) {
                        site = ROOT.offset(offset); face = side; break;
                    }
                }
                if (site != null) break;
            }
            h.assertTrue(site != null && face != null, "panel site missing");
            var player = MockPlayers.join(h, "FitRestore20");
            try {
                var paid = FacadeItem.stack(FrameSocket.Role.PANEL, PanelGrade.COBALT);
                player.setPos(site.relative(face, 2).getBottomCenter());
                player.setItemInHand(InteractionHand.MAIN_HAND, paid);
                var hit = new BlockHitResult(site.getCenter().relative(face, .5), face, site, false);
                world.getBlockState(site).useItemOn(paid, world, player, InteractionHand.MAIN_HAND, hit);
                h.assertTrue(paid.isEmpty(), "one paid panel was not consumed");
            } finally { MockPlayers.leave(player); }
        }
        verify(h);
        h.runAfterDelay(20, () -> {
            verify(h);
            world.setChunkForced(5, 5, false);
            System.out.println("FITRESTORE20 " + phase + " OK");
            h.succeed();
        });
    }

    private static void verify(GameTestHelper h) {
        var world = h.getLevel();
        var owner = world.getBlockEntity(ROOT);
        h.assertTrue(owner != null && owner.getClass().getName().equals("com.crist.celestech.procesado.ProcesadoBE"), "controller identity lost");
        var layout = NativeFrames.layouts().values().stream()
                .filter(d -> d.drawing().block().equals(HOST) && d.owner(owner)).findFirst().orElseThrow();
        h.assertTrue(layout.anchor(world, ROOT), "owner anchor lost");
        int count = 0;
        for (var offset : layout.sockets()) {
            if (!(world.getBlockEntity(ROOT.offset(offset)) instanceof FormedPartBlockEntity part) || !part.fitted()) continue;
            for (var face : part.rack().faces()) {
                count++;
                h.assertTrue(part.masterPos().equals(ROOT), "fitting owner changed");
                h.assertTrue(part.nativeDesign().equals(layout.key()) && part.rack().role(face) == FrameSocket.Role.PANEL
                        && part.rack().module(face).grade() == PanelGrade.COBALT, "fitting identity changed");
            }
        }
        h.assertTrue(count == 1, "paid fitting lost or duplicated: " + count);
    }
}
