package com.cybersicilian.exile_core.multiblock.factory;

import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.crafting.MetalFamily;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Link;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * The factory's steps (process registry: factory, #2571): the 7x7 shell built round the controller forms and opens a
 * room in the factory dimension; a port set in the wall pairs with a twin in the room's wall and passes items put in
 * through to a chest by the twin (#2147), and turning its role turns the twin's; going in through the doorway stands you in the room.
 * The controller counts the room's chest as stored by it (RemoteStore); a controller carrying the plot's number set
 * inside the room stays shut and, broken, leaves the room to its building; a gap in the shell unforms the building, shuts
 * the room and unpairs its ports (#714). A shell with a gap stays shut.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FactoryGameTest {
    /** The port's cell from the controller, at rotation 0: the middle of the back wall, at the door's height. */
    private static final BlockPos PORT_OFFSET = new BlockPos(1, 1, -6);
    /** A plain wall cell from the controller, at rotation 0: the left wall, mid-depth. */
    private static final BlockPos SIDE_WALL = new BlockPos(-2, 1, -3);
    /** Where a second controller stands in the room, from its first air block: clear of the walls, ports and chests. */
    private static final BlockPos IN_ROOM = new BlockPos(12, 1, 20);

    private FactoryGameTest() {}

    private static Block shellBlock(char key) {
        return switch (key) {
            case 'F' -> Blocks.DEEPSLATE;
            case 'W' -> Blocks.TERRACOTTA;
            case 'R' -> MetalFamily.DECOR.get("steel_grate").get();
            case 'D' -> Blocks.AIR;
            default -> throw new IllegalArgumentException("Unexpected hall role " + key);
        };
    }

    /** Build the shell with a steel roof and an open doorway. */
    private static BlockPos shell(GameTestHelper h, MultiblockPattern pattern) {
        MultiblockPattern.Bounds b = pattern.bounds(0);
        BlockPos controller = new BlockPos(2 - b.minX(), 1 - b.minY(), 2 - b.minZ());
        for (MultiblockPattern.Cell c : pattern.cells(0)) {
            BlockPos at = controller.offset(c.dx(), c.dy(), c.dz());
            h.setBlock(at, shellBlock(c.key()));
        }
        return controller;
    }

    /** The same shell in a level at an absolute place (the room, which the test helper cannot reach). */
    private static void shellAt(ServerLevel level, BlockPos controller, MultiblockPattern pattern) {
        for (MultiblockPattern.Cell c : pattern.cells(0)) {
            Block b = shellBlock(c.key());
            level.setBlock(controller.offset(c.dx(), c.dy(), c.dz()), b.defaultBlockState(), Block.UPDATE_ALL);
        }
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
            // Iron ingots, not a block: the room's chest keeps the chest rule (StorageRules: an items-only container
            // refuses anything placeable), so cobblestone was turned away at the chest, not at the port.
            IItemHandler shellSide = outside.getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(port), null);
            if (shellSide == null) {
                h.fail("the shell's port offers no item handler");
                return;
            }
            ItemStack left = ItemHandlerHelper.insertItem(shellSide, new ItemStack(Items.IRON_INGOT, 4), false);
            if (!left.isEmpty() || held(factory, chests) != 4) {
                h.fail("four iron ingots put in at item_in should reach the room: " + left.getCount() + " refused, "
                        + held(factory, chests) + " in the room's chest");
                return;
            }
            // 2b: the controller presents the room's storage as its own (RemoteStore), so a stockpile read round the
            // building counts the room's chest: crafting from nearby, towns, a storage bus all reach it
            long reached = ExileServices.stockpiles().contents(outside, be.getBlockPos(), be.getBlockPos())
                    .getOrDefault(BuiltInRegistries.ITEM.getKey(Items.IRON_INGOT), 0L);
            if (reached != 4) {
                h.fail("a stockpile read at the controller should count the room's 4 iron ingots, not " + reached);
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
                h.assertTrue(shellSide.getSlots() == 0 && !shellSide.insertItem(0, new ItemStack(Items.IRON_INGOT), false).isEmpty(),
                        "a cached inlet stayed open after switching roles");
                h.assertTrue(be.machineHost().orElseThrow().ports().stream().anyMatch(connection ->
                        connection.at().equals(h.absolutePos(port)) && connection.link() == Link.ITEM_OUT), "panel still advertises the old port role");
                IItemHandler turned = outside.getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(port), null);
                if (turned == null) {
                    h.fail("the item_out port offers no item handler");
                    return;
                }
                ItemStack refused = ItemHandlerHelper.insertItem(turned, new ItemStack(Items.IRON_INGOT), false);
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
            // 5: a controller carrying this plot set inside the room stays shut, and broken leaves the room as it was
            String shut = insideItsOwnRoom(factory, pattern, plot, outside.dimension(), be.getBlockPos(), twin, h.absolutePos(port));
            if (shut != null) {
                h.fail(shut);
                return;
            }
            // 6: a gap in the shell unforms the building: the room shuts, the store goes and the ports are unpaired
            h.setBlock(controller.offset(SIDE_WALL), Blocks.AIR);
            be.recheck();
            if (be.isFormed() || plot.open() || be.remoteStore() != null
                    || !(factory.getBlockEntity(twin) instanceof FactoryPortBlockEntity inner)
                    || inner.linkedTo(outside.dimension(), h.absolutePos(port))) {
                h.fail("a gap should unform the building, shut its room and unpair its port: formed " + be.isFormed()
                        + ", room open " + plot.open() + ", store " + (be.remoteStore() != null) + ", twin " + factory.getBlockState(twin));
                return;
            }
            h.succeed();
        } finally {
            MockPlayers.leave(p);
            for (BlockPos c : chests) {   // emptied first, so the room's floor gets no ingots
                if (factory.getBlockEntity(c) instanceof Container box) box.clearContent();
                factory.setBlock(c, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
            clear(h, controller, pattern);
        }
    }

    /**
     * Sets a second controller carrying the plot's number (what the controller's item carries) in a shell built inside
     * the room. It stands inside its own room, so it stays shut: no store, the room still anchored to its building and
     * open. Broken again, it must not shut that room or cut its port pair. Returns a failure, or null.
     */
    @Nullable
    private static String insideItsOwnRoom(ServerLevel factory, MultiblockPattern pattern, FactoryPlots.Plot plot,
                                           ResourceKey<Level> outsideDim, BlockPos building, BlockPos twin, BlockPos shellPort) {
        BlockPos at = plot.interiorMin().offset(IN_ROOM);
        factory.setBlock(at, FactoryRegistry.CONTROLLER.get().defaultBlockState(), Block.UPDATE_ALL);
        try {
            if (!(factory.getBlockEntity(at) instanceof FactoryControllerBlockEntity inner)) return "no controller block entity in the room";
            CompoundTag carried = new CompoundTag();
            carried.putInt("plot", plot.number);
            inner.loadWithComponents(carried, factory.registryAccess());
            shellAt(factory, at, pattern);
            inner.recheck();
            if (inner.plotNumber() != plot.number || inner.remoteStore() != null || !plot.open()
                    || !building.equals(plot.anchor()) || !outsideDim.equals(plot.anchorDim())) {
                return "a controller inside its own room should stay shut: plot " + inner.plotNumber() + ", store "
                        + (inner.remoteStore() != null) + ", room open " + plot.open() + ", anchored at " + plot.anchor();
            }
            factory.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);   // broken
            if (!plot.open() || !(factory.getBlockEntity(twin) instanceof FactoryPortBlockEntity port)
                    || !port.linkedTo(outsideDim, shellPort)) {
                return "breaking the shut controller in the room should leave its building's room open and paired: open " + plot.open();
            }
            return null;
        } finally {
            factory.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            for (MultiblockPattern.Cell c : pattern.cells(0)) {
                factory.setBlock(at.offset(c.dx(), c.dy(), c.dz()), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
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
