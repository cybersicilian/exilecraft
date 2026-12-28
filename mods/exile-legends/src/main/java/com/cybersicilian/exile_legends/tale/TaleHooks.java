package com.cybersicilian.exile_legends.tale;

import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.hints.GameplayDiscovery;
import com.cybersicilian.exile_legends.family.FamilyData;
import com.cybersicilian.exile_legends.family.FamilyTree;
import com.cybersicilian.exile_legends.folk.Folk;
import com.cybersicilian.exile_legends.folk.FolkData;
import com.cybersicilian.exile_legends.folk.FolkRules;
import com.cybersicilian.exile_legends.folk.FolkTraits;
import com.cybersicilian.exile_legends.folk.Memory;
import com.cybersicilian.exile_legends.folk.Tie;
import com.cybersicilian.exile_legends.folk.Towns;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;

/**
 * {@link Tale}s in the world. Called from what already happens to townsfolk ({@code FolkHooks}' day and deaths,
 * {@code BreakHooks}' fights, a letter answered), so nothing here ticks; each turn worth telling goes in the Chronicle,
 * which the books, the memorials and the storyteller read.
 */
public final class TaleHooks {
    private TaleHooks() {}

    static TaleRules.View view(MinecraftServer server, Settlement s, FolkData data, long day) {
        FamilyTree tree = FamilyData.get(server).tree;
        return new TaleRules.View(s, data.folk, FolkTraits.book(), DailyTick.professions,
                (x, y) -> tree.related(x, y) || tree.spouse(x).filter(y::equals).isPresent(), day);
    }

    /** The town's day, after its ties formed and its black moods were had. */
    public static void day(MinecraftServer server, SettlementData.Town town, FolkData data, FolkRules.DayResult result, long day) {
        Settlement s = town.settlement;
        TaleRules.View v = view(server, s, data, day);
        List<TaleRules.Turn> turns = new ArrayList<>();
        for (FolkRules.Black b : result.blackMoods()) {
            if (b.what() == FolkRules.BlackMood.QUARREL && b.target() != null) {
                TaleRules.atOdds(data.tales, v, b.who(), b.target(), "quarrel", "", 3).ifPresent(turns::add);
            }
        }
        turns.addAll(TaleRules.day(data.tales, v, result.ties(), new Random(s.id.getMostSignificantBits() ^ day * 0x7A1E)));
        tell(server, town, turns);
    }

    /** Two came to blows: that is a feud, if it wasn't one. */
    public static void fought(MinecraftServer server, SettlementData.Town town, UUID winner, UUID loser) {
        FolkData data = FolkData.get(server);
        TaleRules.atOdds(data.tales, view(server, town.settlement, data, Towns.day(server)), loser, winner, "blows", "", 5)
                .ifPresent(t -> tell(server, town, List.of(t)));
        data.setDirty();
    }

    /** Someone is off the town's ledger, dead, and their ties still stand: their tales, their apprentice, their children. */
    public static void died(MinecraftServer server, SettlementData.Town town, Townsperson dead, String how) {
        FolkData data = FolkData.get(server);
        Folk f = data.folk.get(dead.id);
        if (f == null) return;
        long day = Towns.day(server);
        Profession job = dead.profession == null ? null : DailyTick.professions.get(dead.profession);
        List<Tie> ties = List.copyOf(f.ties.values());
        tell(server, town, TaleRules.died(data.tales, view(server, town.settlement, data, day), dead.id, f.name, ties,
                how.startsWith("slain by"), job, job == null ? 0 : dead.level(job.skill()),
                new Random(dead.id.getLeastSignificantBits())));
        Kinships.orphans(server, town, data, f, ties, day);
        data.setDirty();
    }

    /** A character got two townsfolk to make peace by a letter's road rather than by talk. */
    public static void brokered(MinecraftServer server, List<UUID> folk, UUID by, String byName) {
        if (folk.size() < 2) return;
        FolkData data = FolkData.get(server);
        data.tales.stream().filter(t -> t.open() && t.kind == Tale.Kind.FEUD && t.between(folk.get(0), folk.get(1))).findFirst()
                .ifPresent(t -> Towns.town(server, t.town).ifPresent(town -> {
                    TaleRules.mend(t, view(server, town.settlement, data, Towns.day(server)), "brokered");
                    madePeace(server, town, t, by, byName);
                }));
    }

    /** Both sides think the better of whoever made peace between them, and the Chronicle names them. */
    static void madePeace(MinecraftServer server, SettlementData.Town town, Tale t, UUID by, String byName) {
        for (UUID id : List.of(t.a, t.b)) town.settlement.person(id).ifPresent(p -> p.feel(by, Relationship.Event.RAPPORT));
        GameplayDiscovery.PEACE.record(Characters.awake(server, by));
        chronicle(server, town, t, "brokered", byName);
        FolkData.get(server).setDirty();
        SettlementData.get(server).setDirty();
    }

    private static void tell(MinecraftServer server, SettlementData.Town town, List<TaleRules.Turn> turns) {
        for (TaleRules.Turn t : turns) chronicle(server, town, t.tale(), t.what(), "");
        if (!turns.isEmpty()) SettlementData.get(server).setDirty();   // a loan moves purses
    }

    static void chronicle(MinecraftServer server, SettlementData.Town town, Tale t, String what, String who) {
        Towns.chronicle(server, town, TaleText.chronicleKind(t, what), Map.of("a", t.aName, "b", t.bName,
                "what", t.detail, "town", town.settlement.name, "who", who), List.of(t.a, t.b), false);
    }

    /** The tale someone in town is in that matters most, if any. */
    static Optional<Tale> of(MinecraftServer server, UUID who) {
        return TaleRules.of(FolkData.get(server).tales, who);
    }

    static void remember(FolkData data, UUID who, Memory m, long day) {
        Folk f = data.folk.get(who);
        if (f != null) f.remember(m, day);
    }
}
