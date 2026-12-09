package rearth.oritech.neoforge.test;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import rearth.oritech.Oritech;
import rearth.oritech.block.entity.MachineCoreEntity;
import rearth.oritech.block.entity.processing.PoweredFurnaceBlockEntity;
import rearth.oritech.init.BlockContent;
import rearth.oritech.util.Geometry;
import rearth.oritech.util.PortRole;

import static rearth.oritech.block.base.block.MultiblockMachine.ASSEMBLED;

/**
 * Port cores (pack change 7, #449): a machine core passes only its role. An item-out port gives the machine's output
 * and takes nothing in; an item-in port takes only what the machine can use and gives nothing out; a plain core offers
 * no item face at all. The powered furnace is the machine: slot 0 its input, slot 1 its output.
 * Run: {@code ./gradlew :neoforge:runGameTestServer} (through tools/game-slot).
 */
@GameTestHolder(Oritech.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PortRoleGameTest {
    private static final BlockPos FURNACE = new BlockPos(2, 2, 2);
    private static final int INPUT = 0;
    private static final int OUTPUT = 1;

    private PortRoleGameTest() {}

    /** A powered furnace assembled on its one core, the core set to {@code role}; returns the core's position. */
    private static BlockPos furnace(GameTestHelper h, PortRole role) {
        h.setBlock(FURNACE, BlockContent.POWERED_FURNACE_BLOCK);
        var be = (PoweredFurnaceBlockEntity) h.getBlockEntity(FURNACE);
        var core = FURNACE.offset(Geometry.rotatePosition(be.getCorePositions().get(0), be.getFacingForMultiblock()));
        h.setBlock(core, BlockContent.MACHINE_CORE_1);
        if (!be.initMultiblock(h.getBlockState(FURNACE)) || !h.getBlockState(FURNACE).getValue(ASSEMBLED))
            h.fail("the powered furnace would not assemble on its core");
        ((MachineCoreEntity) h.getBlockEntity(core)).setPortRole(role);
        be.inventory.setStackInSlot(INPUT, new ItemStack(Items.RAW_IRON, 4));
        be.inventory.setStackInSlot(OUTPUT, new ItemStack(Items.IRON_INGOT, 4));
        return core;
    }

    /** The item face a pipe or belt finds on the core, from above. */
    private static IItemHandler face(GameTestHelper h, BlockPos core) {
        return h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(core), Direction.UP);
    }

    @GameTest(template = "laser_room")
    public static void anItemOutPortGivesOnlyTheOutput(GameTestHelper h) {
        var port = face(h, furnace(h, PortRole.ITEM_OUT));
        if (port == null) h.fail("a pipe finds no item face on an item-out port");
        h.assertTrue(port.extractItem(OUTPUT, 4, true).is(Items.IRON_INGOT), "the item-out port gives the furnace's ingots");
        h.assertTrue(port.extractItem(INPUT, 4, true).isEmpty(), "the item-out port gave the furnace's unsmelted input");
        for (int slot = 0; slot < port.getSlots(); slot++)
            h.assertValueEqual(port.insertItem(slot, new ItemStack(Items.RAW_IRON, 1), true).getCount(), 1,
              "raw iron an item-out port took in at slot " + slot);
        h.succeed();
    }

    @GameTest(template = "laser_room")
    public static void anItemInPortTakesOnlyWhatTheMachineCanUse(GameTestHelper h) {
        var port = face(h, furnace(h, PortRole.ITEM_IN));
        if (port == null) h.fail("a pipe finds no item face on an item-in port");
        h.assertTrue(port.insertItem(INPUT, new ItemStack(Items.RAW_IRON, 1), true).isEmpty(), "the item-in port refused raw iron");
        h.assertValueEqual(port.insertItem(INPUT, new ItemStack(Items.FEATHER, 1), true).getCount(), 1,
          "feathers (nothing the furnace smelts) an item-in port took in");
        h.assertTrue(port.extractItem(OUTPUT, 4, true).isEmpty(), "the item-in port gave out the furnace's ingots");
        h.succeed();
    }

    @GameTest(template = "laser_room")
    public static void aPlainCoreOffersNoItemFace(GameTestHelper h) {
        h.assertTrue(face(h, furnace(h, PortRole.NONE)) == null, "a pipe found an item face on a plain core");
        h.succeed();
    }
}
