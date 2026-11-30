package com.cybersicilian.exile_core.world.weather;

import com.cybersicilian.exile.rules.weather.Storm;
import com.cybersicilian.exile_core.ExileCore;
import com.mojang.authlib.GameProfile;
import com.mojang.datafixers.util.Either;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player.BedSleepingProblem;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Vanilla's positionless weather checks under a local sky (#510): cauldrons fill and beds take sleepers under the
 * storm over them. Each test swaps in a {@link WeatherGameTest.FixedSky} and puts the real one back, so they share
 * the weather batch, which runs alone. The real WS&amp;T check is {@code Weather2GameTest}.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class VanillaWeatherGameTest {
    private static final String BATCH = "exile_weather";
    private static final GameProfile SLEEPER =
            new GameProfile(UUID.fromString("c0a71e00-0000-4000-8000-0000000e7a13"), "weather_test_sleep");

    private VanillaWeatherGameTest() {}

    /** A sky with these storms over the test and no wind. */
    private static WeatherGameTest.FixedSky sky(Storm... storms) {
        return new WeatherGameTest.FixedSky(List.of(storms), Vec3.ZERO);
    }

    private static Storm over(GameTestHelper h, Storm.Kind kind) {
        BlockPos c = h.absolutePos(BlockPos.ZERO);
        return new Storm(99, kind, -1, c.getX(), c.getZ(), 64, 0, 0, true, 1);
    }

    /** Runs {@code body} under {@code sky}, then puts the real sky back. */
    private static void under(Sky.Source sky, Runnable body) {
        Sky.Source real = Sky.source();
        Sky.install(sky);
        try {
            body.run();
        } finally {
            Sky.install(real);
        }
    }

    /** Vanilla's precipitation tick fills a cauldron under a local storm, and not under a clear sky. */
    @GameTest(template = "empty", batch = BATCH)
    public static void aCauldronFillsUnderALocalStormOnly(GameTestHelper h) {
        BlockPos rel = new BlockPos(0, 1, 0);
        for (int y = 2; y < 10; y++) h.setBlock(new BlockPos(0, y, 0), Blocks.AIR);
        h.setBlock(rel, Blocks.CAULDRON);
        ServerLevel level = h.getLevel();
        level.setWeatherParameters(6000, 0, false, false); // vanilla rain would fill it with no local storm
        BlockPos at = h.absolutePos(rel);
        Runnable rain = () -> { for (int i = 0; i < 200; i++) level.tickPrecipitation(at); };
        under(sky(), rain);
        boolean clearFilled = !level.getBlockState(at).is(Blocks.CAULDRON);
        under(sky(over(h, Storm.Kind.RAIN)), rain);
        if (clearFilled) h.fail("A cauldron under a clear sky filled: " + level.getBlockState(at));
        else if (!level.getBlockState(at).is(Blocks.WATER_CAULDRON)) h.fail("A cauldron under a storm stayed " + level.getBlockState(at));
        else h.succeed();
    }

    /**
     * A bed takes a sleeper by day under a local thunderstorm, and keeps one; not under plain rain. It sets everything
     * the bed reads (#1223): world weather clear at once (setWeatherParameters only fades thunder out over ten ticks,
     * and vanilla thunder overhead is vanilla's own case), and no monster round the bed, which an earlier batch can
     * leave outside its tiny template and which keeps a survival sleeper up.
     */
    @GameTest(template = "empty", batch = BATCH)
    public static void aBedTakesASleeperInADaytimeThunderstorm(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        level.setWeatherParameters(6000, 0, false, false);
        level.setRainLevel(0);
        level.setThunderLevel(0);
        BlockPos bed = h.absolutePos(new BlockPos(0, 1, 0));
        Vec3 c = Vec3.atBottomCenterOf(bed);
        level.getEntitiesOfClass(Monster.class, new AABB(c.x - 9, c.y - 6, c.z - 9, c.x + 9, c.y + 6, c.z + 9))
                .forEach(Entity::discard);
        ServerPlayer p = FakePlayerFactory.get(h.getLevel(), SLEEPER);
        p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        Vec3 at = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(1, 1, 0)));
        p.moveTo(at.x, at.y, at.z);
        p.setSleepingPos(bed);
        Either<BedSleepingProblem, Unit> day = Either.left(BedSleepingProblem.NOT_POSSIBLE_NOW);
        boolean[] r = new boolean[4];
        String[] refused = {""};
        under(sky(over(h, Storm.Kind.THUNDER)), () -> {
            Either<BedSleepingProblem, Unit> thunder = EventHooks.canPlayerStartSleeping(p, bed, day);
            r[0] = thunder.right().isPresent();
            refused[0] = thunder.left().map(String::valueOf).orElse("");
            r[1] = EventHooks.canEntityContinueSleeping(p, BedSleepingProblem.NOT_POSSIBLE_NOW);
        });
        under(sky(over(h, Storm.Kind.RAIN)), () -> {
            r[2] = EventHooks.canPlayerStartSleeping(p, bed, day).right().isPresent();
            r[3] = EventHooks.canEntityContinueSleeping(p, BedSleepingProblem.NOT_POSSIBLE_NOW);
        });
        p.clearSleepingPos();
        if (!r[0]) h.fail("A daytime thunderstorm overhead didn't let the player sleep: " + refused[0]);
        else if (!r[1]) h.fail("A daytime thunderstorm overhead woke the sleeper");
        else if (r[2]) h.fail("Daytime rain (no thunder) let the player sleep");
        else if (r[3]) h.fail("Daytime rain (no thunder) kept the sleeper asleep");
        else h.succeed();
    }
}
