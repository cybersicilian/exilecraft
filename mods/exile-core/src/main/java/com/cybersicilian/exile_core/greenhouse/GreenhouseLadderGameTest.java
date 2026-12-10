package com.cybersicilian.exile_core.greenhouse;

import com.cybersicilian.exile.rules.GrowRoom;
import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.world.GrowRooms;
import java.util.EnumSet;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The greenhouse ladder through a real strike (#2381): the 5x5 house, an iron door in its doorway, forms when a pane is
 * struck with a forming hammer; the cistern wets dry farmland in the beds and spends a level of its cauldron; the
 * house fails LIT until a lit grow light stands in its beds (Act 6); it is SEALED with door and vent shut and not with
 * the vent open, and FILTERED with an encased fan in the beds (Act 7, when Create is loaded); breaking a pane unforms
 * it and the crops stay. Ticks are run directly, as the clock is the master's. Without the definition or a forming
 * hammer the test passes as skipped.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class GreenhouseLadderGameTest {
    private static final ResourceLocation HOUSE = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "greenhouse_5x5");
    private static final ResourceLocation FAN = ResourceLocation.fromNamespaceAndPath("create", "encased_fan");

    private GreenhouseLadderGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "greenhouse", timeoutTicks = 100)
    public static void aStruckGreenhouseWatersLightsAndSeals(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Optional<MultiblockPattern> pattern = MultiblockTable.INSTANCE.get(HOUSE).map(d -> d.pattern());
        Optional<ItemStack> hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value()));
        if (pattern.isEmpty() || hammer.isEmpty()) {
            ExileCore.LOGGER.warn("Greenhouse ladder GameTest skipped: {} or a forming hammer missing", HOUSE);
            h.succeed();
            return;
        }
        MultiblockPattern p = pattern.get();
        MultiblockPattern.Bounds b = p.bounds(0);
        BlockPos controller = h.absolutePos(new BlockPos(1 - b.minX(), 1 - b.minY(), 1 - b.minZ()));
        try {
            build(level, p, controller);
            List<MultiblockPattern.Cell> open = p.cells(0).stream().filter(c -> isOpen(p.keys().get(c.key()))).toList();
            int floor = open.stream().mapToInt(MultiblockPattern.Cell::dy).min().orElse(0);
            int top = open.stream().mapToInt(MultiblockPattern.Cell::dy).max().orElse(0);
            List<MultiblockPattern.Cell> interior = open.stream().filter(c -> p.keys().get(c.key()).get(0).kind() == BlockMatcher.Kind.ANY).toList();
            List<BlockPos> beds = interior.stream().filter(c -> c.dy() == floor).map(c -> controller.offset(c.dx(), c.dy(), c.dz())).toList();
            List<BlockPos> doorway = open.stream().filter(c -> p.keys().get(c.key()).size() > 1)
                    .map(c -> controller.offset(c.dx(), c.dy(), c.dz())).sorted((x, y) -> Integer.compare(x.getY(), y.getY())).toList();
            h.assertTrue(doorway.size() == 2, "the doorway is two cells high");
            level.setBlock(doorway.get(0), Blocks.IRON_DOOR.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(doorway.get(1), Blocks.IRON_DOOR.defaultBlockState().setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER), Block.UPDATE_CLIENTS);

            BlockPos soil = beds.get(0), crop = soil.above();
            level.setBlockAndUpdate(soil, Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 0));
            level.setBlockAndUpdate(crop, Blocks.WHEAT.defaultBlockState());

            BlockPos pane = controller.offset(0, 1, 0);   // the pane above the stove
            Player player = h.makeMockPlayer(GameType.SURVIVAL);
            h.assertTrue(FormService.strike(level, pane, player, hammer.get()) == FormService.Outcome.FORMED, "the greenhouse didn't form");
            if (!(level.getBlockEntity(controller) instanceof FormedMasterBlockEntity master)) throw new AssertionError("no master at the stove");

            BlockPos cistern = GreenhouseParts.cell(master, GreenhouseParts.CISTERN).orElseThrow(() -> new AssertionError("no cistern"));
            level.setBlockAndUpdate(cistern, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
            h.assertTrue(GreenhouseParts.water(master, level) == 1, "the cistern wets the dry farmland");
            h.assertTrue(level.getBlockState(soil).getValue(FarmBlock.MOISTURE) == FarmBlock.MAX_MOISTURE, "the bed is wet");
            h.assertTrue(level.getBlockState(cistern).getValue(LayeredCauldronBlock.LEVEL) == 2, "the wetting drew a level from the cistern");

            EnumSet<GrowRoom.Test> lit = EnumSet.of(GrowRoom.Test.LIT);
            h.assertFalse(GrowRooms.judge(level, crop, lit).passes(), "no grow light, no LIT");
            BlockPos lampAt = controller.offset(interior.stream().filter(c -> c.dy() == top).findFirst().map(c -> new BlockPos(c.dx(), c.dy(), c.dz())).orElseThrow());
            level.setBlockAndUpdate(lampAt, Blocks.GLOWSTONE.defaultBlockState());
            h.assertTrue(GrowRooms.judge(level, crop, lit).passes(), "a grow light in the beds lights the house (Act 6)");

            EnumSet<GrowRoom.Test> sealed = EnumSet.of(GrowRoom.Test.SEALED);
            h.assertTrue(GrowRooms.judge(level, crop, sealed).passes(), "door and vent shut: sealed");
            BlockPos vent = GreenhouseParts.cell(master, GreenhouseBehaviour.VENT).orElseThrow(() -> new AssertionError("no vent"));
            level.setBlockAndUpdate(vent, level.getBlockState(vent).setValue(BlockStateProperties.OPEN, true));
            h.assertFalse(GrowRooms.judge(level, crop, sealed).passes(), "an open vent unseals it");
            level.setBlockAndUpdate(vent, level.getBlockState(vent).setValue(BlockStateProperties.OPEN, false));

            Optional<Block> fan = BuiltInRegistries.BLOCK.getOptional(FAN);
            if (fan.isPresent()) {
                h.assertFalse(GrowRooms.judge(level, crop, GrowRoom.CLEAN_AIR).passes(), "no filter, no clean air");
                level.setBlockAndUpdate(beds.get(beds.size() - 1), fan.get().defaultBlockState());
                h.assertTrue(GrowRooms.judge(level, crop, GrowRoom.CLEAN_AIR).passes(), "sealed with a fan in the beds: clean air (Act 7)");
            }

            level.destroyBlock(pane, true);
            h.assertFalse(level.getBlockState(controller).is(FormRegistry.MASTER.get()), "breaking a pane unforms the house");
            h.assertTrue(level.getBlockState(crop).is(Blocks.WHEAT), "the crops stay");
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

    private static void build(ServerLevel level, MultiblockPattern pattern, BlockPos controller) {
        level.setBlockAndUpdate(controller, state(pattern.keys().get(pattern.controller())));
        for (MultiblockPattern.Cell c : pattern.cells(0))
            level.setBlockAndUpdate(controller.offset(c.dx(), c.dy(), c.dz()), state(pattern.keys().get(c.key())));
    }

    private static BlockState state(List<BlockMatcher> ms) {
        if (isOpen(ms)) return Blocks.AIR.defaultBlockState();
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(ms.get(0).value())).orElse(Blocks.AIR).defaultBlockState();
    }
}
