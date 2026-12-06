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
 * test has a batch of its own.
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

    private static void assertLeash(GameTestHelper helper, TownspersonEntity e, BlockPos center, int radius, String when) {
        helper.assertTrue(e.getRestrictCenter().equals(center) && (int) e.getRestrictRadius() == radius,
                when + " the herder should be leashed to " + center + " within " + radius + ", but is leashed to "
                        + e.getRestrictCenter() + " within " + e.getRestrictRadius());
    }

    @GameTest(template = "empty", batch = "market_hour_hall", timeoutTicks = TIMEOUT)
    public static void aShopkeeperKeepsTheMarketHourInTheHall(GameTestHelper helper) {
        SettlementData.Town town = town(helper, "Market Hour Test");
        BlockPos hall = helper.absolutePos(AT.east(3));
        town.marketHall = hall; // what a Trading Post opened in a hall records (MarketHalls.record, tested in Compat)
        TownspersonEntity herder = herder(helper, town);
        BlockPos home = herder.home();
        helper.getLevel().setDayTime(MARKET);
        helper.startSequence()
                .thenWaitUntil(() -> assertLeash(helper, herder, hall, MarketHalls.ROAM, "At the market hour"))
                .thenExecute(() -> helper.getLevel().setDayTime(WORK))
                .thenWaitUntil(() -> assertLeash(helper, herder, home, DayPlan.roam(DayPlan.Phase.WAKE), "At work time"))
                .thenExecute(() -> town.marketHall = null)
                .thenSucceed();
    }

    @GameTest(template = "empty", batch = "market_hour_no_hall", timeoutTicks = TIMEOUT)
    public static void withNoHallTheMarketHourIsSpentAtHome(GameTestHelper helper) {
        TownspersonEntity herder = herder(helper, town(helper, "No Hall Test"));
        BlockPos home = herder.home();
        helper.getLevel().setDayTime(MARKET);
        helper.succeedWhen(() -> assertLeash(helper, herder, home, DayPlan.roam(DayPlan.Phase.MARKET), "At the market hour"));
    }
}
