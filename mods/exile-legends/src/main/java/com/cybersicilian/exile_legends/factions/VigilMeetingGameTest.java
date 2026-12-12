package com.cybersicilian.exile_legends.factions;

import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.Gatherings;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownClock;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_frontier.boss.cannon.CannonShot;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import com.cybersicilian.exile_legends.ExileLegends;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #3346's done-when: a cell's members gather at night where a Kneeler can find them, and the one who finds them is
 * told; the Vigil's {@code charge} ending brings the Archon's offer once the Cannon has fired. As in Commons'
 * GatheringsGameTest the day sets the leash, not the path, so the meeting test checks the leash; it has a batch of
 * its own (the day's time is the level's) and its town on the world clock.
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class VigilMeetingGameTest {
    private static final BlockPos AT = new BlockPos(1, 2, 1);
    private static final long NIGHT = 18_000;

    private VigilMeetingGameTest() {}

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

    @GameTest(template = "empty", batch = "vigil_meeting", timeoutTicks = 400)
    public static void aCellMeetsByNightAndTellsAKneeler(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SettlementData.Town town = SettlementData.get(level.getServer()).found(level, helper.absolutePos(AT), "Vigil Test");
        TownspersonEntity member = resident(helper, town, helper.absolutePos(AT));
        TownspersonEntity other = resident(helper, town, helper.absolutePos(AT.south()));
        BlockPos chapel = helper.absolutePos(AT.east(4));
        TownClock.Source clock = TownClock.worldClock(town);
        TownClock.install(clock);
        level.setDayTime(NIGHT);
        Gatherings.Gathering g = VigilMeetings.call(level, town, chapel, Set.of(member.getUUID()), level.getGameTime() + 2000);
        ServerPlayer kneeler = MockPlayers.join(helper, "vigil_kneeler");
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(member.getRestrictCenter().equals(chapel)
                                && (int) member.getRestrictRadius() == VigilMeetings.ROAM,
                        "the member should be at the meeting by night, but is leashed to " + member.getRestrictCenter()))
                .thenExecute(() -> helper.assertFalse(other.getRestrictCenter().equals(chapel),
                        "one who isn't of the cell keeps their night"))
                .thenExecute(() -> {
                    helper.assertTrue(VigilMeetings.meeting(level.getGameTime(), town).isPresent(), "the meeting is held");
                    member.moveTo(chapel.getX() + 0.5, chapel.getY(), chapel.getZ() + 0.5);
                    kneeler.moveTo(chapel.getX() + 1.5, chapel.getY(), chapel.getZ() + 0.5);
                    helper.assertFalse(VigilMeetings.maybeTell(level, kneeler, town, g), "a stranger is told nothing");
                    OrderLineAdapter.completeBeat(kneeler, VigilHooks.VIGIL, "letter", null);
                    helper.assertTrue(CoreFactionHooks.rank(kneeler, VigilHooks.VIGIL) > 0, "the letter beat makes a Kneeler");
                    helper.assertTrue(VigilMeetings.maybeTell(level, kneeler, town, g), "a Kneeler at the meeting is told");
                    helper.assertFalse(VigilMeetings.maybeTell(level, kneeler, town, g), "once per meeting");
                })
                .thenExecute(() -> {
                    Gatherings.end(town.settlement.id);
                    TownClock.remove(clock);
                })
                .thenSucceed();
    }

    @GameTest(template = "empty")
    public static void theChargeEndingBringsTheArchonsOffer(GameTestHelper helper) {
        ServerPlayer ringer = MockPlayers.join(helper, "vigil_ringer");
        FoundryData flags = FoundryData.get(helper.getLevel().getServer());
        boolean fired = flags.hasFlag(CannonShot.FLAG);
        flags.clearFlag(CannonShot.FLAG);
        helper.assertTrue(OrderLineAdapter.completeBeat(ringer, VigilHooks.VIGIL, ArchonOffer.BEAT, ArchonOffer.CHARGE),
                "the shot beat completes with the charge ending");
        helper.assertTrue(OrderLineAdapter.ending(ringer, VigilHooks.VIGIL, ArchonOffer.BEAT)
                .filter(ArchonOffer.CHARGE::equals).isPresent(), "the ending is kept");
        helper.assertFalse(ArchonOffer.offer(ringer), "no offer before the Cannon fires");
        flags.setFlag(CannonShot.FLAG);
        helper.assertTrue(ArchonOffer.offer(ringer), "the Archon writes once it has fired");
        helper.assertFalse(ArchonOffer.offer(ringer), "and only once");
        if (!fired) flags.clearFlag(CannonShot.FLAG);
        helper.succeed();
    }
}
