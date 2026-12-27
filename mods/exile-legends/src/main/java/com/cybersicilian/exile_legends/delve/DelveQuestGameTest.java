package com.cybersicilian.exile_legends.delve;

import com.cybersicilian.exile.rules.realm.event.RealmEvent.Death;
import com.cybersicilian.exile.rules.realm.model.Artifact;
import com.cybersicilian.exile.rules.realm.model.Ids;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.story.ActBand;
import com.cybersicilian.exile.rules.story.Deed;
import com.cybersicilian.exile.rules.story.Ref;
import com.cybersicilian.exile.rules.story.delve.Delve;
import com.cybersicilian.exile.rules.story.delve.DelveLayout;
import com.cybersicilian.exile.rules.story.delve.Goods;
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
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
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
        h.assertTrue(!DelveQuests.plunder(interior, player, SITE_PLUNDER) && !qPlunder.deadSlain(),
                "calling the road cannot kill its guardians");
        player.getInventory().clearContent();
        qPlunder.deadSlain = true;
        h.assertTrue(!DelveQuests.layToRest(interior, player, SITE_PLUNDER), "no ritual after the last death");
        h.assertTrue(!DelveQuests.stepRoom(interior, player, qPlunder, 3) && qPlunder.open(),
                "walking to the coffer did the deed");
        ItemStack wrong = new ItemStack(Items.PAPER);
        CustomData.update(DataComponents.CUSTOM_DATA, wrong, tag -> tag.putInt(DelveGoods.HEIRLOOM, 9202));
        player.getInventory().setItem(0, wrong);
        h.assertTrue(!DelveQuests.stepRoom(interior, player, qPlunder, 3), "another site's heirloom counted");
        ItemStack prize = DelveGoods.of(interior, player.blockPosition(), plunderPlan,
                plunderPlan.goods().getFirst().source()).getFirst();
        player.getInventory().setItem(0, prize);
        h.assertTrue(!DelveQuests.stepRoom(interior, player, qPlunder, 2), "claimed outside the hoard");
        h.assertTrue(DelveQuests.stepRoom(interior, player, qPlunder, 3), "recovery finishes in the same room");
        h.assertTrue(!DelveQuests.stepRoom(interior, player, qPlunder, 3) && DelveGoods.carries(player, 9201),
                "a second settlement or a consumed heirloom");
        long today = interior.getServer().overworld().getDayTime() / 24000L;
        Quest late = quests.put(earlier(SITE_PLUNDER, today - 30));
        late.deadSlain = true;
        h.assertTrue(!DelveQuests.stepRoom(interior, player, late, 3) && late.road() == Road.LAPSED
                && late.deed().isEmpty() && DelveGoods.carries(player, 9201), "claim before the expiry sweep");
        Quest expired = quests.put(earlier(SITE_REST, today - 30));
        h.assertTrue(!DelveQuests.layToRest(interior, player, SITE_REST) && expired.road() == Road.LAPSED
                && expired.deed().isEmpty(), "a late ritual gave a key");
        player.getInventory().clearContent();
        h.assertTrue(qPlunder.road() == Road.PLUNDER && qPlunder.deed().equals(Optional.of(Deed.Kind.SITE_PLUNDERED)),
                "plunder road records SITE_PLUNDERED");
        Quest older = quests.put(earlier(SITE_REST, today - 29));
        UUID reader = UUID.randomUUID();
        older.readings.enter(reader, older, 1, false);
        older.deadSlain = true;
        // A real loss leaves the requirement in place even when nobody carries the heirloom.
        h.assertTrue(DelveQuests.start(interior, restPlan, restLayout, player) == older
                && older.hasPrize() && older.open(), "a missing item waived the quest");
        var unstocked = new DelvePlanned(restPlan.delve(), 0, 0, restPlan.names(), restPlan.lines(),
                restPlan.risen(), List.of());
        Quest fixed = DelveQuests.start(interior, unstocked, restLayout, player);
        h.assertTrue(!fixed.hasPrize() && fixed.startedDay == older.startedDay && fixed.deadSlain()
                && fixed.readings.enter(reader, fixed, 1, true) == 0, "legacy repair lost a witness or changed the day");
        h.assertTrue(!DelveQuests.stepRoom(interior, player, older, 3)
                && DelveQuests.stepRoom(interior, player, fixed, 3), "stale or impossible prize settled");
        h.assertTrue(DelveQuests.start(interior, restPlan, restLayout, player) == fixed
                && fixed.road() == Road.PLUNDER, "the new plan reopened a settled road");
        forget.run();
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void theSecondReaderFindsHistoryButNotASecondDeed(GameTestHelper h) {
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        DelveQuestData saved = new DelveQuestData();
        Quest q = saved.put(new Quest(SITE_REST, 0, 1, 2, 3, "The Ford", "Ulf", "the flood",
                "The quay fell", "Hrolf", Restless.Wrath.UNEASY, 9201, "", 4));
        UUID observer = UUID.randomUUID();
        h.assertTrue(!q.readings.visit(observer) && !q.readings.returned(observer), "visitor allowed recall on entry");
        h.assertTrue(q.readings.visit(observer) && q.readings.lines(observer) == 0, "a return invented a memory");
        h.assertTrue(q.readings.enter(a, q, 1, false) == DelveReadings.STORY, "first account");
        h.assertTrue(q.readings.visit(a) && !q.readings.returned(b), "a prior reading belongs to its own visitor");
        h.assertTrue(q.readings.enter(a, q, 1, true) == 0, "one account on returning");
        h.assertTrue(q.readings.enter(b, q, 1, false) == DelveReadings.STORY, "the other reader");
        h.assertTrue(q.readings.enter(b, q, 2, true) == (DelveReadings.BURIAL | DelveReadings.KIN), "kin first");
        h.assertTrue(q.readings.enter(a, q, 2, false) == DelveReadings.BURIAL, "no hint from another reader");
        h.assertTrue(q.readings.enter(a, q, 2, true) == DelveReadings.KIN, "newly eligible, only the hint");
        // A traveller can pass the burial room after a kill but before the party has reached the hoard.
        UUID third = UUID.randomUUID();
        q.deadSlain = true;
        h.assertTrue(q.readings.enter(third, q, 2, true) == DelveReadings.PENDING, "interim silence, never a kin offer");
        h.assertTrue(q.readings.enter(a, q, 3, false) == DelveReadings.HOARD, "the first reader learns the prize");
        Quest pending = DelveQuestData.load(saved.save(new CompoundTag(), h.getLevel().registryAccess()),
                h.getLevel().registryAccess()).of(SITE_REST).orElseThrow();
        h.assertTrue(pending.readings.enter(third, pending, 2, true) == 0, "interim visit survives reload");
        h.assertTrue(pending.readings.enter(a, pending, 3, true) == 0, "prize hint survives reload");
        h.assertTrue(pending.readings.returned(a) && pending.readings.returned(observer)
                && pending.readings.lines(observer) == 0, "return or empty history lost on reload");
        h.assertTrue(pending.readings.sharedLines() == DelveReadings.STORY
                && pending.readings.lines(third) == DelveReadings.PENDING
                && (pending.readings.lines(a) & DelveReadings.HOARD) != 0, "kin, hoard or aftermath leaked into a shared account");
        var commands = new com.mojang.brigadier.CommandDispatcher<net.minecraft.commands.CommandSourceStack>();
        DelveReturn.register(commands);
        for (String kind : new String[]{"personal", "shared"}) {
            var path = commands.findNode(java.util.List.of("delve_return", "site", "actor", "token", kind));
            var click = DelveReturn.choice(kind, pending, a).getStyle().getClickEvent();
            h.assertTrue(path != null && path.getCommand() != null && click != null
                    && click.getValue().equals("/delve_return " + SITE_REST + " " + a + " " + pending.recallToken + " " + kind),
                    "a return choice no longer addresses its own command");
            var parsed = commands.parse(click.getValue().substring(1),
                    h.getLevel().getServer().createCommandSourceStack());
            h.assertTrue(!parsed.getReader().canRead() && parsed.getContext().getCommand() == path.getCommand(),
                    "click did not parse to the selected return action");
        }
        h.assertTrue(DelveReturn.account(pending, SITE_REST, b, true).isEmpty()
                && DelveReturn.account(pending, SITE_REST + 1, a, false).isEmpty()
                && DelveReturn.account(null, SITE_REST, a, false).isEmpty(), "ineligible return got an account");
        var shared = DelveReturn.account(pending, SITE_REST, observer, true);
        var alone = DelveReturn.account(pending, SITE_REST, observer, false);
        var learned = DelveReturn.account(pending, SITE_REST, a, false);
        var familiar = DelveReturn.account(pending, SITE_REST, a, true);
        h.assertTrue(shared.size() == 3 && shared.get(1).equals(net.minecraft.network.chat.Component.translatable(
                        "exile_legends.delve.return.others_saw"))
                && familiar.get(1).equals(net.minecraft.network.chat.Component.translatable(
                        "exile_legends.delve.return.previously_seen"))
                && shared.get(2).equals(familiar.get(2)), "public familiarity or privacy");
        h.assertTrue(shared.get(2).equals(net.minecraft.network.chat.Component.translatable(
                        "exile_legends.delve.story.told", pending.keeper, pending.storyLine)),
                "private evidence entered a public account");
        h.assertTrue(DelveReturn.validChoice(pending, a, a.toString(), pending.recallToken.toString())
                && !DelveReturn.validChoice(pending, b, a.toString(), pending.recallToken.toString())
                && !DelveReturn.validChoice(q, a, a.toString(), pending.recallToken.toString()),
                "old choice followed another character or site instance");
        h.assertTrue(alone.size() == 2 && alone.get(1).equals(net.minecraft.network.chat.Component.translatable(
                        "exile_legends.delve.return.witness"))
                && learned.size() == 5 && learned.getLast().equals(net.minecraft.network.chat.Component.translatable(
                        "exile_legends.delve.return.hoard"))
                && pending.readings.lines(observer) == 0, "personal account invented or forgot a discovery");
        h.assertTrue(pending.readings.enter(b, pending, 3, false) == DelveReadings.HOARD, "private hint");
        pending.road = Road.PLUNDER;
        h.assertTrue(pending.readings.enter(third, pending, 3, true) == 0, "no stale offer after settlement");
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

    private static Quest earlier(int site, long day) {
        return new Quest(site, 0, 1, 2, 3, "The Ford", "Ulf", "the flood", "The quay fell", "Hrolf",
                Restless.Wrath.UNEASY, 9201, "", day);
    }

    private static DelvePlanned crypt(int site) {
        Ref.PersonRef hrolf = new Ref.PersonRef(new Ids.PersonId(9101));
        Ref.ArtifactRef blade = new Ref.ArtifactRef(new Ids.ArtifactId(9201));
        Delve.Content.Lost lost = new Delve.Content.Lost(blade, 3L);
        Delve.Content.Grave grave = new Delve.Content.Grave(hrolf, Death.WAR, 2L);
        List<Delve.Room> rooms = List.of(
                new Delve.Room(0, Delve.Room.Kind.THRESHOLD, 0, Delve.Room.Size.MEDIUM,
                        List.of(new Delve.Content.Scar(Delve.Wound.RAVAGED, 1L))),
                new Delve.Room(1, Delve.Room.Kind.STORY, 1, Delve.Room.Size.SMALL,
                        List.of(new Delve.Content.Telling(List.of(1L, 2L)))),
                new Delve.Room(2, Delve.Room.Kind.BURIAL, 2, Delve.Room.Size.MEDIUM, List.of(grave)),
                new Delve.Room(3, Delve.Room.Kind.HOARD, 3, Delve.Room.Size.SMALL,
                        List.of(lost)));
        Delve d = new Delve(new Ref.SiteRef(new Ids.SiteId(site)), Site.Kind.TOMB, Delve.Shell.CRYPT,
                new Ids.CultureId("hollowed"), Delve.Decay.OLD, 60, new ActBand(1, 3), rooms,
                List.of(new Delve.Passage(0, 1), new Delve.Passage(1, 2), new Delve.Passage(2, 3)));
        List<Restless.Risen> risen = List.of(
                new Restless.Risen(hrolf, Death.WAR, 2, Restless.Wrath.VENGEFUL, 2L));
        return new DelvePlanned(d, 0, 0,
                Map.of(9101L, "Hrolf"),
                Map.of(1L, "The keep fell in the winter sack", 2L, "Hrolf fell defending the undercroft"),
                risen, List.of(new Goods.Good(lost, Goods.Kind.HEIRLOOM, new Ids.CultureId("hollowed"),
                        Optional.empty(), false, 1, Optional.of(new Goods.Heirloom(blade, Artifact.Form.BLADE, "iron")))));
    }
}
