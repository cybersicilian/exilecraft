package com.cybersicilian.exile_core.compat.belt;

import com.cybersicilian.exile.rules.BlockGrid;
import com.cybersicilian.exile.rules.belt.BeltBody;
import com.cybersicilian.exile_core.world.LevelBlockGrid;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormGameTest;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedItemFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import com.cybersicilian.exile_core.multiblock.form.KeptUse;
import com.cybersicilian.exile_core.multiblock.form.StockMachine;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.simibubi.create.content.kinetics.belt.BeltBlock;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltHelper;
import com.simibubi.create.content.kinetics.belt.item.BeltConnectorItem;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.content.logistics.funnel.FunnelBlockEntity;
import com.simibubi.create.content.logistics.tunnel.BeltTunnelBlock;
import com.simibubi.create.foundation.blockEntity.behaviour.inventory.InvManipulationBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Belt bodies (#2392) on a real Create belt five long: it starts kelp, and a stack offered to it is taken one item at a
 * time; fitted steel mesh on every segment, it takes the whole stack and saves its body; fitted sealed, its segment
 * is a wall to the room scanner where a kelp belt's open shape is not. The speed cap is the rule's
 * ({@code BeltBodyTest}); the wrench-and-lacing use is play-checked. Registered by {@code CreateCompat}.
 */
@PrefixGameTestTemplate(false)
public final class BeltBodyGameTest {
    private BeltBodyGameTest() {}

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "belt_bodies", timeoutTicks = 60)
    public static void bodiesFitInPlaceAndHoldTheirCargoRules(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos start = h.absolutePos(new BlockPos(1, 1, 2)), end = start.east(4);
        try {
            BeltConnectorItem.createBelts(level, start, end);
            // createBelts only lays the blocks; the controller, length and index come from the belt's first tick
            // (BeltBlock.initBelt), and until then a segment has no item handler (#2922). Join it now.
            BeltBlock.initBelt(level, start);
            BeltBlockEntity seg = BeltHelper.getSegmentBE(level, start.east(2));
            if (seg == null) throw new AssertionError("no belt was made");
            h.assertTrue(BeltBodies.of(seg) == BeltBody.KELP, "a new belt is kelp");

            IItemHandler slot = level.getCapability(Capabilities.ItemHandler.BLOCK, start.east(2), Direction.UP);
            h.assertTrue(slot != null, "the belt takes items");
            ItemStack left = slot.insertItem(0, new ItemStack(Items.COBBLESTONE, 16), true);
            h.assertTrue(left.getCount() == 15, "kelp takes one item of a stack (left " + left.getCount() + ")");

            h.assertTrue(BeltBodies.fit(seg, BeltBody.STEEL_MESH) == 5, "steel mesh is fitted to all five segments");
            h.assertTrue(BeltBodies.of(BeltHelper.getSegmentBE(level, end)) == BeltBody.STEEL_MESH, "the far end is steel mesh too");
            h.assertTrue(slot.insertItem(0, new ItemStack(Items.COBBLESTONE, 16), true).isEmpty(), "steel mesh takes the whole stack");
            CompoundTag saved = seg.saveWithoutMetadata(level.registryAccess());
            h.assertTrue("steel_mesh".equals(saved.getString("ExileBeltBody")), "the body is saved with the belt");

            BlockPos mid = start.east(2);
            boolean fullShape = level.getBlockState(mid).isCollisionShapeFullBlock(level, mid);
            BeltBodies.fit(seg, BeltBody.KELP);
            if (!fullShape) h.assertTrue(new LevelBlockGrid(level).kind(mid.getX(), mid.getY(), mid.getZ()) != BlockGrid.Kind.WALL, "a kelp belt is an opening");
            BeltBodies.fit(seg, BeltBody.SEALED);
            h.assertTrue(new LevelBlockGrid(level).kind(mid.getX(), mid.getY(), mid.getZ()) == BlockGrid.Kind.WALL, "a sealed belt is a wall to the room scanner");
            h.succeed();
        } finally {
            for (BlockPos p : BlockPos.betweenClosed(start, end)) level.removeBlock(p, false);
        }
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "belt_bodies")
    public static void fixedMachineTransfers(GameTestHelper h) {
        var level = h.getLevel();
        var id = ResourceLocation.parse("exile_core:gravel_riddle");
        var frame = FormGameTest.build(h, id, FormGameTest.hammer());
        var feed = h.absolutePos(frame.controller());
        var start = feed.north(5);
        var tunnel = start.south(2).above();
        var funnel = feed.below().south();
        try {
            h.assertTrue(FormGameTest.strike(h, frame) == FormService.Outcome.FORMED, "Sifter did not form");
            var master = FormedParts.loadedMaster(level, feed).orElseThrow();
            var ports = ((StockMachine) FormBehaviours.of(id).orElseThrow()).ports(master);
            var inlet = level.getCapability(Capabilities.ItemHandler.BLOCK, feed, Direction.NORTH);
            var block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:andesite_funnel"));
            level.setBlockAndUpdate(feed.north(), block.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.NORTH));
            var entry = (FunnelBlockEntity) level.getBlockEntity(feed.north());
            var delivery = entry.getBehaviour(InvManipulationBehaviour.TYPE);
            delivery.findNewCapability();
            h.assertTrue(inlet != null && delivery.insert(new ItemStack(Items.GRAVEL, 63)).isEmpty()
                    && inlet.getStackInSlot(0).getCount() == 63, "funnel and belt disagree on the inlet");
            level.removeBlock(feed.north(), false);
            BeltConnectorItem.createBelts(level, start, feed.north());
            BeltBlock.initBelt(level, start);
            var middle = tunnel.below();
            level.setBlockAndUpdate(middle, level.getBlockState(middle).setValue(BeltBlock.CASING, true));
            var cover = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:andesite_tunnel"));
            level.setBlockAndUpdate(tunnel, cover.defaultBlockState().setValue(BeltTunnelBlock.HORIZONTAL_AXIS, Direction.Axis.Z));
            h.assertTrue(level.getBlockState(tunnel).is(cover), "missing tunnel");
            var belt = BeltHelper.getSegmentBE(level, start);
            h.assertTrue(belt != null, "missing belt controller");
            belt.setSpeed(64);
            h.assertTrue(belt.getMovementFacing() == Direction.SOUTH, "belt faces away from the Sifter");
            var cargo = new TransportedItemStack(new ItemStack(Items.GRAVEL, 3));
            cargo.beltPosition = .5f;
            belt.getInventory().addItem(cargo);
            for (int i = 0; i < 64; i++) belt.getInventory().tick();
            h.assertTrue(inlet.getStackInSlot(0).getCount() == 64 && cargo.stack.getCount() == 2
                    && belt.getInventory().getTransportedItems().contains(cargo), "partial delivery lost or duplicated cargo");
            var stock = ports.read().get();
            stock.use(3);
            stock.lay(new ItemStack(Items.FLINT));
            ports.save().accept(stock);
            belt.getInventory().tick();
            h.assertTrue(inlet.getStackInSlot(0).getCount() == 63 && belt.getInventory().getTransportedItems().isEmpty(),
                    "blocked belt did not resume when space opened");

            level.setBlockAndUpdate(funnel, block.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.SOUTH));
            var outlet = (FunnelBlockEntity) level.getBlockEntity(funnel);
            var inventory = outlet.getBehaviour(InvManipulationBehaviour.TYPE);
            inventory.findNewCapability();
            h.assertTrue(inventory.extract().is(Items.FLINT) && inventory.extract().isEmpty(), "funnel lost or repeated output");
            h.assertTrue(inlet.extractItem(0, 1, false).isEmpty(), "raw gravel escaped");
        } finally {
            level.removeBlock(funnel, false);
            level.removeBlock(tunnel, false);
            for (var pos : BlockPos.betweenClosed(start, feed.north())) level.removeBlock(pos, false);
            FormGameTest.clear(h, frame);
        }
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "belt_bodies")
    public static void fixedOutputFeedsBeltWithoutFunnel(GameTestHelper h) {
        var level = h.getLevel();
        var id = ResourceLocation.parse("exile_core:gravel_riddle");
        var frame = FormGameTest.build(h, id, FormGameTest.hammer());
        var feed = h.absolutePos(frame.controller());
        var start = feed.below().south();
        var end = start.south(4);
        try {
            h.assertTrue(FormGameTest.strike(h, frame) == FormService.Outcome.FORMED, "Sifter did not form");
            var master = FormedParts.loadedMaster(level, feed).orElseThrow();
            var ports = ((StockMachine) FormBehaviours.of(id).orElseThrow()).ports(master);
            var stock = ports.read().get();
            stock.lay(new ItemStack(Items.FLINT, 2));
            ports.save().accept(stock);
            h.assertTrue(FormedItemFaces.fixedOutput(level, feed, Direction.SOUTH) == null, "feed exposed as output");
            BeltConnectorItem.createBelts(level, start, end);
            BeltBlock.initBelt(level, start);
            var belt = BeltHelper.getSegmentBE(level, start);
            h.assertTrue(belt != null, "missing belt controller");
            FixedMachineOutputs.transfer(level, belt);
            h.assertTrue(ports.read().get().made() == 2, "stopped belt drew stock");
            belt.setSpeed(64);
            MachineSettings.set(master, MachineSettings.EJECT, 1);
            FixedMachineOutputs.transfer(level, belt);
            h.assertTrue(ports.read().get().made() == 2, "closed eject drew stock");
            MachineSettings.set(master, MachineSettings.EJECT, 0);
            MachineSettings.set(master, MachineSettings.RUN, 1);
            FixedMachineOutputs.transfer(level, belt);
            h.assertTrue(ports.read().get().made() == 2, "held machine released stock");
            MachineSettings.set(master, MachineSettings.RUN, 0);
            FixedMachineOutputs.transfer(level, belt);
            belt.getInventory().tick();
            var items = belt.getInventory().getTransportedItems();
            h.assertTrue(items.size() == 1 && items.getFirst().stack.is(Items.FLINT)
                    && items.getFirst().stack.getCount() == 1 && ports.read().get().made() == 1,
                    "direct delivery lost or duplicated a product");
            FixedMachineOutputs.transfer(level, belt);
            h.assertTrue(ports.read().get().made() == 1, "occupied belt drew stock");
            for (int i = 0; i < 12; i++) belt.getInventory().tick();
            FixedMachineOutputs.transfer(level, belt);
            belt.getInventory().tick();
            h.assertTrue(ports.read().get().made() == 0 && items.size() == 2, "delivery did not resume");
        } finally {
            for (var pos : BlockPos.betweenClosed(start, end)) level.removeBlock(pos, false);
            FormGameTest.clear(h, frame);
        }
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "belt_bodies")
    public static void retainedKilnHatchUsesNativeAdmission(GameTestHelper h) {
        var level = h.getLevel();
        var frame = FormGameTest.build(h, ResourceLocation.parse("exile_core:kiln_3"), FormGameTest.hammer());
        try {
            h.assertTrue(FormGameTest.strike(h, frame) == FormService.Outcome.FORMED, "kiln did not form");
            var master = FormedParts.loadedMaster(level, h.absolutePos(frame.controller())).orElseThrow();
            var hatch = KeptUse.pos(master, "hatch").orElseThrow();
            h.assertTrue(FormedItemFaces.fixedInput(level, master.controllerPos(), Direction.SOUTH) == null,
                    "the kiln roof became an inlet");
            var inlet = FormedItemFaces.fixedInput(level, hatch, Direction.SOUTH);
            var sand = new ItemStack(Items.SAND, 2);
            h.assertTrue(inlet != null && inlet.insertItem(0, sand, true).isEmpty()
                    && inlet.getSlots() == 1 && inlet.insertItem(0, sand, false).isEmpty()
                    && inlet.getStackInSlot(1).getCount() == 2 && inlet.extractItem(1, 1, false).isEmpty(),
                    "kiln admission or unfired piece protection failed");
            var outlet = FormedItemFaces.fixedOutput(level, hatch, Direction.SOUTH);
            h.assertTrue(outlet != null && outlet.extractItem(1, 1, true).isEmpty(), "belt pulled unfired pieces");
            level.removeBlock(master.controllerPos(), false);
            h.assertTrue(FormedItemFaces.fixedInput(level, hatch, Direction.SOUTH) == null, "unformed hatch still routed");
        } finally {
            FormGameTest.clear(h, frame);
        }
        h.succeed();
    }
}
