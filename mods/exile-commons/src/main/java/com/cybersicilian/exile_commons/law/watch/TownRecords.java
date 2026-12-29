package com.cybersicilian.exile_commons.law.watch;

import static com.cybersicilian.exile_commons.world.TownBook.*;

import com.cybersicilian.exile.rules.crime.Charter;
import com.cybersicilian.exile.rules.crime.CrimeKind;
import com.cybersicilian.exile.rules.crime.Heat;
import com.cybersicilian.exile.rules.crime.WatchRules;
import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.law.Law;
import com.cybersicilian.exile_commons.law.talk.LawHere;
import com.cybersicilian.exile_commons.law.talk.TalkLines;
import com.cybersicilian.exile_commons.world.SettlementData.Town;
import java.util.EnumMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** A private reading of the same record a guard checks. Never start a stop, search for cells or settle a debt. */
public final class TownRecords {
    private TownRecords() {}

    public static void write(ServerPlayer p, Town town, UUID me, List<Law.Pending> reports, List<Line> out) {
        UUID id = town.settlement.id;
        var level = p.serverLevel();
        var st = Law.standing(level, id, me);
        Tab tab = Tab.CRIME;
        int stars = Law.stars(level, id, me);
        out.add(new Line(tab, st.clean() ? Style.FACT : Style.WARNING, Component.translatable(TalkLines.band(st.band())),
                tr("heat", "★".repeat(stars), st.heat())));
        boolean hunted = Watch.hunted(id, me, level.getGameTime());
        note(out, tab, tr("watch." + (hunted ? "hunt" : st.band().name().toLowerCase(Locale.ROOT))));
        WatchData.get(p.server).sentence(me).filter(s -> s.town.equals(id)).ifPresent(s ->
                fact(out, tab, "remaining", tr("seconds", s.secondsLeft())));
        fact(out, tab, "local", Law.ownHeat(level, id, me));
        for (var court : Law.courts(level, id)) {
            int heat = Law.warrant(level, court.id(), me);
            out.add(new Line(tab, heat > 0 ? Style.WARNING : Style.FACT, court.name(), tr("warrant", heat)));
        }
        if (stars > 0) note(out, tab, tr("effective", Heat.FADE_PER_DAY));
        var pending = new EnumMap<CrimeKind, Integer>(CrimeKind.class);
        for (var report : reports) {
            if (report.town().equals(id)) pending.merge(report.crime().kind(), 1, Integer::sum);
        }
        if (!pending.isEmpty()) {
            heading(out, tab, "pending");
            pending.forEach((kind, n) -> out.add(new Line(tab, Style.WARNING,
                    Component.translatable(TalkLines.kind(kind)), Component.literal("×" + n))));
        } else fact(out, tab, "pending", 0);
        if (!st.clean()) {
            fact(out, tab, "bounty", Coins.format(st.bountyCopper()));
            boolean goods = !Jail.stolenHere(p, town).isEmpty();
            long fine = goods ? WatchRules.goodsFine(st.fineCopper()) : st.fineCopper();
            fact(out, tab, goods ? "return" : "fine", Coins.format(fine));
            var court = Dungeon.owed(p, id, st);
            if (court.isPresent()) fact(out, tab, "dungeon", tr("seconds", Dungeon.seconds(p, st)));
            else fact(out, tab, "cell", tr("seconds", Jail.sentenceFor(p, st)));
        }
        charter(Law.charter(level, id), out);
    }

    static void charter(Charter charter, List<Line> out) {
        Tab tab = Tab.CHARTER;
        fact(out, tab, "law", Component.translatable(TalkLines.temper(charter.temper())));
        note(out, tab, tr("limits", Heat.WANTED, Heat.OUTLAW));
        if (charter.copperPerHeat() > 0)
            note(out, tab, Component.translatable(TalkLines.LAW_COST, Coins.format(charter.copperPerHeat()), charter.jailSecondsPerHeat()));
        heading(out, tab, "offences");
        List<CrimeKind> kinds = new ArrayList<>(List.of(CrimeKind.values()));
        kinds.sort(Comparator.comparingInt((CrimeKind kind) -> LawHere.heat(kind, charter)).reversed());
        for (var kind : kinds) {
            int heat = LawHere.heat(kind, charter);
            out.add(new Line(tab, Style.FACT, Component.translatable(TalkLines.kind(kind)),
                    heat == 0 ? tr("allowed") : tr("adds", heat)));
        }
    }
}
