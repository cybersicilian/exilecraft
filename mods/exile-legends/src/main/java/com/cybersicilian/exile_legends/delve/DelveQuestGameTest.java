package com.cybersicilian.exile_legends.delve;

import com.cybersicilian.exile.rules.realm.event.RealmEvent.Death;
import com.cybersicilian.exile.rules.realm.model.Ids;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.story.ActBand;
import com.cybersicilian.exile.rules.story.Deed;
import com.cybersicilian.exile.rules.story.Ref;
import com.cybersicilian.exile.rules.story.delve.Delve;
import com.cybersicilian.exile.rules.story.delve.DelveLayout;
import com.cybersicilian.exile.rules.story.delve.Layouts;
import com.cybersicilian.exile.rules.story.delve.Restless;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.delve.DelveQuestData.Quest;
import com.cybersicilian.exile_legends.delve.DelveQuestData.Road;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #2391 in a dev world: a delve's Skald quest ({@code restless_dead}) casts from its {@link DelvePlanned}, anchors its
 * beats to its threshold, story, burial and hoard rooms, advances through each room box, and ends cleanly on both roads
 * ({@link Deed.Kind#DEAD_LAID} and {@link Deed.Kind#SITE_PLUNDERED}).
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DelveQuestGameTest {
    private static final int SITE_REST = -23911;
    private static final int SITE_PLUNDER = -23912;

    private DelveQuestGameTest() {}

    @GameTest(template = "empty")
    public static void bothRoadsEndWithTheirDeeds(GameTestHelper h) {
        ServerLevel interior = h.getLevel().getServer().getLevel(DelvePlots.DIMENSION);
        if (interior == null) {
            h.fail("no delves dimension");
            return;
        }
        ServerPlayer player = FakePlayerFactory.get(interior, new GameProfile(UUID.randomUUID(), "exile_test_2391"));
        // The GameTest server keeps its world between runs (#1022), and a quest is saved with it: from the second run
        // on, start() handed back the first run's quest, its road already taken, and "rest road completes" failed
        // (reruns of 2026-12-14). The two sites start with no quest, and leave none behind.
        DelveQuestData quests = DelveQuestData.get(interior.getServer());
        Runnable forget = () -> {
            if (quests.all().removeIf(q -> q.site == SITE_REST || q.site == SITE_PLUNDER)) quests.markChanged();
        };
        forget.run();

        // Road 1: lay the dead to rest -> DEAD_LAID
        DelvePlanned restPlan = crypt(SITE_REST);
        DelveLayout restLayout = Layouts.lay(restPlan.delve(), 2391L);
        Quest qRest = DelveQuests.start(interior, restPlan, restLayout, player);
        h.assertTrue(qRest.thresholdRoom == 0 && qRest.storyRoom == 1 && qRest.burialRoom == 2 && qRest.hoardRoom == 3,
                "roles anchor to threshold, story, burial and hoard rooms");
        h.assertTrue("Hrolf".equals(qRest.deadName), "dead role cast from DelvePlanned names");
        h.assertTrue(qRest.hasPrize(), "optional prize cast from Lost content");
        DelveQuests.stepRoom(interior, player, qRest, 0);
        DelveQuests.stepRoom(interior, player, qRest, 1);
        DelveQuests.stepRoom(interior, player, qRest, 2);
        h.assertTrue(qRest.thresholdSeen() && qRest.storySeen() && qRest.burialSeen(), "all three room beats played");
        h.assertTrue(DelveQuests.layToRest(interior, player, SITE_REST), "rest road completes (the quest on the books "
                + quests.of(SITE_REST).map(q -> "is this one " + (q == qRest) + ", its road " + q.road()).orElse("is missing") + ")");
        h.assertTrue(qRest.road() == Road.REST && qRest.deed().equals(Optional.of(Deed.Kind.DEAD_LAID)),
                "rest road records DEAD_LAID");

        // Road 2: slay the dead and take the hoard -> SITE_PLUNDERED
        DelvePlanned plunderPlan = crypt(SITE_PLUNDER);
        DelveLayout plunderLayout = Layouts.lay(plunderPlan.delve(), 2392L);
        Quest qPlunder = DelveQuests.start(interior, plunderPlan, plunderLayout, player);
        DelveQuests.stepRoom(interior, player, qPlunder, 0);
        DelveQuests.stepRoom(interior, player, qPlunder, 1);
        DelveQuests.stepRoom(interior, player, qPlunder, 2);
        h.assertTrue(DelveQuests.plunder(interior, player, SITE_PLUNDER), "plunder road completes");
        h.assertTrue(qPlunder.road() == Road.PLUNDER && qPlunder.deed().equals(Optional.of(Deed.Kind.SITE_PLUNDERED)),
                "plunder road records SITE_PLUNDERED");
        forget.run();
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void theSecondReaderFindsHistoryButNotASecondDeed(GameTestHelper h) {
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        DelveQuestData saved = new DelveQuestData();
        Quest q = saved.put(new Quest(SITE_REST, 0, 1, 2, 3, "The Ford", "Ulf", "the flood",
                "The quay fell", "Hrolf", Restless.Wrath.UNEASY, -1, "", 4));
        h.assertTrue(q.readings.enter(a, q, 1, false) == DelveReadings.STORY, "first account");
        h.assertTrue(q.readings.enter(a, q, 1, true) == 0, "one account on returning");
        h.assertTrue(q.readings.enter(b, q, 1, false) == DelveReadings.STORY, "the other reader");
        h.assertTrue(q.readings.enter(b, q, 2, true) == (DelveReadings.BURIAL | DelveReadings.KIN), "kin first");
        h.assertTrue(q.readings.enter(a, q, 2, false) == DelveReadings.BURIAL, "no hint from another reader");
        h.assertTrue(q.readings.enter(a, q, 2, true) == DelveReadings.KIN, "newly eligible, only the hint");
        // A traveller can pass the burial room after a kill but before the party has reached the hoard.
        UUID third = UUID.randomUUID();
        q.deadSlain = true;
        h.assertTrue(q.readings.enter(third, q, 2, true) == DelveReadings.PENDING, "interim silence, never a kin offer");
        Quest pending = DelveQuestData.load(saved.save(new CompoundTag(), h.getLevel().registryAccess()),
                h.getLevel().registryAccess()).of(SITE_REST).orElseThrow();
        h.assertTrue(pending.readings.enter(third, pending, 2, true) == 0, "interim visit survives reload");
        pending.road = Road.PLUNDER;
        pending.deed = Deed.Kind.SITE_PLUNDERED;
        h.assertTrue(pending.readings.enter(third, pending, 2, true) == DelveReadings.AFTER, "learn the actual outcome");
        h.assertTrue(pending.readings.enter(third, pending, 2, true) == 0, "outcome shown once");
        q.deadSlain = false;
        q.storySeen = true;
        q.road = Road.REST;
        q.deed = Deed.Kind.DEAD_LAID;
        var registries = h.getLevel().registryAccess();
        CompoundTag snapshot = saved.save(new CompoundTag(), registries);
        Quest restored = DelveQuestData.load(snapshot, registries).of(SITE_REST).orElseThrow();
        h.assertTrue(restored.readings.enter(b, restored, 1, false) == 0, "reading survived reload");
        h.assertTrue(restored.readings.enter(b, restored, 2, true) == DelveReadings.AFTER, "no call to the dead");
        h.assertTrue(restored.readings.enter(b, restored, 2, true) == 0, "one farewell");
        snapshot.getList("quests", Tag.TAG_COMPOUND).getCompound(0).remove("readings");
        Quest legacy = DelveQuestData.load(snapshot, registries).of(SITE_REST).orElseThrow();
        h.assertTrue(legacy.storySeen() && legacy.readings.enter(a, legacy, 1, false) == DelveReadings.STORY,
                "a legacy summary does not speak on the reader's behalf");
        h.assertTrue(legacy.readings.enter(a, legacy, 2, true) == DelveReadings.AFTER && !legacy.open()
                && legacy.deed().equals(Optional.of(Deed.Kind.DEAD_LAID)), "no second settlement");
        h.succeed();
    }

    private static DelvePlanned crypt(int site) {
        Ref.PersonRef hrolf = new Ref.PersonRef(new Ids.PersonId(9101));
        Ref.ArtifactRef blade = new Ref.ArtifactRef(new Ids.ArtifactId(9201));
        Delve.Content.Grave grave = new Delve.Content.Grave(hrolf, Death.WAR, 2L);
        List<Delve.Room> rooms = List.of(
                new Delve.Room(0, Delve.Room.Kind.THRESHOLD, 0, Delve.Room.Size.MEDIUM,
                        List.of(new Delve.Content.Scar(Delve.Wound.RAVAGED, 1L))),
                new Delve.Room(1, Delve.Room.Kind.STORY, 1, Delve.Room.Size.SMALL,
                        List.of(new Delve.Content.Telling(List.of(1L, 2L)))),
                new Delve.Room(2, Delve.Room.Kind.BURIAL, 2, Delve.Room.Size.MEDIUM, List.of(grave)),
                new Delve.Room(3, Delve.Room.Kind.HOARD, 3, Delve.Room.Size.SMALL,
                        List.of(new Delve.Content.Lost(blade, 3L))));
        Delve d = new Delve(new Ref.SiteRef(new Ids.SiteId(site)), Site.Kind.TOMB, Delve.Shell.CRYPT,
                new Ids.CultureId("hollowed"), Delve.Decay.OLD, 60, new ActBand(1, 3), rooms,
                List.of(new Delve.Passage(0, 1), new Delve.Passage(1, 2), new Delve.Passage(2, 3)));
        List<Restless.Risen> risen = List.of(
                new Restless.Risen(hrolf, Death.WAR, 2, Restless.Wrath.VENGEFUL, 2L));
        return new DelvePlanned(d, 0, 0,
                Map.of(9101L, "Hrolf"),
                Map.of(1L, "The keep fell in the winter sack", 2L, "Hrolf fell defending the undercroft"),
                risen, List.of());
    }
}
