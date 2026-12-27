package com.cybersicilian.exile_legends.talk;

import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.BuildAsks;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Talk;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.tongue.Tongues;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.folk.FolkData;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Real speakers, loaded scripts, two listeners and the same one-use buttons the town box sends. */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class NeighbourTalkGameTest {
    private static final String KEY = "exile_legends.neighbours.";

    private NeighbourTalkGameTest() {}

    private static String key(Component c) {
        return c.getContents() instanceof TranslatableContents tr ? tr.getKey() : "";
    }

    private record Box(ServerPlayer p, TownspersonEntity speaker, Component line, List<Talk.Option> rows) {
        String id(String label) {
            return rows.stream().filter(o -> key(o.label()).equals(KEY + label)).findFirst()
                    .orElseThrow(() -> new IllegalStateException("missing " + label + " in " + rows)).id();
        }

        Box press(String button) { return select(p, speaker, id(button)); }
        boolean says(String message) { return key(line).equals(KEY + message); }
    }

    private static Box select(ServerPlayer p, TownspersonEntity e, String id) {
        var topic = TalkActions.IN_BOX;
        Component answer = topic.answer(p, e, id).orElseThrow();
        List<Talk.Option> rows = topic.follow(p, e, id).orElse(List.of());
        Talk.open(p, e, answer, rows);
        return new Box(p, e, answer, rows);
    }

    private static Box menu(ServerPlayer p, TownspersonEntity e) {
        var topic = TalkActions.IN_BOX;
        var town = topic.options(p, e).stream().filter(o -> o.id().equals("legends.town")).findFirst().orElseThrow();
        return select(p, e, town.id());
    }

    @FunctionalInterface
    private interface Check {
        String run(ServerPlayer owner, ServerPlayer visitor, SettlementData.Town town, TownspersonEntity e, Townsperson who);
    }

    private static void atFarm(GameTestHelper h, Check check) {
        ServerPlayer owner = MockPlayers.join(h, "farm_owner");
        ServerPlayer visitor = MockPlayers.join(h, "farm_visitor");
        MockPlayers.check(h, List.of(owner, visitor), () -> {
            var level = h.getLevel();
            var data = SettlementData.get(level.getServer());
            BlockPos at = h.absolutePos(new BlockPos(2, 2, 2));
            var body = Objects.requireNonNull(CommonsRegistries.TOWNSPERSON.get().create(level));
            var who = new Townsperson(UUID.randomUUID(), null);
            var town = data.found(level, at, "The Ford");
            try {
                town.charteredBy = Characters.id(owner);
                town.settlement.people.add(who);
                town.settlement.homeTongue = "hedge";
                who.birthTongue = "hedge";
                who.profession = "farmer";
                who.commonFluency = 1;
                body.setUUID(who.id);
                body.setHome(at);
                body.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, 0, 0);
                if (!level.addFreshEntity(body)) return "could not put a farmer in the test town";
                owner.moveTo(body.position());
                visitor.moveTo(body.position());
                return check.run(owner, visitor, town, body, who);
            } finally {
                body.discard();
                FolkData.get(level.getServer()).folk.remove(who.id);
                data.forget(town.settlement.id);
            }
        });
    }

    @GameTest(template = "empty", batch = "legends_neighbours")
    public static void personalStories(GameTestHelper h) {
        atFarm(h, (p, visitor, home, e, who) -> {
            UUID me = Characters.id(p);
            who.relationships.put(me, 0);
            Box first = menu(p, e).press("personal.ask").press("farmer.ask_story_seed");
            String id = first.id("farmer.ask_story_seed_a");
            if (!select(p, e, id).says("personal.pause")) return "missing next-day invitation";
            int earned = who.relationship(me);
            if (earned < 3) return "no rapport";
            select(p, e, id);
            if (who.relationship(me) != earned) return "replay";
            if (!menu(visitor, e).press("personal.ask").press("farmer.ask_story_seed")
                    .says("farmer.story_seed")) return "shared memory";
            var ctx = TalkActions.ctx(p, e).orElseThrow();
            if (!ctx.folk().stories.visit(me, "farmer", "story_crow_b", ctx.day() - 1, false)
                    .orElseThrow().commit()) return "failed to seed yesterday";
            var later = menu(p, e).press("personal.ready").press("personal.return");
            if (!later.says("farmer.story_crow_b_later")) return "wrong path";
            var end = later.press("farmer.ask_story_crow_b_kind");
            if (who.relationship(me) < earned + 3 || !end.says("farmer.story_crow_b_kind")) return "ending";
            int total = who.relationship(me);
            if (!menu(p, e).press("personal.ask").press("personal.done").says("farmer.story_crow_b_kind")
                    || total != who.relationship(me)) return "recall changed regard";
            return null;
        });
    }

    @GameTest(template = "empty", batch = "legends_neighbours")
    public static void firstVisitFriendAndLanguage(GameTestHelper h) {
        atFarm(h, (p, visitor, home, e, who) -> {
            Box farmer = menu(p, e).press("work.ask");
            if (!farmer.says("farmer.first") || !farmer.press("farmer.ask_topic_1").press("farmer.ask_more_1")
                    .says("farmer.more_1")) return "question and follow-up";
            if (!menu(p, e).press("work.ask").says("farmer.again")) return "heard memory";
            who.relationships.put(Characters.id(p), Relationship.Level.FRIENDLY.from);
            if (!menu(p, e).press("work.ask").says("farmer.friend")) return "regard";
            if (!menu(visitor, e).press("work.ask").says("farmer.first")) return "second listener inherited the first greeting";
            Box hearing = menu(p, e).press("speech.ask").press("speech.try");
            String grain = Tongues.get("hedge").orElseThrow().word("grain");
            if (!hearing.line().getString().contains(grain) || !hearing.press("word.farmer").says("speech.right"))
                return "the word taught must be in the sentence";
            Box wrong = menu(p, e).press("speech.ask").press("speech.try");
            var distractor = wrong.rows().stream().filter(o -> key(o.label()).startsWith(KEY + "word.")
                    && !key(o.label()).equals(KEY + "word.farmer")).findFirst().orElseThrow();
            if (!select(p, e, distractor.id()).says("speech.wrong")) return "wrong choice must get a gloss";
            String stale = menu(p, e).press("speech.ask").id("speech.try");
            who.birthTongue = "tide";
            if (!select(p, e, stale).says("changed")) return "used a stale tongue";
            String job = menu(p, e).id("work.ask");
            who.profession = "smith";
            if (!select(p, e, job).says("changed")) return "used a stale trade";
            who.grownOn = home.settlement.day + 1;
            return NeighbourTalk.open(p, e).isEmpty() ? null : "a child opened the management menu";
        });
    }

    @GameTest(template = "empty", batch = "legends_neighbours")
    public static void roomBeforeFoodAndOneHouseholdOrder(GameTestHelper h) {
        atFarm(h, (owner, visitor, home, e, who) -> {
            Settlement s = home.settlement;
            s.freeBeds = 4;
            if (!menu(owner, e).press("growth.ask").press("recruit.ask").says("recruit.bed")) return "a bed became a room";
            s.tier = Tier.VILLAGE;
            Box examples = menu(owner, e).press("growth.ask").press("feature.ask");
            if (!examples.says("feature.examples") && !examples.says("feature.empty")) return "building advice";
            String stale = menu(owner, e).press("growth.ask").id("feature.ask");
            s.features.addAll(Tier.TOWN.features);
            if (!select(owner, e, stale).says("changed")) return "reported a mill that is already there";
            s.tier = Tier.HAMLET;
            s.features.clear();
            s.freeBedrooms = 1;
            s.workSites.add("scribe");
            if (!menu(owner, e).press("growth.ask").press("recruit.ask").says("recruit.site")) return "open work site";
            var grain = DailyTick.goods.get("grain").orElseThrow();
            Box read = menu(visitor, e).press("stores.ask").press("stores.row");
            if (read.rows().stream().anyMatch(o -> key(o.label()).equals(KEY + "stores.stop")))
                return "visitor offered an export order";
            if (!read.press("stores.producer").says("jobs.room")) return "shortage did not lead to the work room";
            Box floor = menu(owner, e).press("stores.ask").press("stores.row").press("stores.keep");
            if (s.keep(grain) != TownSteward.reserve(s, grain) || !floor.says("stores.floor")) return "no keep";
            String old = floor.id("stores.stop");
            s.setKeep(grain.id(), 0);
            if (!select(owner, e, old).says("changed") || s.keep(grain) != 0) return "overwrote a more recent order";
            String denied = menu(owner, e).press("stores.ask").press("stores.row").id("stores.stop");
            home.charteredBy = null;
            if (!select(owner, e, denied).says("changed") || s.keep(grain) != 0) return "charter changed";
            home.charteredBy = Characters.id(owner);
            Box held = menu(owner, e).press("stores.ask").press("stores.row").press("stores.stop");
            if (s.keep(grain) != Settlement.KEEP_ALL || !held.press("stores.free").says("stores.normal")
                    || s.keep(grain) != 0) return "hold and release";
            return null;
        });
    }

    @GameTest(template = "empty", batch = "legends_neighbours")
    public static void twoClientsOneBuildingOrder(GameTestHelper h) {
        atFarm(h, (first, second, home, e, who) -> {
            var wanted = BuildAsks.wanted;
            var receive = BuildAsks.receive;
            int[] need = {3};
            try {
                var market = home.settlement.market;
                market.addTreasury(10_000 - market.treasury());
                BuildAsks.wanted = (l, t) -> t == home ? Map.of(Items.STICK, need[0]) : wanted.apply(l, t);
                BuildAsks.receive = (l, t, i, amount, simulate) -> {
                    if (t != home) return receive.accept(l, t, i, amount, simulate);
                    int n = Math.min(need[0], amount);
                    if (!simulate) need[0] -= n;
                    return n;
                };
                for (var p : List.of(first, second)) {
                    p.getInventory().clearContent();
                    p.getInventory().setItem(0, new ItemStack(Items.STICK, 5));
                }
                long money = Purse.balance(first);
                long due = 3 * BuildAsks.postings(first, home).getFirst().each();
                String a = menu(first, e).press("build.ask").press("build.row").id("build.sell");
                String b = menu(second, e).press("build.ask").press("build.row").id("build.sell");
                if (need[0] != 3 || Purse.balance(first) != money || market.treasury() != 10_000)
                    return "inspection sold a load";
                if (!select(first, e, a).says("build.paid") || need[0] != 0 || Purse.balance(first) != money + due
                        || market.treasury() != 10_000 - due || first.getInventory().countItem(Items.STICK) != 2)
                    return "confirmed load or payment";
                if (!select(first, e, a).says("changed") || !select(second, e, b).says("build.changed")
                        || second.getInventory().countItem(Items.STICK) != 5 || market.treasury() != 10_000 - due)
                    return "replayed or competing sale";
                return null;
            } finally {
                BuildAsks.wanted = wanted;
                BuildAsks.receive = receive;
            }
        });
    }
}
