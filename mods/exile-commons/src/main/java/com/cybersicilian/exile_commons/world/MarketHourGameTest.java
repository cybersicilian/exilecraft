package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.town.DayPlan;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The market hour (#677): a herder of a town that knows its Market Hall is leashed to the hall at the market hour and
 * home again at work time (no work site here); in a town with no hall the market hour leashes them home, as before.
 * The day sets the leash, not the path, so these check the leash. The walk in through a door and Fuzs' Trading Post
 * listing the herder are tested in Exile Compat ({@code TradingPostGameTest}). The day's time is the level's, so each
 * test has a batch of its own, and each test town is pinned to the world clock ({@link TownClock#worldClock}) rather
 * than the local sun over it (#2781), so {@code setDayTime} sets its hours.
 */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MarketHourGameTest {
    private static final BlockPos AT = new BlockPos(1, 2, 1);
    /** Market and work time for anyone, whatever their own offset ({@link DayPlan#MAX_OFFSET}). */
    private static final long MARKET = 10_000, WORK = 5_000;
    /** The day is checked every two seconds: room for a few checks. */
    private static final int TIMEOUT = 400;

    private MarketHourGameTest() {}

    /** A town at {@code AT} with a herder living there, awake and left to their day. */
    private static TownspersonEntity herder(GameTestHelper helper, SettlementData.Town town) {
        ServerLevel level = helper.getLevel();
        Townsperson person = new Townsperson(UUID.randomUUID(), null);
        person.profession = "butcher";
        town.settlement.people.add(person);
        TownspersonEntity e = CommonsRegistries.TOWNSPERSON.get().create(level);
        BlockPos home = helper.absolutePos(AT);
        e.setUUID(person.id);
        e.setOutfit("butcher");
        e.moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 0F, 0F);
        e.setHome(home);
        level.addFreshEntity(e);
        return e;
    }

    private static SettlementData.Town town(GameTestHelper helper, String name) {
        return SettlementData.get(helper.getLevel().getServer()).found(helper.getLevel(), helper.absolutePos(AT), name);
    }

    /** Pins {@code town} to the world clock; the test removes the returned source when it passes. */
    static TownClock.Source onWorldClock(SettlementData.Town town) {
        TownClock.Source clock = TownClock.worldClock(town);
        TownClock.install(clock);
        return clock;
    }

    private static void assertLeash(GameTestHelper helper, TownspersonEntity e, BlockPos center, int radius, String when) {
        helper.assertTrue(e.getRestrictCenter().equals(center) && (int) e.getRestrictRadius() == radius,
                when + " the herder should be leashed to " + center + " within " + radius + ", but is leashed to "
                        + e.getRestrictCenter() + " within " + e.getRestrictRadius() + state(helper, e));
    }

    /**
     * Runs {@code then} once the ground 16 blocks round {@link #AT} ticks entities. The day is set by the herder's own
     * AI step, and the herder stands a block off the one-block template: on a plot at its chunk's last row or column
     * that is the next chunk, which nothing loads, so they never tick and keep the leash {@code setHome} gave them
     * (home within 12: rerun pass 5, where the grid had put all three market-hour plots on such a row).
     */
    static void onTickingGround(GameTestHelper helper, Runnable then) {
        com.cybersicilian.exile_core.gametest.Arena.whenLoaded(helper, AT.offset(-16, -2, -16), AT.offset(16, 4, 16), then);
    }

    /** Whether the person is living their day, for a failure message. */
    static String state(GameTestHelper helper, TownspersonEntity e) {
        ServerLevel level = helper.getLevel();
        return " [the person at " + e.blockPosition() + ", alive " + e.isAlive() + ", lived " + e.tickCount + " ticks, its chunk ticks entities "
                + level.isPositionEntityTicking(e.blockPosition()) + ", town clock "
                + e.town(level).map(t -> String.valueOf(Math.floorMod(TownClock.dayTime(level, t), 24000L))).orElse("no town")
                + ", world clock " + Math.floorMod(level.getDayTime(), 24000L) + ", busy goals " + e.goalSelector.getAvailableGoals().stream()
                        .filter(g -> g.isRunning() && g.getPriority() <= 1).map(g -> g.getGoal().getClass().getSimpleName()).toList() + "]";
    }

    @GameTest(template = "empty", batch = "market_hour_hall", timeoutTicks = TIMEOUT)
    public static void aShopkeeperKeepsTheMarketHourInTheHall(GameTestHelper helper) {
        onTickingGround(helper, () -> {
            SettlementData.Town town = town(helper, "Market Hour Test");
            BlockPos hall = helper.absolutePos(AT.east(3));
            town.marketHall = hall; // what a Trading Post opened in a hall records (MarketHalls.record, tested in Compat)
            TownspersonEntity herder = herder(helper, town);
            BlockPos home = herder.home();
            TownClock.Source clock = onWorldClock(town);
            helper.getLevel().setDayTime(MARKET);
            helper.startSequence()
                    .thenWaitUntil(() -> assertLeash(helper, herder, hall, MarketHalls.ROAM, "At the market hour"))
                    .thenExecute(() -> helper.getLevel().setDayTime(WORK))
                    .thenWaitUntil(() -> assertLeash(helper, herder, home, DayPlan.roam(DayPlan.Phase.WAKE), "At work time"))
                    .thenExecute(() -> {
                        town.marketHall = null;
                        TownClock.remove(clock);
                    })
                    .thenSucceed();
        });
    }

    @GameTest(template = "empty", batch = "market_hour_no_hall", timeoutTicks = TIMEOUT)
    public static void withNoHallTheMarketHourIsSpentAtHome(GameTestHelper helper) {
        onTickingGround(helper, () -> {
            SettlementData.Town town = town(helper, "No Hall Test");
            TownspersonEntity herder = herder(helper, town);
            BlockPos home = herder.home();
            TownClock.Source clock = onWorldClock(town);
            helper.getLevel().setDayTime(MARKET);
            // With no hall and no market district they keep the hour round home, each at their own spot on the ring
            // FolkDay.spot gives them (Ian, 2026-12-10: the bedless no longer heap on the one home block).
            helper.succeedWhen(() -> {
                BlockPos at = herder.getRestrictCenter();
                double off = Math.hypot(at.getX() - home.getX(), at.getZ() - home.getZ());
                helper.assertTrue(off >= FolkDay.SPOT_MIN - 1 && off <= FolkDay.SPOT_MAX + 1
                                && (int) herder.getRestrictRadius() == DayPlan.roam(DayPlan.Phase.MARKET),
                        "At the market hour the herder should keep to their spot " + FolkDay.SPOT_MIN + " to " + FolkDay.SPOT_MAX
                                + " blocks from home " + home + " within " + DayPlan.roam(DayPlan.Phase.MARKET) + ", but is leashed to "
                                + at + " within " + herder.getRestrictRadius() + state(helper, herder));
                TownClock.remove(clock);
            });
        });
    }

    /** D6 (#2448): a town that has painted a commercial district keeps the market hour there, not round home. */
    @GameTest(template = "empty", batch = "market_hour_district", timeoutTicks = TIMEOUT)
    public static void theMarketHourGathersInTheCommercialDistrict(GameTestHelper helper) {
        onTickingGround(helper, () -> {
            SettlementData.Town town = town(helper, "Market Row Test");
            BlockPos c = helper.absolutePos(AT);
            com.cybersicilian.exile.rules.district.Districts.District market = town.districts.paint(
                    com.cybersicilian.exile.rules.district.DistrictKind.COMMERCIAL, c.getX() + 20, c.getZ() - 3, c.getX() + 26, c.getZ() + 3,
                    (x, z) -> true, c.getX(), c.getZ()).orElseThrow();
            TownspersonEntity herder = herder(helper, town);
            int[] m = market.cells.middle();
            BlockPos square = helper.getLevel().getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    new BlockPos(m[0], 0, m[1]));
            TownClock.Source clock = onWorldClock(town);
            helper.getLevel().setDayTime(MARKET);
            helper.succeedWhen(() -> {
                assertLeash(helper, herder, square, com.cybersicilian.exile.rules.district.Districts.roam(market), "At the market hour");
                TownClock.remove(clock);
            });
        });
    }
}
