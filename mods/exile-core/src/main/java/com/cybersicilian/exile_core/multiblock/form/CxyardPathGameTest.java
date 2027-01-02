package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;

/** Shipyard guard and staging checks. This fixture does not form the native yard. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CxyardPathGameTest {
    private CxyardPathGameTest() {}

    private static String fuel(GameTestHelper h, BlockPos separator, IFluidHandler left, IFluidHandler right) {
        try {
            var method = DockInterlock.class.getDeclaredMethod("fuel", net.minecraft.server.level.ServerLevel.class,
                    BlockPos.class, IFluidHandler.class, IFluidHandler.class);
            method.setAccessible(true);
            var reading = method.invoke(null, h.getLevel(), separator, left, right);
            var label = reading.getClass().getDeclaredMethod("label");
            var ready = reading.getClass().getDeclaredMethod("ready");
            label.setAccessible(true);
            ready.setAccessible(true);
            return ready.invoke(reading) + ":" + label.invoke(reading);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("Fuel reserve reading unavailable", e);
        }
    }

    @GameTest(template="empty", batch="cxyard_path")
    public static void reserveRemovalAndRetry(GameTestHelper h) {
        var separator = h.absolutePos(new BlockPos(3, 2, 3));
        var brass = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("create:brass_casing")).orElseThrow();
        var hydrogen = BuiltInRegistries.FLUID.getOptional(ResourceLocation.parse("celestech:liquid_hydrogen")).orElseThrow();
        var oxygen = BuiltInRegistries.FLUID.getOptional(ResourceLocation.parse("celestech:liquid_oxygen")).orElseThrow();
        var left = new FluidTank(1000);
        var right = new FluidTank(1000);
        left.setFluid(new FluidStack(hydrogen, 321));
        right.setFluid(new FluidStack(oxygen, 456));
        h.assertTrue(fuel(h, separator, left, right).startsWith("false:"), "missing separator opened guard");
        h.getLevel().setBlockAndUpdate(separator, brass.defaultBlockState());
        h.assertTrue(fuel(h, separator, left, right).startsWith("true:"), "filled reserves did not open guard");
        right.setFluid(FluidStack.EMPTY);
        h.assertTrue(fuel(h, separator, left, right).startsWith("false:"), "empty oxygen opened guard");
        right.setFluid(new FluidStack(oxygen, 456));
        h.assertTrue(fuel(h, separator, left, right).startsWith("true:"), "restored reserve did not permit retry");
        h.assertTrue(left.getFluidAmount() == 321 && right.getFluidAmount() == 456, "reading consumed reserve");
        h.succeed();
    }

    @GameTest(template="empty", batch="cxyard_path")
    public static void armedInputWithoutVesselAndRetry(GameTestHelper h) {
        var level = h.getLevel();
        var root = h.absolutePos(new BlockPos(3, 2, 3));
        var at = root.east();
        var yard = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("celestech:rocket_shipyard")).orElseThrow();
        var frame = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:steel_machine_frame")).orElseThrow().defaultBlockState();
        level.setBlockAndUpdate(root, yard.defaultBlockState());
        level.setBlockAndUpdate(at, frame.setValue(MachineFrame.STAGED, true));
        var part = (FormedPartBlockEntity) level.getBlockEntity(at);
        part.set(root, frame, null);
        var layout = NativeFrames.get("celestech:rocket_shipyard/astillero_cohetes/horizontal/0");
        h.assertTrue(layout != null, "shipyard drawing missing");
        part.rack().replace(Direction.EAST, FacadeItem.stack(FrameSocket.Role.INPUT, PanelGrade.STEEL));
        part.rack().toggleGuard(Direction.EAST);
        var owner = level.getBlockEntity(root);
        var link = new NativeAccess(level, layout, root, owner, part, Direction.EAST, FrameSocket.Role.INPUT,
                part.rack().rates(Direction.EAST), part.rack().revision(Direction.EAST), owner);
        h.assertTrue(DockInterlock.bank("celestech:rocket_shipyard") == DockInterlock.FUEL
                && DockInterlock.canArm(DockInterlock.FUEL, FrameSocket.Role.INPUT), "shipyard input guard unavailable");
        h.assertFalse(DockInterlock.permits(link), "armed input opened without vessel");
        h.assertTrue(DockInterlock.report(level, root, "celestech:rocket_shipyard").contains("Connect an enabled Pressure Vessel"),
                "missing vessel diagnostic");
        var input = NativeAccess.itemPort(link, false);
        var cargo = new ItemStack(Items.IRON_INGOT, 3);
        h.assertTrue(input.insertItem(0, cargo, false).getCount() == 3, "blocked input accepted cargo");
        part.rack().toggleGuard(Direction.EAST);
        h.assertTrue(DockInterlock.permits(link), "standard transfer did not clear guard");
        h.assertFalse(link.open(), "unformed yard unexpectedly opened");
        h.assertTrue(input.insertItem(0, cargo, false).getCount() == 3, "unformed retry accepted cargo");
        var stock = new ItemStackHandler(20);
        var staged = new StagingSlots(stock, true, StagingSlots.Layout.SHIPYARD);
        h.assertTrue(staged.insertItem(0, cargo, true).isEmpty() && stock.getStackInSlot(0).isEmpty(), "simulation changed cargo");
        h.assertTrue(staged.insertItem(0, cargo, false).isEmpty() && stock.getStackInSlot(0).getCount() == 3, "staging retry lost cargo");
        h.assertTrue(staged.insertItem(12, cargo, false).getCount() == 3, "input accepted delivery slot");
        h.succeed();
    }
}
