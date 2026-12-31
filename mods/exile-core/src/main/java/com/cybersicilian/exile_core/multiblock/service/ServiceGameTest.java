package com.cybersicilian.exile_core.multiblock.service;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.form.FormGameTest;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ObserverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ServiceGameTest {
    private ServiceGameTest() {}
    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).orElseThrow();
    }

    static BlockState smartFacing(Direction direction) {
        return block("create:content_observer").defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, direction);
    }

    private static BlockPos fit(GameTestHelper h, BlockPos at, Direction side) {
        var l = h.getLevel();
        var eye = at.relative(side);
        var core = eye.relative(side);
        var smart = smartFacing(side.getOpposite());
        h.assertTrue(ServiceEye.ingredient().orElseThrow() == smart.getBlock(), "service cue must name the Smart Observer");
        l.setBlockAndUpdate(eye, smart);
        l.setBlockAndUpdate(core, block("exile_core:brass_machine_core").defaultBlockState());
        return core;
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "service_fittings")
    public static void chamberAddsBatchesUntilRemoved(GameTestHelper h) {
        var id = com.cybersicilian.exile_core.alchemy.GreatCauldron.ID;
        if (!ModList.get().isLoaded("create") || !FormGameTest.placeable(id)) { h.succeed(); return; }
        var frame = FormGameTest.build(h, id, FormGameTest.hammer());
        h.assertTrue(FormGameTest.strikeAt(h, frame.struck(), frame.hammer()) == FormService.Outcome.FORMED, "cauldron");
        var level = h.getLevel();
        var at = h.absolutePos(frame.controller());
        var vat = at.east();
        var core = fit(h, at, Direction.SOUTH);
        int before = com.cybersicilian.exile_core.alchemy.GreatCauldron.batch(level, vat);
        level.setBlockAndUpdate(core.above(), block("create:brass_casing").defaultBlockState());
        h.assertTrue(com.cybersicilian.exile_core.alchemy.GreatCauldron.batch(level, vat) == before + 1, "brass bottles");
        var link = ServiceLink.from(level, core, Direction.SOUTH);
        var yard = ServiceYards.plan(link, link.module(level));
        for (var cell : yard.cells()) level.setBlockAndUpdate(cell.at(link), block(cell.block().toString()).defaultBlockState());
        h.assertTrue(com.cybersicilian.exile_core.alchemy.GreatCauldron.batch(level, vat) == before + 2, "complete bottling bench");
        var courses = yard.sections().courses();
        h.assertTrue(courses.size() == 1, "the cauldron accepts one extra bench");
        for (var course : courses) {
            for (var c : course) level.setBlockAndUpdate(c.at(link), block(c.block().toString()).defaultBlockState());
            int n = 1;
            h.assertTrue(ServiceYards.installed(level, link).sections() == n, "counted beyond a gap");
            h.assertTrue(com.cybersicilian.exile_core.alchemy.GreatCauldron.batch(level, vat) == before + 2 + n, "bench batch");
        }
        var joint = courses.getFirst().getFirst();
        level.removeBlock(joint.at(link), false);
        h.assertTrue(ServiceYards.installed(level, link).sections() == 0, "retained detached bench");
        level.setBlockAndUpdate(joint.at(link), block(joint.block().toString()).defaultBlockState());
        h.assertTrue(ServiceYards.installed(level, link).sections() == 1, "failed recovery");
        level.removeBlock(yard.cells().getLast().at(link), false);
        h.assertTrue(com.cybersicilian.exile_core.alchemy.GreatCauldron.batch(level, vat) == before + 1, "incomplete bench");
        level.setBlockAndUpdate(core, block("exile_core:cobalt_machine_core").defaultBlockState());
        h.assertTrue(com.cybersicilian.exile_core.alchemy.GreatCauldron.batch(level, vat) == before + 3, "cobalt bottles");
        level.removeBlock(core.above(), false);
        h.assertTrue(com.cybersicilian.exile_core.alchemy.GreatCauldron.batch(level, vat) == before, "chamber removed");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "service_fittings")
    public static void serviceFollowsTheEye(GameTestHelper h) {
        for (Direction face : Direction.values()) {
            var vanilla = Blocks.OBSERVER.defaultBlockState().setValue(ObserverBlock.FACING, face);
            h.assertTrue(!ServiceEye.isEye(vanilla) && ServiceEye.target(vanilla) == null, "vanilla service eye " + face);
        }
        if (!ModList.get().isLoaded("create")) {
            h.assertTrue(ServiceEye.ingredient().isEmpty(), "service cue has a fallback without Create");
            h.succeed();
            return;
        }
        var frame = FormGameTest.build(h, ResourceLocation.parse("exile_core:gravel_riddle"), FormGameTest.hammer());
        h.assertTrue(FormGameTest.strikeAt(h, frame.struck(), frame.hammer()) == FormService.Outcome.FORMED, "riddle");
        var l = h.getLevel();
        var at = h.absolutePos(frame.controller());
        var m = (FormedMasterBlockEntity)l.getBlockEntity(at);
        var side = Direction.SOUTH;
        var core = fit(h, at, side);
        h.assertTrue(MachinePanels.upgrades(m).stats().count() == 0, "bare relay used a slot");
        l.setBlockAndUpdate(core.above(), block("create:brass_casing").defaultBlockState());
        h.assertTrue(MachinePanels.upgrades(m).stats().count() == 0, "riddle cannot parallelize");
        l.setBlockAndUpdate(core.above(), block("create:encased_fan").defaultBlockState());
        h.assertTrue(MachinePanels.upgrades(m).stats().ticks(120) == 100, "missing fan bonus");
        l.setBlockAndUpdate(core, block("exile_core:bronze_machine_core").defaultBlockState());
        h.assertTrue(MachinePanels.upgrades(m).stats().ticks(130) == 100, "bronze fan");
        l.setBlockAndUpdate(core, block("exile_core:cobalt_machine_core").defaultBlockState());
        h.assertTrue(MachinePanels.upgrades(m).stats().ticks(140) == 100, "cobalt fan");
        var smart = l.getBlockState(at.south());
        var target = smart.getBlock().getStateDefinition().getProperty("target");
        var tilted = smart;
        for (int i = 0; i < 2; i++) {
            tilted = tilted.cycle(target);
            l.setBlockAndUpdate(at.south(), tilted);
            h.assertTrue(MachinePanels.upgrades(m).stats().count() == 0, "vertical eye counted");
        }
        l.setBlockAndUpdate(at.south(), smart.setValue(BlockStateProperties.HORIZONTAL_FACING, side));
        h.assertTrue(MachinePanels.upgrades(m).stats().count() == 0, "outward smart eye counted");
        l.setBlockAndUpdate(at.south(), Blocks.OBSERVER.defaultBlockState().setValue(ObserverBlock.FACING, side.getOpposite()));
        h.assertTrue(MachinePanels.upgrades(m).stats().count() == 0, "vanilla observer granted a machine upgrade");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "service_fittings")
    public static void vaultHasOneInventory(GameTestHelper h) {
        if (!ModList.get().isLoaded("create")) { h.succeed(); return; }
        var l = h.getLevel();
        var at = h.absolutePos(new BlockPos(1, 2, 2));
        l.setBlockAndUpdate(at, block("create:item_vault").defaultBlockState());
        var core = fit(h, at, Direction.EAST);
        h.runAfterDelay(5, () -> {
            var port = l.getCapability(Capabilities.ItemHandler.BLOCK, core, Direction.EAST);
            var original = l.getCapability(Capabilities.ItemHandler.BLOCK, at, Direction.EAST);
            h.assertTrue(port != null && original != null, "missing port");
            h.assertTrue(l.getCapability(Capabilities.ItemHandler.BLOCK, core, Direction.WEST) == null, "backflow");
            var input = new ItemStack(Items.APPLE);
            h.assertTrue(port.insertItem(0, input, true).isEmpty() && original.getStackInSlot(0).isEmpty(), "simulation changed contents");
            h.assertTrue(port.insertItem(0, input, false).isEmpty() && original.getStackInSlot(0).getCount() == 1, "insertion");
            var other = core.east(2);
            l.setBlockAndUpdate(other, block("create:item_vault").defaultBlockState());
            l.setBlockAndUpdate(core.east(), smartFacing(Direction.EAST));
            l.setBlockAndUpdate(core.above(), block("create:chute").defaultBlockState());
            var destination = l.getCapability(Capabilities.ItemHandler.BLOCK, other, Direction.WEST);
            h.assertTrue(destination != null, "second vault not accessible");
            ServiceTransfer.tick(l, core);
            h.assertTrue(original.getStackInSlot(0).isEmpty() && destination.getStackInSlot(0).getCount() == 1,
                    "west to east handoff");
            l.setBlockAndUpdate(core, block("exile_core:cobalt_machine_core").defaultBlockState());
            original.insertItem(0, new ItemStack(Items.APPLE, 4), false);
            ServiceTransfer.tick(l, core);
            h.assertTrue(original.getStackInSlot(0).getCount() == 1 && destination.getStackInSlot(0).getCount() == 4,
                    "cobalt moves exactly three");
            var current = l.getCapability(Capabilities.ItemHandler.BLOCK, core, Direction.EAST);
            h.assertTrue(current != null, "cobalt port unavailable");
            var valve = Blocks.LEVER.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.LeverBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR);
            l.setBlockAndUpdate(core.above(), valve.setValue(net.minecraft.world.level.block.LeverBlock.POWERED, true));
            h.assertTrue(current.getSlots() == 0 && current.extractItem(0, 1, false).isEmpty(), "isolation valve");
            l.setBlockAndUpdate(core.above(), valve);
            h.assertTrue(current.getStackInSlot(0).getCount() == 1, "port did not reopen");
            l.removeBlock(at.east(), false);
            h.assertTrue(current.extractItem(0, 1, false).isEmpty() && original.getStackInSlot(0).getCount() == 1, "cached link survived");
            h.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "service_fittings")
    public static void vaultKeepsPaceAcrossPages(GameTestHelper h) {
        var input = new net.neoforged.neoforge.items.ItemStackHandler(20);
        var output = new net.neoforged.neoforge.items.ItemStackHandler(20);
        input.setStackInSlot(0, new ItemStack(Items.APPLE, 9));
        for (int phase = 0; phase < 9; phase++)
            h.assertTrue(ServiceTransfer.move(input, output, phase).moved(), "missed vault cycle " + phase);
        h.assertTrue(output.getStackInSlot(0).getCount() == 9, "split the leading stack");
        int full = Math.min(output.getSlotLimit(0), new ItemStack(Items.APPLE).getMaxStackSize());
        for (int i = 0; i < 19; i++) output.setStackInSlot(i, new ItemStack(Items.APPLE, full));
        input.setStackInSlot(9, new ItemStack(Items.APPLE));
        for (int phase = 0; phase < 9; phase++) ServiceTransfer.move(input, output, phase);
        h.assertTrue(input.getStackInSlot(9).isEmpty() && output.getStackInSlot(19).getCount() == 1,
                "late filtered slot unreachable");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "service_fittings")
    public static void meteringRespectsBackpressure(GameTestHelper h) {
        var input = new net.neoforged.neoforge.items.ItemStackHandler(1);
        var output = new net.neoforged.neoforge.items.ItemStackHandler(1);
        input.setStackInSlot(0, new ItemStack(Items.APPLE, 2));
        int full = Math.min(output.getSlotLimit(0), new ItemStack(Items.APPLE).getMaxStackSize());
        output.setStackInSlot(0, new ItemStack(Items.APPLE, full));
        h.assertTrue(!ServiceTransfer.move(input, output, 0).moved() && input.getStackInSlot(0).getCount() == 2,
                "full output took input");
        output.extractItem(0, 1, false);
        h.assertTrue(ServiceTransfer.move(input, output, 1).moved() && input.getStackInSlot(0).getCount() == 1
                && output.getStackInSlot(0).getCount() == full, "meter did not conserve stacks");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "service_fittings")
    public static void oritechKeepsNativeSlots(GameTestHelper h) {
        if (!ModList.get().isLoaded("create") || !ModList.get().isLoaded("oritech")) { h.succeed(); return; }
        var l = h.getLevel();
        var at = h.absolutePos(new BlockPos(1, 2, 2));
        l.setBlockAndUpdate(at, block("oritech:pulverizer_block").defaultBlockState());
        var be = l.getBlockEntity(at);
        try {
            var speed = be.getClass().getMethod("getSpeedMultiplier");
            var slots = be.getClass().getMethod("getConnectedAddons");
            var before = ((Number)speed.invoke(be)).doubleValue();
            var core = fit(h, at, Direction.EAST);
            l.setBlockAndUpdate(core.above(), block("create:encased_fan").defaultBlockState());
            var after = ((Number)speed.invoke(be)).doubleValue();
            h.assertTrue(Math.abs(after * 1.2 - before) < .0001 && ((java.util.List<?>)slots.invoke(be)).isEmpty(),
                    "service did not apply exactly once");
            var other = core.east(2);
            l.setBlockAndUpdate(other, block("oritech:pulverizer_block").defaultBlockState());
            var second = l.getBlockEntity(other);
            var baseline = ((Number)speed.invoke(second)).doubleValue();
            l.setBlockAndUpdate(core.east(), smartFacing(Direction.EAST));
            l.setBlockAndUpdate(core, block("exile_core:cobalt_machine_core").defaultBlockState());
            h.assertTrue(Math.abs(((Number)speed.invoke(be)).doubleValue() * 1.4 - before) < .0001
                    && Math.abs(((Number)speed.invoke(second)).doubleValue() * 1.4 - baseline) < .0001,
                    "both arms share the same cobalt fan");
            l.removeBlock(core.east(), false);
            h.assertTrue(Math.abs(((Number)speed.invoke(second)).doubleValue() - baseline) < .0001
                    && Math.abs(((Number)speed.invoke(be)).doubleValue() * 1.4 - before) < .0001,
                    "removing one eye must leave the other arm working");
            l.removeBlock(core, false);
            h.assertTrue(Math.abs(((Number)speed.invoke(be)).doubleValue() - before) < .0001, "lingering service");
            h.succeed();
        } catch (ReflectiveOperationException e) { h.fail(e.toString()); }
    }
}
