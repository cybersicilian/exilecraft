package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.town.DayPlan;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Post keepers (#2746): someone keeping a post away from town spends the day there, even at the market hour of a town
 * that has a Market Hall (a townsperson in town goes to the hall, {@link MarketHourGameTest}); and the first town founded
 * in a dimension takes on the post keepers held there for want of one.
 */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PostKeepersGameTest {
    private static final BlockPos AT = new BlockPos(1, 2, 1);
    /** Market time for anyone, whatever their own offset ({@link DayPlan#MAX_OFFSET}). */
    private static final long MARKET = 10_000;
    private static final int TIMEOUT = 400;

    private PostKeepersGameTest() {}

    @GameTest(template = "empty", batch = "post_keeper_day", timeoutTicks = TIMEOUT)
    public static void aPostKeeperKeepsTheMarketHourAtTheirPost(GameTestHelper helper) {
        // The keeper stands two blocks off the template: wait until that ground ticks (MarketHourGameTest.onTickingGround).
        MarketHourGameTest.onTickingGround(helper, () -> {
            ServerLevel level = helper.getLevel();
            SettlementData.Town town = SettlementData.get(level.getServer()).found(level, helper.absolutePos(AT), "Post Test");
            town.marketHall = helper.absolutePos(AT.east(3));
            Townsperson person = new Townsperson(UUID.randomUUID(), null);
            person.profession = "butcher";
            BlockPos post = helper.absolutePos(AT.south(2));
            person.post = post.asLong();
            person.ownsBedroom = false;
            town.settlement.people.add(person);
            TownspersonEntity e = CommonsRegistries.TOWNSPERSON.get().create(level);
            e.setUUID(person.id);
            e.setOutfit("butcher");
            e.moveTo(post.getX() + 0.5, post.getY(), post.getZ() + 0.5, 0F, 0F);
            e.keepPost(post);
            e.setHaunt(town.marketHall); // a drinker's tavern in town: also not theirs while they keep a post
            level.addFreshEntity(e);
            TownClock.Source clock = MarketHourGameTest.onWorldClock(town); // the world clock, not the local sun (#2781)
            level.setDayTime(MARKET);
            int radius = DayPlan.roam(DayPlan.Phase.MARKET);
            helper.succeedWhen(() -> {
                helper.assertTrue(e.getRestrictCenter().equals(post) && (int) e.getRestrictRadius() == radius
                                && radius <= FolkDay.POST_REACH,
                        "at the market hour a post keeper should be leashed to their post " + post + " within " + radius
                                + ", but is leashed to " + e.getRestrictCenter() + " within " + e.getRestrictRadius()
                                + MarketHourGameTest.state(helper, e));
                TownClock.remove(clock);
            });
        });
    }

    @GameTest(template = "empty", batch = "post_keepers_claim")
    public static void theFirstTownInADimensionTakesOnItsPostKeepers(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // a dimension of its own, so no real town stands in it: the held list and the claim are what is tested
        String dimension = ExileCommons.MOD_ID + ":post_test_" + UUID.randomUUID();
        Townsperson keeper = new Townsperson(UUID.randomUUID(), null);
        keeper.post = helper.absolutePos(AT).asLong();
        keeper.ownsBedroom = false;
        PostKeepers keepers = PostKeepers.get(level);
        keepers.held.computeIfAbsent(dimension, d -> new ArrayList<>()).add(keeper);
        SettlementData.Town town = new SettlementData.Town(new Settlement(UUID.randomUUID(), "Claim Test", 0), dimension,
                helper.absolutePos(AT));
        int taken = PostKeepers.claim(level, town);
        List<Townsperson> people = town.settlement.people;
        if (taken != 1 || !people.contains(keeper) || keepers.held.containsKey(dimension)) {
            helper.fail("the first town should take on the one post keeper held: took " + taken + ", on its books "
                    + people.contains(keeper) + ", still held " + keepers.held.containsKey(dimension));
            return;
        }
        if (PostKeepers.claim(level, town) != 0) {
            helper.fail("a second town in the dimension should find nobody left to take on");
            return;
        }
        helper.succeed();
    }
}
