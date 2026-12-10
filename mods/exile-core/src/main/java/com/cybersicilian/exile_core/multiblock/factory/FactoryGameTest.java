package com.cybersicilian.exile_core.multiblock.factory;

import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The factory's steps (process registry: factory, #2571): the 7x7 shell built round the controller forms and opens a
 * room in the factory dimension; a port set in the wall pairs with a twin in the room's wall and passes items put in
 * through to a chest by the twin (#2147), and turning its role turns the twin's; going in through the doorway stands you in the room. A shell with a gap stays shut.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FactoryGameTest {
    /** The port's cell from the controller, at rotation 0: the middle of the back wall, at the door's height. */
    private static final BlockPos PORT_OFFSET = new BlockPos(1, 1, -6);

    private FactoryGameTest() {}

    /** The shell built at rotation 0 in stone bricks, the doorway left open; returns the controller's place. */
    private static BlockPos shell(GameTestHelper h, MultiblockPattern pattern) {
        MultiblockPattern.Bounds b = pattern.bounds(0);
        BlockPos controller = new BlockPos(2 - b.minX(), 1 - b.minY(), 2 - b.minZ());
        for (MultiblockPattern.Cell c : pattern.cells(0)) {
            BlockPos at = controller.offset(c.dx(), c.dy(), c.dz());
            h.setBlock(at, c.key() == 'D' ? Blocks.AIR : Blocks.STONE_BRICKS);
        }
        return controller;
    }

    private static void clear(GameTestHelper h, BlockPos controller, MultiblockPattern pattern) {
        h.setBlock(controller, Blocks.AIR);   // the controller first: the building unforms and its doorway shuts
        for (MultiblockPattern.Cell c : pattern.cells(0)) h.setBlock(controller.offset(c.dx(), c.dy(), c.dz()), Blocks.AIR);
    }

    private static Optional<MultiblockPattern> pattern(GameTestHelper h) {
        Optional<MultiblockPattern> p = MultiblockTable.INSTANCE.get(FactoryControllerBlockEntity.DEFINITION).map(d -> d.pattern());
        if (p.isEmpty()) h.fail("no factory_hall multiblock definition");
        return p;
    }

    @GameTest(template = "empty", batch = "exile_factory", timeoutTicks = 200)
    public static void aBuiltShellOpensARoomWithItsPorts(GameTestHelper h) {
        Optional<MultiblockPattern> found = pattern(h);
        if (found.isEmpty()) return;
        MultiblockPattern pattern = found.get();
        ServerLevel outside = h.getLevel();
        ServerLevel factory = outside.getServer().getLevel(FactoryRegistry.FACTORY_DIM);
        if (factory == null) {
            // A GameTest server builds only the flat preset's three dimensions, never a data pack's, so the factory's
            // own level is missing here (#2917): this runs in a real world (runServer or the pack) only.
            ExileCore.LOGGER.warn("FactoryGameTest: no {} level in this run; skipped", FactoryRegistry.FACTORY_DIM.location());
            h.succeed();
            return;
        }
        // 1: the shell round the controller, and 2: a port set in its back wall
        BlockPos controller = shell(h, pattern);
        BlockPos port = controller.offset(PORT_OFFSET);
        h.setBlock(port, FactoryRegistry.PORT.get());
        h.setBlock(controller, FactoryRegistry.CONTROLLER.get());
        ServerPlayer p = MockPlayers.join(h, "factor");
        List<BlockPos> chests = new ArrayList<>();
        try {
            if (!(h.getBlockEntity(controller) instanceof FactoryControllerBlockEntity be)) {
                h.fail("no factory controller block entity");
                return;
            }
            be.recheck();
            if (!be.isFormed() || be.plotNumber() < 0 || be.addonCount("port") != 1) {
                h.fail("the shell should form with one port: formed " + be.isFormed() + ", plot " + be.plotNumber()
                        + ", ports " + be.addonCount("port"));
                return;
            }
            FactoryPlots.Plot plot = FactoryPlots.get(outside.getServer()).plot(be.plotNumber()).orElse(null);
            if (plot == null || !plot.open() || plot.ports.size() != 1) {
                h.fail("the room should stand open with the port's twin in its wall: " + (plot == null ? "no plot" : plot.ports));
                return;
            }
            BlockPos twin = plot.ports.iterator().next();
            // 2: an item put into the shell's item-in port lands in a chest beside its twin in the room. The twin
            // passes to its room side only; chests stand on each open side so the test needn't know which that is.
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos n = twin.relative(d);
                if (factory.getBlockState(n).isAir()) {
                    factory.setBlock(n, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
                    chests.add(n);
                }
            }
            IItemHandler shellSide = outside.getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(port), null);
            if (shellSide == null) {
                h.fail("the shell's port offers no item handler");
                return;
            }
            ItemStack left = ItemHandlerHelper.insertItem(shellSide, new ItemStack(Items.COBBLESTONE, 4), false);
            if (!left.isEmpty() || held(factory, chests) != 4) {
                h.fail("four cobblestone put in at item_in should reach the room: " + left.getCount() + " refused, "
                        + held(factory, chests) + " in the room's chest");
                return;
            }
            // 3: the wrench turns the port's role, and its twin follows
            if (!(h.getBlockEntity(port) instanceof FactoryPortBlockEntity shellPort)) {
                h.fail("no port block entity in the shell");
                return;
            }
            FactoryPortBlock.Role next = h.getBlockState(port).getValue(FactoryPortBlock.ROLE).next();
            shellPort.setRole(next);
            if (h.getBlockState(port).getValue(FactoryPortBlock.ROLE) != next
                    || factory.getBlockState(twin).getValue(FactoryPortBlock.ROLE) != next) {
                h.fail("the twin in the room should turn to " + next + " with the shell's port: " + factory.getBlockState(twin));
                return;
            }
            // turned to item_out, the shell's port refuses what is put in and gives out what the room holds
            if (next == FactoryPortBlock.Role.ITEM_OUT) {
                IItemHandler turned = outside.getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(port), null);
                if (turned == null) {
                    h.fail("the item_out port offers no item handler");
                    return;
                }
                ItemStack refused = ItemHandlerHelper.insertItem(turned, new ItemStack(Items.COBBLESTONE), false);
                int got = 0;
                for (int i = 0; i < turned.getSlots(); i++) got += turned.extractItem(i, 64, false).getCount();
                if (refused.getCount() != 1 || got != 4) {
                    h.fail("item_out should refuse a put and give out the room's 4: refused " + refused.getCount() + ", gave " + got);
                    return;
                }
            }
            // 4: in through the doorway (what the controller does without a portal mod) stands you in the room
            FactoryDoorway.enter(p, factory, plot);
            if (!p.level().dimension().equals(FactoryRegistry.FACTORY_DIM) || !plot.contains(p.blockPosition())) {
                h.fail("going in should stand the player in the room, not at " + p.level().dimension().location() + " " + p.blockPosition());
                return;
            }
            h.succeed();
        } finally {
            MockPlayers.leave(p);
            for (BlockPos c : chests) {   // emptied first, so the room's floor gets no cobblestone
                if (factory.getBlockEntity(c) instanceof Container box) box.clearContent();
                factory.setBlock(c, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
            clear(h, controller, pattern);
        }
    }

    /** How many items the chests in the room hold together. */
    private static int held(ServerLevel factory, List<BlockPos> chests) {
        int n = 0;
        for (BlockPos c : chests) {
            if (!(factory.getBlockEntity(c) instanceof Container box)) continue;
            for (int i = 0; i < box.getContainerSize(); i++) n += box.getItem(i).getCount();
        }
        return n;
    }

    @GameTest(template = "empty", batch = "exile_factory_gap")
    public static void aShellWithAGapStaysShut(GameTestHelper h) {
        Optional<MultiblockPattern> found = pattern(h);
        if (found.isEmpty()) return;
        MultiblockPattern pattern = found.get();
        BlockPos controller = shell(h, pattern);
        h.setBlock(controller.offset(PORT_OFFSET), Blocks.AIR);   // a hole in the back wall
        h.setBlock(controller, FactoryRegistry.CONTROLLER.get());
        try {
            if (!(h.getBlockEntity(controller) instanceof FactoryControllerBlockEntity be)) {
                h.fail("no factory controller block entity");
                return;
            }
            be.recheck();
            if (be.isFormed() || be.plotNumber() >= 0) {
                h.fail("a shell with a hole formed");
                return;
            }
            h.succeed();
        } finally {
            clear(h, controller, pattern);
        }
    }
}
