package com.cybersicilian.exile_wilderness.world.sky;

import com.cybersicilian.exile.rules.recipes.IdPatterns;
import com.cybersicilian.exile_core.crafting.SkyWorkings;
import com.cybersicilian.exile_core.world.capture.Catch;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.block.sky.SkyBlocks;
import com.cybersicilian.exile_wilderness.block.sky.StarheathBlock;
import com.cybersicilian.exile_wilderness.block.sky.StarheathBlockEntity;
import com.cybersicilian.exile_wilderness.world.landmark.LandmarkCommands;
import com.cybersicilian.exile_wilderness.world.landmark.LandmarkKind;
import com.cybersicilian.exile_wilderness.world.landmark.LandmarkPiece;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Welkin's first wave (#3393, #3426; docs/welkin.md § Living above the clouds), what a server can check without a
 * player looking: starheath opens at night only above the clouds and gives a flower; a bolt on summit sand leaves
 * fulgurite (when Immersive Weathering is loaded); a dew cairn stands in cloud from 256 in the overworld to the cloud
 * sea's top in the Welkin; the star chart's rule holds only in the Welkin; the Starwatch dome stands with its chart log;
 * the windspar's wood family and Core's pieces for it are registered. The motes, fog and the look of things stay a
 * client check (#3426).
 */
@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class WelkinLifeGameTest {
    private WelkinLifeGameTest() {
    }

    private static final long NIGHT = 18000L;
    private static final long NOON = 6000L;

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void starheathOpensAboveTheCloudsAtNight(GameTestHelper helper) {
        ServerLevel welkin = welkin(helper);
        if (welkin == null) return;
        BlockPos at = new BlockPos(24_000, StarheathBlock.MIN_Y + 10, 24_000);
        welkin.getChunk(at);
        welkin.setBlock(at.below(), Blocks.STONE.defaultBlockState(), 2);
        BlockState shut = SkyBlocks.STARHEATH.get().defaultBlockState();
        welkin.setBlock(at, shut, 2);
        if (!shut.canSurvive(welkin, at)) {
            helper.fail("Starheath should hold on stone at y " + at.getY());
            return;
        }
        BlockPos low = at.atY(StarheathBlock.MIN_Y - 20);
        welkin.setBlock(low.below(), Blocks.STONE.defaultBlockState(), 2);
        if (shut.canSurvive(welkin, low)) {
            helper.fail("Starheath should not hold below y " + StarheathBlock.MIN_Y);
            return;
        }
        if (StarheathBlock.place(helper.getLevel(), helper.absolutePos(BlockPos.ZERO))) {
            helper.fail("The overworld is no starheath's place");
            return;
        }
        ServerLevel overworld = welkin.getServer().overworld();
        long was = overworld.getDayTime();
        try {
            clock(overworld, welkin, NIGHT);
            welkin.getBlockState(at).randomTick(welkin, at, welkin.random);
            if (!welkin.getBlockState(at).getValue(StarheathBlock.OPEN)) {
                helper.fail("Starheath should open at night above the clouds");
                return;
            }
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            welkin.getBlockState(at).useWithoutItem(welkin, player,
                    new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
            List<ItemEntity> drops = welkin.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(2));
            boolean flower = drops.stream().anyMatch(e -> e.getItem().is(SkyBlocks.STARHEATH_FLOWER.get()));
            drops.forEach(ItemEntity::discard);
            if (!flower || welkin.getBlockState(at).getValue(StarheathBlock.OPEN)) {
                helper.fail("Gathered open, starheath should give a flower and shut");
                return;
            }
            // A later player cannot pick immediately, even before another random tick.
            Player another = helper.makeMockPlayer(GameType.SURVIVAL);
            welkin.getBlockState(at).useWithoutItem(welkin, another,
                    new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
            if (!welkin.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(2)).isEmpty()) {
                helper.fail("A second immediate use must not yield a flower");
                return;
            }
            // Round-trip the block entity's saved data as a chunk unload/reload would.
            StarheathBlockEntity plant = (StarheathBlockEntity) welkin.getBlockEntity(at);
            var saved = plant.saveWithoutMetadata(welkin.registryAccess());
            StarheathBlockEntity reloaded = new StarheathBlockEntity(at, welkin.getBlockState(at));
            reloaded.loadWithComponents(saved, welkin.registryAccess());
            if (reloaded.available(NIGHT) || !reloaded.available(24000L + NIGHT)) {
                helper.fail("Harvest night must survive saving and loading");
                return;
            }
            // A new plant has no harvest history.
            StarheathBlockEntity fresh = new StarheathBlockEntity(at, shut);
            if (!fresh.available(NIGHT)) {
                helper.fail("A newly placed starheath should be available");
                return;
            }
            // Another random tick cannot make the picked plant available tonight.
            welkin.getBlockState(at).randomTick(welkin, at, welkin.random);
            welkin.getBlockState(at).useWithoutItem(welkin, another,
                    new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
            if (welkin.getBlockState(at).getValue(StarheathBlock.OPEN)
                    || !welkin.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(2)).isEmpty()) {
                helper.fail("Starheath must not give another flower that night");
                return;
            }
            clock(overworld, welkin, 24000L + NOON);
            welkin.getBlockState(at).randomTick(welkin, at, welkin.random);
            if (welkin.getBlockState(at).getValue(StarheathBlock.OPEN)) {
                helper.fail("Starheath should shut by day");
                return;
            }
            clock(overworld, welkin, 24000L + NIGHT);
            welkin.setBlock(at.above(), Blocks.STONE.defaultBlockState(), 2);
            welkin.getBlockState(at).randomTick(welkin, at, welkin.random);
            if (welkin.getBlockState(at).getValue(StarheathBlock.OPEN)) {
                helper.fail("A covered starheath should stay shut");
                return;
            }
            welkin.removeBlock(at.above(), false);
            welkin.getBlockState(at).randomTick(welkin, at, welkin.random);
            if (!welkin.getBlockState(at).getValue(StarheathBlock.OPEN)) {
                helper.fail("Starheath should reopen the following clear night");
                return;
            }
        } finally {
            clock(overworld, welkin, was);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void boltsFuseSandOnTheSummits(GameTestHelper helper) {
        ServerLevel welkin = welkin(helper);
        if (welkin == null) return;
        BlockPos top = new BlockPos(24_100, Welkin.SEA_TOP + 30, 24_000);
        welkin.getChunk(top);
        for (int i = 0; i < 4; i++) welkin.setBlock(top.below(i), Blocks.SAND.defaultBlockState(), 2);
        WelkinSky.fuse(welkin, top);
        ResourceLocation fulgurite = ResourceLocation.fromNamespaceAndPath("immersive_weathering", "fulgurite");
        boolean weathering = BuiltInRegistries.BLOCK.containsKey(fulgurite);
        BlockState struck = welkin.getBlockState(top);
        if (weathering && !BuiltInRegistries.BLOCK.getKey(struck.getBlock()).equals(fulgurite)) {
            helper.fail("A bolt on summit sand should leave fulgurite, left " + struck);
            return;
        }
        if (!weathering && !struck.is(Blocks.SAND)) {
            helper.fail("Without Immersive Weathering a bolt should leave the sand as it is");
            return;
        }
        if (!welkin.getBlockState(top.below(3)).is(BlockTags.SAND)) {
            helper.fail("The bolt should fuse at most two blocks under the struck one");
            return;
        }
        BlockPos snow = top.east(2);
        welkin.setBlock(snow, Blocks.SNOW_BLOCK.defaultBlockState(), 2);
        WelkinSky.fuse(welkin, snow);
        if (!welkin.getBlockState(snow).is(Blocks.SNOW_BLOCK)) {
            helper.fail("Snow should take no mark from a bolt");
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aDewCairnStandsInTheCloud(GameTestHelper helper) {
        ServerLevel welkin = welkin(helper);
        if (welkin == null) return;
        ServerLevel overworld = helper.getLevel();
        BlockPos here = helper.absolutePos(BlockPos.ZERO);
        BlockPos cloud = here.atY(Welkin.DECK_BASE + 4);
        if (overworld.canSeeSky(cloud.above()) && !Catch.inCloud(overworld, cloud)) {
            helper.fail("A cairn at y " + cloud.getY() + " under open sky in the overworld stands in the cloud layer");
            return;
        }
        if (Catch.inCloud(overworld, here.atY(Welkin.DECK_BASE - 40))) {
            helper.fail("A cairn under the cloud layer gathers dew, not cloud");
            return;
        }
        BlockPos open = null;
        for (int i = 0; i < 16 && open == null; i++) {
            BlockPos p = new BlockPos(24_200 + i * 37, Welkin.SEA_TOP - 2, 24_000 + i * 53);
            welkin.getChunk(p);
            if (welkin.canSeeSky(p.above())) open = p;
        }
        if (open == null) {
            helper.fail("No open column at the cloud sea's top in sixteen tries");
            return;
        }
        if (!Catch.inCloud(welkin, open)) {
            helper.fail("A cairn at the cloud sea's top in the Welkin stands in cloud");
            return;
        }
        if (Catch.inCloud(welkin, open.atY(Welkin.SEA_TOP + 20))) {
            helper.fail("Above the cloud sea a cairn is out of the cloud");
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theStarChartComesOffOnlyAboveTheClouds(GameTestHelper helper) {
        ServerLevel welkin = welkin(helper);
        if (welkin == null) return;
        ServerLevel overworld = welkin.getServer().overworld();
        SkyWorkings.Rule chart = new SkyWorkings.Rule(true, Set.of(), IdPatterns.NONE, true);
        BlockPos at = new BlockPos(24_300, Welkin.SEA_TOP + 30, 24_000);
        long was = overworld.getDayTime();
        try {
            clock(overworld, welkin, NIGHT);
            if (chart.holds(overworld, helper.absolutePos(BlockPos.ZERO))) {
                helper.fail("Below the clouds the star chart should be refused, even at night");
                return;
            }
            welkin.getChunk(at);
            if (!chart.holds(welkin, at)) {
                helper.fail("At night in the Welkin the star chart should come off");
                return;
            }
            clock(overworld, welkin, NOON);
            if (chart.holds(welkin, at)) {
                helper.fail("By day the star chart should be refused, even in the Welkin");
                return;
            }
        } finally {
            clock(overworld, welkin, was);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void theStarwatchDomeStandsWithItsLog(GameTestHelper helper) {
        ServerLevel welkin = welkin(helper);
        if (welkin == null) return;
        BlockPos ground = new BlockPos(24_400, Welkin.SEA_TOP + 40, 24_400);
        int r = 12;  // the dome's reach (9) and a margin
        for (BlockPos p : BlockPos.betweenClosed(ground.offset(-r, -4, -r), ground.offset(r, -1, r))) {
            welkin.getChunk(p);
            welkin.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
        }
        LandmarkPiece piece = LandmarkCommands.buildAt(welkin, LandmarkKind.STARWATCH_DOME, ground, Direction.NORTH, 0x3426L);
        BoundingBox box = piece.getBoundingBox();
        int lecterns = 0;
        int ribs = 0;
        for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            BlockState s = welkin.getBlockState(p);
            if (s.is(Blocks.WEATHERED_CUT_COPPER)) ribs++;
            if (s.is(Blocks.LECTERN) && welkin.getBlockEntity(p) instanceof LecternBlockEntity lectern && lectern.hasBook()) {
                lecterns++;
            }
        }
        if (lecterns != 1) {
            helper.fail("The Starwatch dome should keep its chart log on one lectern, found " + lecterns);
            return;
        }
        if (ribs < 6) {
            helper.fail("The dome should keep its copper ribs, found " + ribs + " blocks");
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theWindsparIsAWholeWood(GameTestHelper helper) {
        for (String id : List.of("exile_wilderness:windspar_log", "exile_wilderness:stripped_windspar_log",
                "exile_wilderness:windspar_planks", "exile_wilderness:windspar_door", "exile_wilderness:windspar_trapdoor",
                "exile_wilderness:windspar_leaves", "exile_wilderness:windspar_sign", "exile_wilderness:windspar_hanging_sign",
                "exile_core:windspar_crate", "exile_core:windspar_crafting_stump", "exile_core:windspar_specimen_case")) {
            if (!BuiltInRegistries.BLOCK.containsKey(ResourceLocation.parse(id))) {
                helper.fail("The windspar should have " + id);
                return;
            }
        }
        for (String id : List.of("exile_wilderness:windspar_boat", "exile_wilderness:windspar_chest_boat")) {
            if (!BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse(id))) {
                helper.fail("The windspar should have " + id);
                return;
            }
        }
        helper.succeed();
    }

    private static ServerLevel welkin(GameTestHelper helper) {
        ServerLevel welkin = helper.getLevel().getServer().getLevel(Welkin.LEVEL);
        if (welkin == null) helper.fail("The Welkin should load");
        return welkin;
    }

    /** Sets the world clock (the Welkin's is the overworld's) and lets both levels see it at once. */
    private static void clock(ServerLevel overworld, ServerLevel welkin, long time) {
        overworld.setDayTime(time);
        overworld.updateSkyBrightness();
        welkin.updateSkyBrightness();
    }
}
