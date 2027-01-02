package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.simibubi.create.content.kinetics.belt.BeltBlock;
import com.simibubi.create.content.kinetics.belt.item.BeltConnectorItem;
import java.lang.reflect.Method;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;

/** Isolated transport and observer checks; this does not form or route a native forge. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class DockCycleGameTest {
    private DockCycleGameTest() {}

    private static boolean conveyor(GameTestHelper h, BlockPos pos) {
        try {
            Class<?> type = Class.forName(DockInterlock.class.getName() + "$Conveyor");
            Method ready = type.getDeclaredMethod("ready", net.minecraft.server.level.ServerLevel.class, BlockPos.class);
            ready.setAccessible(true);
            return (boolean) ready.invoke(null, h.getLevel(), pos);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("Dock conveyor predicate unavailable", e);
        }
    }

    @GameTest(template="empty", batch="dock_cycle", timeoutTicks=100)
    public static void poweredBeltStopsWhenDriveIsRemoved(GameTestHelper h) {
        var level = h.getLevel();
        var start = h.absolutePos(new BlockPos(2, 2, 3));
        var end = start.east(3);
        var motor = start.north();
        var drive = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("create:creative_motor")).orElseThrow();
        BeltConnectorItem.createBelts(level, start, end);
        BeltBlock.initBelt(level, start);
        h.assertFalse(conveyor(h, start), "unpowered belt reported moving");
        level.setBlockAndUpdate(motor, drive.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.SOUTH));
        h.runAfterDelay(20, () -> {
            h.assertTrue(conveyor(h, start), "native belt did not acquire a healthy kinetic drive");
            level.removeBlock(motor, false);
            h.runAfterDelay(20, () -> {
                h.assertFalse(conveyor(h, start), "belt remained ready after drive removal");
                level.setBlockAndUpdate(start, Blocks.AIR.defaultBlockState());
                h.assertFalse(conveyor(h, start), "removed belt remained ready");
                h.succeed();
            });
        });
    }

    @GameTest(template="empty", batch="dock_cycle")
    public static void absentRecoveryDoesNotDebit(GameTestHelper h) {
        var level = h.getLevel();
        var root = h.absolutePos(new BlockPos(3, 2, 3));
        var at = root.east();
        var forge = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("celestech:forge_core")).orElseThrow();
        var frame = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:steel_machine_frame")).orElseThrow()
                .defaultBlockState();
        level.setBlockAndUpdate(root, forge.defaultBlockState());
        level.setBlockAndUpdate(at, frame.setValue(MachineFrame.STAGED, true));
        var part = (FormedPartBlockEntity) level.getBlockEntity(at);
        part.set(root, frame, null);
        var layout = NativeFrames.get("celestech:forge_core/forja/horizontal/0");
        h.assertTrue(layout != null, "forge drawing missing");
        part.rack().replace(Direction.EAST, FacadeItem.stack(FrameSocket.Role.OUTPUT, PanelGrade.STEEL));
        part.rack().toggleGuard(Direction.EAST);
        var owner = level.getBlockEntity(root);
        var link = new NativeAccess(level, layout, root, owner, part, Direction.EAST, FrameSocket.Role.OUTPUT,
                part.rack().rates(Direction.EAST), part.rack().revision(Direction.EAST), owner);
        h.assertFalse(link.open(), "unformed native forge unexpectedly opened");
        h.assertTrue(DockInterlock.canArm(DockInterlock.SORT, FrameSocket.Role.OUTPUT)
                && !DockInterlock.canArm(DockInterlock.SORT, FrameSocket.Role.INPUT), "wrong sort guard role");
        h.assertFalse(DockInterlock.permits(link), "guard opened without a recovery assembly");
        h.assertTrue(DockInterlock.report(level, root, "celestech:forge_core").contains("Connect an enabled Recovery Assembly"),
                "missing recovery diagnostic");
        var stock = new ItemStackHandler(1);
        stock.setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 3));
        var observed = DispatchObserver.wrap(link, stock);
        h.assertTrue(observed instanceof DispatchObserver, "guarded output was not observed");
        h.assertTrue(observed.extractItem(0, 2, true).isEmpty() && observed.extractItem(0, 2, false).isEmpty()
                && stock.getStackInSlot(0).getCount() == 3, "missing service debited delegate");
        h.assertTrue(observed.insertItem(0, new ItemStack(Items.IRON_INGOT), false).getCount() == 1,
                "output observer accepted insertion");
        part.rack().toggleGuard(Direction.EAST);
        h.assertTrue(DockInterlock.permits(link) && DispatchObserver.wrap(link, stock) == stock,
                "standard transfer did not remove the extra guard");
        h.succeed();
    }
}
