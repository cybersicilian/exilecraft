package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import java.lang.reflect.Method;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/** Real Oritech stock and native formation; no ore production or invented storage. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class DrillOutletCycleGameTest {
    private static final String HOST = "oritech:deep_drill_block";
    private static final String DRAWING = HOST + "/deep_drill_block/horizontal/0";
    private DrillOutletCycleGameTest() {}

    private static BlockState block(String id) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).orElseThrow().defaultBlockState();
    }

    /** Ask the native controller for its core positions and use its own assembly operation. */
    private static void assemble(GameTestHelper h, BlockPos root) {
        var world = h.getLevel();
        var owner = world.getBlockEntity(root);
        try {
            Method positions = owner.getClass().getMethod("getCorePositions");
            Method facing = owner.getClass().getMethod("getFacingForMultiblock");
            Method rotate = Class.forName("rearth.oritech.util.Geometry")
                    .getMethod("rotatePosition", Vec3i.class, Direction.class);
            var offsets = (List<?>) positions.invoke(owner);
            h.assertTrue(offsets.size() == 26, "unexpected native drill core count");
            for (var offset : offsets) {
                var delta = (Vec3i) rotate.invoke(null, offset, facing.invoke(owner));
                world.setBlockAndUpdate(root.offset(delta), block("oritech:machine_core_1"));
            }
            var formed = owner.getClass().getMethod("initMultiblock", BlockState.class)
                    .invoke(owner, world.getBlockState(root));
            h.assertTrue(Boolean.TRUE.equals(formed), "native drill assembly failed");
            h.assertTrue(OritechCores.attached(owner), "native core links not reciprocal");
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("Oritech native assembly API unavailable", e);
        }
    }

    @GameTest(template = "empty", batch = "drill_outlet_cycle")
    public static void nativeStockThroughPaidOutput(GameTestHelper h) {
        var world = h.getLevel();
        var root = h.absolutePos(new BlockPos(7, 4, 7));
        var drill = block(HOST).setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
        world.setBlockAndUpdate(root, drill);
        assemble(h, root);
        var owner = world.getBlockEntity(root);
        var layout = NativeFrames.get(DRAWING);
        h.assertTrue(layout != null && layout.anchor(world, root), "native drill drawing or formation missing");
        for (var offset : layout.frames()) world.setBlockAndUpdate(root.offset(offset), block("exile_core:cobalt_machine_frame"));
        h.assertTrue(layout.fits(world, root), "paid frame conflicts with native drill");
        var outputPos = root.offset(-1, -1, -1);
        var side = Direction.NORTH;
        h.assertTrue(layout.allows(outputPos.subtract(root), side, FrameSocket.Role.OUTPUT), "output socket missing");
        var player = MockPlayers.join(h, "DrillOutletFitter");
        try {
            player.setPos(outputPos.relative(side, 2).getBottomCenter());
            var paid = FacadeItem.stack(FrameSocket.Role.OUTPUT, PanelGrade.COBALT);
            player.setItemInHand(InteractionHand.MAIN_HAND, paid);
            var hit = new BlockHitResult(outputPos.getCenter().relative(side, .5), side, outputPos, false);
            world.getBlockState(outputPos).useItemOn(paid, world, player, InteractionHand.MAIN_HAND, hit);
            h.assertTrue(paid.isEmpty(), "output was not authorized and paid");
            var part = (FormedPartBlockEntity) world.getBlockEntity(outputPos);
            var link = NativeAccess.link(part, side);
            h.assertTrue(link != null && link.owner() == owner && link.open(), "paid output did not retain native owner");
            for (var direction : Direction.values()) {
                var nativeSide = world.getCapability(Capabilities.ItemHandler.BLOCK, root, direction);
                h.assertTrue(nativeSide != null && nativeSide.getSlots() > 0, "native drill side missing: " + direction);
            }
            h.assertTrue(!NativeRoutes.permits(HOST, owner, Direction.UP, FrameSocket.Role.OUTPUT)
                    && !NativeRoutes.permits(HOST, owner, side, FrameSocket.Role.INPUT), "unintended drill route");
            var nativeStock = world.getCapability(Capabilities.ItemHandler.BLOCK, root, side);
            h.assertTrue(nativeStock instanceof IItemHandlerModifiable, "native test seeding unavailable");
            ((IItemHandlerModifiable) nativeStock).setStackInSlot(0, new ItemStack(Items.RAW_IRON, 4));
            var output = world.getCapability(Capabilities.ItemHandler.BLOCK, outputPos, side);
            h.assertTrue(output != null, "paid output capability missing");
            h.assertTrue(output.insertItem(0, new ItemStack(Items.DIRT), false).getCount() == 1,
                    "output accepted insertion");
            h.assertTrue(output.extractItem(0, 2, true).getCount() == 2
                    && nativeStock.getStackInSlot(0).getCount() == 4, "simulation debited native inventory");
            h.assertTrue(output.extractItem(0, 2, false).getCount() == 2
                    && nativeStock.getStackInSlot(0).getCount() == 2, "paid output did not extract native stock");
            h.assertTrue(output.getSlots() > 0 && output.getStackInSlot(0).getCount() == 2,
                    "open output did not expose native stock");
            part.rack().toggleGuard(side);
            h.assertTrue(output.getSlots() == 0 && output.getStackInSlot(0).isEmpty(),
                    "isolated stale output exposed native stock");
            var rejected = output.insertItem(0, new ItemStack(Items.DIRT, 3), false);
            h.assertTrue(rejected.is(Items.DIRT) && rejected.getCount() == 3,
                    "isolated stale output consumed the offer");
            h.assertTrue(output.extractItem(0, 1, false).isEmpty(), "guard change left a stale lease open");
            h.assertTrue(nativeStock.getStackInSlot(0).is(Items.RAW_IRON)
                    && nativeStock.getStackInSlot(0).getCount() == 2,
                    "isolated stale operations changed native inventory");
            var guarded = world.getCapability(Capabilities.ItemHandler.BLOCK, outputPos, side);
            h.assertTrue(guarded != null && guarded.extractItem(0, 1, false).isEmpty()
                    && nativeStock.getStackInSlot(0).getCount() == 2, "missing recovery debited native stock");
            h.assertTrue(world.getBlockEntity(root) == owner && layout.anchor(world, root), "controller or formation replaced");
        } finally {
            MockPlayers.leave(player);
        }
        h.succeed();
    }
}
