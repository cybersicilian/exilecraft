package com.cybersicilian.exile_commons.law.talk;

import com.cybersicilian.exile.rules.crime.Charter;
import com.cybersicilian.exile.rules.crime.Crime;
import com.cybersicilian.exile.rules.crime.CrimeKind;
import com.cybersicilian.exile.rules.crime.Heat;
import com.cybersicilian.exile.rules.crime.Standing;
import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.law.Law;
import com.cybersicilian.exile_commons.world.TownBook;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Talk;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * "The law here" (docs/crime/talk.md § The law here): the town's charter as a posted page. Each crime it counts with
 * its icon and the heat one count adds, the ones it doesn't count, what heat costs, then the player's own standing
 * (band icon, heat, bounty, fine) and how many witnesses are still on their way to the watch.
 */
public final class LawHere {
    static final String LAW = LawTalk.PREFIX + "law";
    private static final UUID NOBODY = new UUID(0, 0);

    private LawHere() {}

    static Talk.Option option() {
        return new Talk.Option(LAW, Ask.line(TalkLines.LAW));
    }

    /** Opens the page; the talk box gives way to it. */
    static void read(Ask a) {
        if (!TownBook.open(a.player(), a.town(), TownBook.Tab.CRIME)) Cue.read(a.player(), page(a));
    }

    static List<Component> page(Ask a) {
        Charter charter = Law.charter(a.level(), a.townId());
        List<Component> lines = new ArrayList<>();
        lines.add(Ask.line(TalkLines.LAW_TITLE, a.town().settlement.name, Ask.line(TalkLines.temper(charter.temper()))));
        List<CrimeKind> kinds = new ArrayList<>(List.of(CrimeKind.values()));
        kinds.sort(Comparator.comparingInt((CrimeKind k) -> heat(k, charter)).reversed());
        List<Component> free = new ArrayList<>();
        for (CrimeKind k : kinds) {
            int heat = heat(k, charter);
            if (heat > 0) lines.add(Ask.line(TalkLines.LAW_KIND, Ask.line(TalkLines.kind(k)), heat));
            else free.add(Ask.line(TalkLines.kind(k)));
        }
        if (!free.isEmpty()) lines.add(Ask.line(TalkLines.LAW_FREE, join(free)));
        if (charter.copperPerHeat() > 0) {
            lines.add(Ask.line(TalkLines.LAW_COST, Coins.format(charter.copperPerHeat()), charter.jailSecondsPerHeat()));
        }
        lines.add(Component.empty());
        Standing you = Law.standing(a.level(), a.townId(), a.me());
        Component band = Ask.line(TalkLines.band(you.band()));
        lines.add(you.clean() ? Ask.line(TalkLines.LAW_YOU_CLEAN, band)
                : Ask.line(TalkLines.LAW_YOU, band, you.heat(), Coins.format(you.bountyCopper()), Coins.format(you.fineCopper())));
        long coming = Law.pendingAgainst(a.level(), a.me()).stream().filter(p -> p.town().equals(a.townId())).count();
        if (coming > 0) lines.add(Ask.line(TalkLines.LAW_COMING, coming));
        return lines;
    }

    /** The heat one plain count of {@code kind} adds here (0: not a crime here). */
    public static int heat(CrimeKind kind, Charter charter) {
        return Heat.of(Crime.of(kind, NOBODY, null, 0), charter);
    }

    private static Component join(List<Component> parts) {
        MutableComponent out = Component.empty();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) out.append(", ");
            out.append(parts.get(i));
        }
        return out;
    }
}
