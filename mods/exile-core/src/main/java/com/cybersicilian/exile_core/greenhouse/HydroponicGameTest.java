package com.cybersicilian.exile_core.greenhouse;

import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * The hydroponic trays' done criteria (#2348): trays fitted into the beds of a formed 5x5 greenhouse, with a Create
 * tank of water and a barrel of the reclaimer's fertiliser beside them, hold a wheat with no soil; an unfed tray holds
 * it back; the loop feeds nothing unless the house is sealed in vacuum; fed (the seal check passed in as true, since
 * the test level has air: the check itself is the grow room's), the tray takes water and a fertiliser for its doses
 * and the wheat grows on it, spending a dose; breaking the tray takes the wheat with it, and breaking the glass
 * unforms the house. Without the greenhouse, a forming hammer, Create's tank or a fertiliser in the tag, the test
 * passes as skipped.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class HydroponicGameTest {
    private static final ResourceLocation HOUSE = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "greenhouse_5x5");

    private HydroponicGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "hydroponic", timeoutTicks = 100)
    public static void traysGrowWithoutSoilInASealedHouse(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Optional<MultiblockPattern> pattern = MultiblockTable.INSTANCE.get(HOUSE).map(d -> d.pattern());
        Optional<ItemStack> hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value()));
        Optional<Item> fertiliser = BuiltInRegistries.ITEM.getTag(HydroponicTrays.NUTRIENTS).flatMap(set -> set.stream().findFirst()).map(i -> i.value());
        Optional<Block> tank = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath("create", "fluid_tank"));
        boolean present = pattern.isPresent() && pattern.get().keys().values().stream()
                .allMatch(ms -> ms.isEmpty() || isOpen(ms) || block(ms).isPresent());
        if (!present || hammer.isEmpty() || fertiliser.isEmpty() || tank.isEmpty()) {
            ExileCore.LOGGER.warn("Hydroponic GameTest skipped: {}, a hammer, Create's tank or a fertiliser missing", HOUSE);
            h.succeed();
            return;
        }
        MultiblockPattern p = pattern.get();
        MultiblockPattern.Bounds b = p.bounds(0);
        BlockPos controller = h.absolutePos(new BlockPos(1 - b.minX(), 1 - b.minY(), 1 - b.minZ()));
        try {
            build(level, p, controller);
            int floor = p.cells(0).stream().filter(c -> isOpen(p.keys().get(c.key()))).mapToInt(MultiblockPattern.Cell::dy).min().orElse(0);
            List<BlockPos> beds = p.cells(0).stream().filter(c -> isOpen(p.keys().get(c.key())) && c.dy() == floor)
                    .map(c -> controller.offset(c.dx(), c.dy(), c.dz())).toList();
            BlockPos trayAt = beds.get(0), tankAt = beds.get(1), barrelAt = beds.get(2);
            level.setBlockAndUpdate(trayAt, HydroponicTrays.TRAY.get().defaultBlockState());
            level.setBlockAndUpdate(tankAt, tank.get().defaultBlockState());
            level.setBlockAndUpdate(barrelAt, Blocks.BARREL.defaultBlockState());
            BlockPos crop = trayAt.above();
            BlockState wheat = Blocks.WHEAT.defaultBlockState();
            h.assertTrue(wheat.canSurvive(level, crop), "a crop stands on a tray with no soil");
            level.setBlockAndUpdate(crop, wheat);

            BlockPos glass = controller.offset(0, 1, 0);   // the pane above the stove
            Player player = h.makeMockPlayer(GameType.SURVIVAL);
            h.assertTrue(FormService.strike(level, glass, player, hammer.get()) == FormService.Outcome.FORMED, "the greenhouse didn't form");
            if (!(level.getBlockEntity(controller) instanceof FormedMasterBlockEntity master)) throw new AssertionError("no master at the stove");

            IFluidHandler water = level.getCapability(Capabilities.FluidHandler.BLOCK, tankAt, null);
            IItemHandler barrel = level.getCapability(Capabilities.ItemHandler.BLOCK, barrelAt, null);
            h.assertTrue(water != null && water.fill(new FluidStack(Fluids.WATER, 4000), IFluidHandler.FluidAction.EXECUTE) > 0, "the tank takes water");
            h.assertTrue(barrel != null && ItemHandlerHelper.insertItemStacked(barrel, new ItemStack(fertiliser.get(), 2), false).isEmpty(), "fertiliser goes in");

            for (int i = 0; i < 300; i++) level.getBlockState(crop).randomTick(level, crop, level.random);
            h.assertTrue(level.getBlockState(crop).getValue(CropBlock.AGE) == 0, "an unfed tray holds the wheat back");

            List<BlockPos> trays = HydroponicLoop.trays(master, level);
            h.assertTrue(trays.size() == 1, "the loop finds the tray in the beds");
            h.assertTrue(HydroponicLoop.feed(master, level, trays, false) == 0, "no feed unless sealed in vacuum");
            h.assertTrue(HydroponicLoop.feed(master, level, trays, true) == 1, "sealed in vacuum, the loop feeds the tray");
            h.assertTrue(level.getBlockState(trayAt).getValue(HydroponicTrayBlock.NUTRIENT) == HydroponicLoop.DOSES, "four doses");
            h.assertTrue(water.getFluidInTank(0).getAmount() == 4000 - HydroponicLoop.WATER_PER_FEED, "the feed drew its water");

            for (int i = 0; i < 2000 && level.getBlockState(crop).getValue(CropBlock.AGE) == 0; i++)
                level.getBlockState(crop).randomTick(level, crop, level.random);
            h.assertTrue(level.getBlockState(crop).getValue(CropBlock.AGE) > 0, "the fed wheat grows with no soil");
            h.assertTrue(level.getBlockState(trayAt).getValue(HydroponicTrayBlock.NUTRIENT) < HydroponicLoop.DOSES, "growing spent a dose");

            level.destroyBlock(trayAt, true);
            h.assertFalse(level.getBlockState(crop).is(Blocks.WHEAT), "taking the tray out takes the wheat with it");
            level.destroyBlock(glass, true);
            h.assertFalse(level.getBlockState(controller).is(FormRegistry.MASTER.get()), "breaking the glass unforms the house");
            h.succeed();
        } finally {
            for (BlockPos q : BlockPos.betweenClosed(controller.offset(b.minX() - 1, b.minY(), b.minZ() - 1),
                    controller.offset(b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1))) level.removeBlock(q, false);
            h.killAllEntitiesOfClass(ItemEntity.class);
        }
    }

    private static boolean isOpen(List<BlockMatcher> ms) {
        for (BlockMatcher m : ms) if (m.kind() == BlockMatcher.Kind.AIR || m.kind() == BlockMatcher.Kind.ANY) return true;
        return false;
    }

    private static Optional<Block> block(List<BlockMatcher> ms) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(ms.get(0).value()));
    }

    private static void build(ServerLevel level, MultiblockPattern pattern, BlockPos controller) {
        level.setBlockAndUpdate(controller, state(pattern.keys().get(pattern.controller())));
        for (MultiblockPattern.Cell c : pattern.cells(0))
            level.setBlockAndUpdate(controller.offset(c.dx(), c.dy(), c.dz()), state(pattern.keys().get(c.key())));
    }

    private static BlockState state(List<BlockMatcher> ms) {
        if (isOpen(ms)) return Blocks.AIR.defaultBlockState();
        return block(ms).orElse(Blocks.AIR).defaultBlockState();
    }
}
