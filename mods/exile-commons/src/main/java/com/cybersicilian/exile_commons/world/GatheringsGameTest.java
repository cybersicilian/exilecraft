package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.town.DayPlan;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Town gatherings (#1902): at a wedding the town is leashed to the square, inside eight blocks of it, and the couple
 * to its middle; at a funeral only the mourners go to the grave. As in {@link MarketHourGameTest} the day sets the
 * leash, not the path, so these check the leash; each test has a batch of its own (the day's time is the level's),
 * and its town on the world clock.
 */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GatheringsGameTest {
    private static final BlockPos AT = new BlockPos(1, 2, 1);
    private static final long MARKET = 10_000, WORK = 5_000;
    private static final int TIMEOUT = 400;
    /** The done-criteria's reach: the crowd stands within this of the square. */
    private static final int WITHIN = 8;

    private GatheringsGameTest() {}

    private static TownspersonEntity resident(GameTestHelper helper, SettlementData.Town town, BlockPos home) {
        ServerLevel level = helper.getLevel();
        Townsperson person = new Townsperson(UUID.randomUUID(), null);
        person.profession = "butcher";
        town.settlement.people.add(person);
        TownspersonEntity e = CommonsRegistries.TOWNSPERSON.get().create(level);
        e.setUUID(person.id);
        e.setOutfit("butcher");
        e.moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 0F, 0F);
        e.setHome(home);
        level.addFreshEntity(e);
        return e;
    }

    private static boolean leashed(TownspersonEntity e, BlockPos center, int radius) {
        return e.getRestrictCenter().equals(center) && (int) e.getRestrictRadius() == radius;
    }

    @GameTest(template = "empty", batch = "gathering_wedding", timeoutTicks = TIMEOUT)
    public static void aWeddingGathersTheTownAtTheSquareAndTheCoupleAtItsMiddle(GameTestHelper helper) {
        ticking(helper, () -> wedding(helper));
    }

    /**
     * Runs {@code then} once the ground round {@link #AT} ticks entities: folk stand off the one-block template, and on
     * a plot at its chunk's edge that is the next chunk, which nothing loads (as {@code MarketHourGameTest}).
     */
    private static void ticking(GameTestHelper helper, Runnable then) {
        com.cybersicilian.exile_core.gametest.Arena.whenLoaded(helper, AT.offset(-16, 0, -16), AT.offset(16, 0, 16), then);
    }

    private static void wedding(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SettlementData.Town town = SettlementData.get(level.getServer()).found(level, helper.absolutePos(AT), "Wedding Test");
        TownspersonEntity a = resident(helper, town, helper.absolutePos(AT));
        TownspersonEntity b = resident(helper, town, helper.absolutePos(AT.south()));
        TownspersonEntity guest = resident(helper, town, helper.absolutePos(AT.south(2)));
        BlockPos square = helper.absolutePos(AT.east(3));
        TownClock.Source clock = MarketHourGameTest.onWorldClock(town);
        level.setDayTime(MARKET);
        long now = level.getGameTime();
        Gatherings.call(new Gatherings.Gathering(UUID.randomUUID(), "wedding", town.settlement.id, square,
                DayPlan.Phase.MARKET, now, now + 2000, Gatherings.CROWD_ROAM, Set.of(), Set.of(a.getUUID(), b.getUUID())));
        helper.assertTrue(Gatherings.CROWD_ROAM < WITHIN, "the crowd's leash reaches past eight blocks");
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(leashed(guest, square, Gatherings.CROWD_ROAM),
                        "the guest should be at the square, but is leashed to " + guest.getRestrictCenter()))
                .thenWaitUntil(() -> helper.assertTrue(leashed(a, square, Gatherings.CLOSE_ROAM) && leashed(b, square, Gatherings.CLOSE_ROAM),
                        "the couple should stand together at the square's middle"))
                .thenWaitUntil(() -> helper.assertTrue(guest.blockPosition().distSqr(square) <= WITHIN * WITHIN,
                        "the guest should stand within eight blocks of the square"))
                .thenExecute(() -> {
                    Gatherings.end(town.settlement.id);
                    TownClock.remove(clock);
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", batch = "gathering_funeral", timeoutTicks = TIMEOUT)
    public static void aFuneralDrawsOnlyTheMournersToTheGrave(GameTestHelper helper) {
        ticking(helper, () -> funeral(helper));
    }

    private static void funeral(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SettlementData.Town town = SettlementData.get(level.getServer()).found(level, helper.absolutePos(AT), "Funeral Test");
        TownspersonEntity mourner = resident(helper, town, helper.absolutePos(AT));
        TownspersonEntity other = resident(helper, town, helper.absolutePos(AT.south()));
        BlockPos grave = helper.absolutePos(AT.east(3));
        int roam = 3;
        TownClock.Source clock = MarketHourGameTest.onWorldClock(town);
        level.setDayTime(WORK);
        long now = level.getGameTime();
        Gatherings.call(new Gatherings.Gathering(UUID.randomUUID(), "funeral", town.settlement.id, grave, null, now,
                now + 1000, roam, Set.of(mourner.getUUID()), Set.of()));
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(leashed(mourner, grave, roam),
                        "the mourner should stand at the grave, but is leashed to " + mourner.getRestrictCenter()))
                .thenWaitUntil(() -> helper.assertTrue(other.getRestrictRadius() > 0 && !other.getRestrictCenter().equals(grave),
                        "someone who doesn't mourn keeps their day"))
                .thenExecute(() -> {
                    Gatherings.end(town.settlement.id);
                    TownClock.remove(clock);
                })
                .thenSucceed();
    }
}
