package com.cybersicilian.exile_wilderness.entity;

import com.cybersicilian.exile.rules.weather.Storm;
import com.cybersicilian.exile.rules.wild.WildVoices;
import com.cybersicilian.exile_core.world.weather.Sky;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The wild creatures (#1777, #1778, #1779): each makes a body, herons know good water, a caged cricket reads the air, frogs call before a storm. */
@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class WildCreaturesGameTest {
    private static final String BATCH = "exile_wild_weather";

    private WildCreaturesGameTest() {}

    /** One fixed sky, as Core's WeatherGameTest does: swapped in and put back, so this runs in its own batch. */
    private record FixedSky(List<Storm> storms) implements Sky.Source {
        @Override public boolean precipitating(Level level, BlockPos pos) { return false; }
        @Override public Vec3 wind(Level level, BlockPos pos) { return Vec3.ZERO; }
        @Override public List<Storm> storms(Level level, BlockPos pos, double radius) { return storms; }
        @Override public void summonThunder(ServerLevel level, BlockPos pos) {}
        @Override public void summonRain(ServerLevel level, BlockPos pos, int ticks) {}
        @Override public void clearStorms(ServerLevel level, BlockPos pos) {}
    }

    @GameTest(template = "empty")
    public static void everyCreatureMakesABody(GameTestHelper h) {
        WildEntities.BIRDS.forEach((k, t) -> h.assertTrue(((WildBird) t.get().create(h.getLevel())).kind == k, k + " is another bird"));
        WildEntities.INSECTS.forEach((k, t) -> h.assertTrue(((WildInsect) t.get().create(h.getLevel())).kind == k, k + " is another insect"));
        WildEntities.SALAMANDERS.forEach((k, t) -> h.assertTrue(((Salamander) t.get().create(h.getLevel())).kind == k, k + " is another salamander"));
        h.assertTrue(WildEntities.TREE_FROG.get().create(h.getLevel()).getVariant().is(TreeFrog.GREEN.getKey()), "a tree frog is green until it is placed");
        h.succeed();
    }

    /** Water with a local water's bed round it is good fishing; the same water over stone in this plain biome is not. */
    @GameTest(template = "empty")
    public static void aHeronKnowsGoodWater(GameTestHelper h) {
        BlockPos water = new BlockPos(1, 2, 1);
        h.setBlock(water, Blocks.WATER);
        boolean biome = h.getLevel().getBiome(h.absolutePos(water)).is(FishingGround.GOOD);
        h.assertTrue(FishingGround.good(h.getLevel(), h.absolutePos(water)) == biome, "plain water was good fishing");
        h.setBlock(water.below(), Blocks.TUFF);
        h.assertTrue(FishingGround.good(h.getLevel(), h.absolutePos(water)), "water over a crater lake's bed was not good fishing");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aCricketChirpsFasterInTheWarm(GameTestHelper h) {
        int cold = WildVoices.cricketInterval(12), warm = WildVoices.cricketInterval(28);
        h.assertTrue(WildVoices.cricketInterval(0) == 0 && warm > 0 && warm < cold, "chirps " + cold + " cold, " + warm + " warm");
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void frogsCallBeforeAStorm(GameTestHelper h) {
        h.setBlock(new BlockPos(1, 1, 1), Blocks.WATER);
        var frog = h.spawn(EntityType.FROG, new BlockPos(1, 2, 2));
        var tree = h.spawn(WildEntities.TREE_FROG.get(), new BlockPos(2, 2, 1));
        AABB box = new AABB(h.absolutePos(new BlockPos(1, 2, 1))).inflate(4);
        BlockPos c = h.absolutePos(BlockPos.ZERO);
        Storm coming = new Storm(1, Storm.Kind.THUNDER, -1, c.getX() + 1000, c.getZ(), 64, -1, 0, true, 1);
        Storm leaving = new Storm(2, Storm.Kind.THUNDER, -1, c.getX() + 1000, c.getZ(), 64, 1, 0, true, 1);
        Sky.Source real = Sky.source();
        try {
            Sky.install(new FixedSky(List.of(coming)));
            var calling = FrogCalls.calling(h.getLevel(), box);
            h.assertTrue(calling.contains(frog) && calling.contains(tree), "a storm was coming and the pond was quiet");
            Sky.install(new FixedSky(List.of(leaving)));
            h.assertTrue(FrogCalls.calling(h.getLevel(), box).isEmpty(), "they called at a storm going away");
            Sky.install(new FixedSky(List.of()));
            h.assertTrue(FrogCalls.calling(h.getLevel(), box).isEmpty(), "they called at a clear sky");
        } finally {
            Sky.install(real);
        }
        h.succeed();
    }
}
