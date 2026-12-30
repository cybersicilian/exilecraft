package com.cybersicilian.exile_legends.chronicle;

import static com.cybersicilian.exile_core.api.MockPlayers.check;
import static com.cybersicilian.exile_core.api.MockPlayers.join;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.annals.Event;
import com.cybersicilian.exile.rules.annals.Recall;
import com.cybersicilian.exile.rules.annals.Timeline;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.history.Annals;
import com.cybersicilian.exile_core.history.History;
import com.cybersicilian.exile_core.ledger.HistoryPage;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The History skill's unlocks and perks (docs/history-skill.md), each acting: Footnote and Deep Reading turn the ground's
 * glimpses into knowledge, Word of the World carries a major event across the world, Ground Sense doubles the reach,
 * Annalist the Chronicle's lines a day, Lecture shares what is learned, Gaps in the Record and Cold Trail fill the page,
 * and Oral History's tale is learned. Events are recorded before the players join, so nobody witnesses them.
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HistoryPerksGameTest {
    private HistoryPerksGameTest() {}


    private static ServerPlayer train(ServerPlayer p, BlockPos at, int level, String... perks) {
        String[] ids = new String[perks.length];
        for (int i = 0; i < perks.length; i++) ids[i] = History.SKILL + "." + perks[i];
        return MockPlayers.trained(p, at, Skill.require(History.SKILL), level, ids);
    }

    private static Chronicle.Entry old(GameTestHelper helper, BlockPos at, String town, boolean major) {
        return ChronicleData.record(helper.getLevel(), "town_founded", at, Map.of("town", town), List.of(), major);
    }

    private static Annals annals(ServerPlayer p) { return p.getData(History.ANNALS); }

    private static int known(ServerPlayer p) {
        int n = 0;
        for (Event e : ExileServices.chronicle().events(p.server)) if (annals(p).knows(e.id())) n++;
        return n;
    }

    @GameTest(template = "empty")
    public static void footnoteAndDeepReadingTellTheGroundWhole(GameTestHelper helper) {
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        Chronicle.Entry major = old(helper, at, "Greatwold", true), minor = old(helper, at, "Smallwick", false);
        ServerPlayer novice = join(helper, "hist_novice"), footnote = join(helper, "hist_footnote"), deep = join(helper, "hist_deep");
        check(helper, List.of(novice, footnote, deep), () -> {
            History.look(train(novice, at, 1), true);
            History.look(train(footnote, at, Recall.MAJOR_AT), true);
            History.look(train(deep, at, Recall.ANY_AT), true);
            if (annals(novice).knows(major.id()) || !annals(novice).glimpsed(major.id())) return "a novice should only glimpse a major event";
            Annals f = annals(footnote);
            if (!f.knows(major.id()) || f.knows(minor.id()) || !f.glimpsed(minor.id())) return "Footnote should tell a major event whole, a minor one not";
            return annals(deep).knows(major.id()) && annals(deep).knows(minor.id()) ? null : "Deep Reading should tell any event whole";
        });
    }

    @GameTest(template = "empty")
    public static void groundSenseReachesTwiceAsFar(GameTestHelper helper) {
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        Chronicle.Entry off = old(helper, at.offset(Recall.REACH + 12, 0, 0), "Farmere", false);
        ServerPlayer plain = join(helper, "hist_plain"), sense = join(helper, "hist_sense");
        check(helper, List.of(plain, sense), () -> {
            History.look(train(plain, at, 1), true);
            History.look(train(sense, at, 1, "ground_sense"), true);
            if (annals(plain).glimpsed(off.id())) return "the ground told of an event past its reach";
            History.look(train(plain,at,1,"ground_sense"),false);
            if (!annals(plain).glimpsed(off.id())) return "learning Ground Sense in place failed to extend the search";
            return annals(sense).glimpsed(off.id()) ? null : "Ground Sense didn't reach twice as far";
        });
    }

    @GameTest(template = "empty")
    public static void wordOfTheWorldCarriesAMajorEvent(GameTestHelper helper) {
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        ServerPlayer plain = join(helper, "hist_far_plain"), world = join(helper, "hist_far_world");
        check(helper, List.of(plain, world), () -> {
            train(plain, at, 1);
            train(world, at, Recall.WORD_AT);
            Chronicle.Entry far = old(helper, at.offset(6000, 0, 0), "Distant", true);
            if (annals(plain).knows(far.id())) return "a novice heard of a far event";
            return annals(world).knows(far.id()) ? null : "Word of the World didn't carry a major event";
        });
    }

    @GameTest(template = "empty")
    public static void annalistReadsTwiceAsManyLines(GameTestHelper helper) {
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        for (int i = 0; i < 3 * Recall.linesADay(1, true); i++) old(helper, at.offset(4000, 0, 40 * i), "Page" + i, false);
        ServerPlayer plain = join(helper, "hist_read_plain"), annalist = join(helper, "hist_read_annalist");
        check(helper, List.of(plain, annalist), () -> {
            train(plain, at, 1);
            train(annalist, at, 1, "annalist");
            int[] got = new int[2];
            List<ServerPlayer> readers = List.of(plain, annalist);
            for (int i = 0; i < 2; i++) {
                int before = known(readers.get(i));
                History.study(readers.get(i));
                got[i] = known(readers.get(i)) - before;
            }
            if (got[0] != Recall.linesADay(1, false)) return "a day's reading took in " + got[0] + " lines";
            if (got[1] != Recall.linesADay(1, true)) return "an Annalist's took in " + got[1];
            int again = known(plain);
            History.study(plain);
            return known(plain) == again ? null : "a second reading the same day taught more";
        });
    }

    @GameTest(template = "empty")
    public static void aLectureReachesThoseNear(GameTestHelper helper) {
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        Chronicle.Entry e = old(helper, at.offset(3000, 0, 0), "Lecturehall", false);
        ServerPlayer lecturer = join(helper, "hist_lecturer"), near = join(helper, "hist_listener"), far = join(helper, "hist_absent");
        check(helper, List.of(lecturer, near, far), () -> {
            train(lecturer, at, 1, "lecture");
            train(near, at.offset(4, 0, 0), 1);
            train(far, at.offset(40, 0, 0), 1);
            History.read(lecturer, e.id());
            if (!annals(near).knows(e.id())) return "a listener within 16 blocks learned nothing";
            return annals(far).knows(e.id()) ? "a player 40 blocks off heard the lecture" : null;
        });
    }

    @GameTest(template = "empty")
    public static void gapsAndColdTrailFillThePage(GameTestHelper helper) {
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        Chronicle.Entry near = old(helper, at.offset(10, 0, 0), "Trailend", false);
        old(helper, at.offset(5000, 0, 0), "Unfound", false);
        ServerPlayer novice = join(helper, "hist_page_novice"), trail = join(helper, "hist_page_trail");
        check(helper, List.of(novice, trail), () -> {
            History.look(train(novice, at, 1), true);
            History.look(train(trail, at, Recall.BLANKS_AT, "cold_trail"), true);
            HistoryPage plain = HistoryPage.read(HistoryPage.write(novice)), full = HistoryPage.read(HistoryPage.write(trail));
            if (blanks(plain) != 0) return "a novice's page shows blanks";
            if (blanks(full) <= 0) return "Gaps in the Record shows no blanks";
            if (plain.rows().stream().anyMatch(HistoryPage.Row::trail)) return "a trail without Cold Trail";
            boolean traced = full.rows().stream().anyMatch(r -> r.trail() && r.x() == near.x() && r.z() == near.z());
            return traced ? null : "Cold Trail didn't say where a glimpse lies: " + full.rows();
        });
    }

    @GameTest(template = "empty")
    public static void aTownspersonsTaleIsLearned(GameTestHelper helper) {
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        Chronicle.Entry e = old(helper, at.offset(30, 0, 0), "Talesend", true);
        ServerPlayer p = join(helper, "hist_tale");
        check(helper, List.of(p), () -> {
            train(p, at.offset(2000, 0, 0), 1, "oral_history");
            List<String> lines = new ArrayList<>();
            for (Optional<String> line = History.tale(p, at, Recall.HERE); line.isPresent(); line = History.tale(p, at, Recall.HERE)) {
                lines.add(line.get());   // the country round the town may hold more than this one tale
            }
            if (!annals(p).knows(e.id())) return "the tale wasn't learned";
            return lines.stream().anyMatch(l -> l.contains("Talesend")) ? null : "no tale of Talesend: " + lines;
        });
    }

    @GameTest(template = "empty")
    public static void aDatedRecordIsNotABuildingDate(GameTestHelper h) {
        var level = h.getLevel();
        var at = h.absolutePos(new BlockPos(1,2,1));
        var dim = level.dimension().location().toString();
        long past = ExileServices.chronicle().events(level.getServer()).stream()
                .filter(e -> e.within(dim,at.getX(),at.getZ(),24)).mapToLong(Event::dated).min().orElse(0) - 1;
        var inland = ChronicleData.recordOn(level.getServer(),past,"town_founded",dim,
                at.offset(24,0,0),Map.of("town","Realbrook"),List.of(),false);
        var beyond = ChronicleData.recordOn(level.getServer(),past-1,"town_founded",dim,
                at.offset(25,0,0),Map.of("town","Farbrook"),List.of(),false);
        var p = join(h,"stone_reader");
        check(h,List.of(p),() -> {
            train(p,at,1,"date_it");
            var result = com.cybersicilian.exile_core.history.SiteHistory.inspect(p,at).orElse("");
            return result.startsWith("Oldest local record") && result.contains("Realbrook")
                    && annals(p).knows(inland.id()) && !annals(p).knows(beyond.id()) ? null : "misdated masonry " + result;
        });
    }

    @GameTest(template = "empty")
    public static void onlyASuccessfulTaleUsesTheDay(GameTestHelper helper) {
        var at = helper.absolutePos(new BlockPos(1,2,1));
        var other = at.offset(0,0,4096);
        old(helper,at,"Firstmill",true);
        old(helper,other,"Secondmill",true);
        var p = join(helper,"oral_a");
        var q = join(helper,"oral_b");
        check(helper,List.of(p,q),() -> {
            train(p,at.offset(2000,0,0),1,"oral_history");
            train(q,at.offset(2001,0,0),1,"oral_history");
            if (History.oralHistory(p,at.offset(29999,0,0),0).isPresent()) return "an empty place had a tale";
            if (History.oralHistory(p,at,0).isEmpty()) return "an empty answer spent the allowance";
            var saved = annals(p).serializeNBT(p.registryAccess());
            var copy = new Annals();
            copy.deserializeNBT(p.registryAccess(),saved);
            p.setData(History.ANNALS,copy);
            if (History.oralHistory(p,other,0).isPresent()) return "switching towns or reloading reset the day";
            if (History.oralHistory(q,other,0).isEmpty()) return "another listener lost their own tale";
            return null;
        });
    }

    private static int blanks(HistoryPage page) {
        int n = 0;
        for (Timeline.Year y : page.world()) n += y.total() - y.known() - y.glimpsed();
        return n;
    }
}
