package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.crime.Crime;
import com.cybersicilian.exile.rules.crime.CrimeKind;
import com.cybersicilian.exile.rules.crime.Heat;
import com.cybersicilian.exile.rules.crime.TaxRules;
import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.TitheMoved;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.Seat;
import com.cybersicilian.exile.rules.realm.world.TownView;
import com.cybersicilian.exile.rules.sim.SimService;
import com.cybersicilian.exile_commons.law.Law;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_legends.ExileLegends;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * A tithe that fell short (#1501, docs/progression/skills-niche-6.md § Tax Evasion: "your city's tithe falling short
 * of its stock (the world turn's tithe, once a season)"). The world turn sends each vassal's tithe as far as its
 * seat's purse goes ({@code step/Tithe}); when a seat a player's character holds sent less than its income owed at
 * the tithe's rate, the holder has dodged the rest. It trains Tax Evasion by the shortfall, and the liege's steward
 * counts it: fraud against the town at the liege's seat, unless the holder has Cooked Books ("the steward's books
 * never show your shortfall"). Read once a season from the season's events; only a holder who is awake hears of it.
 * A tributary realm's tribute is no vassal's tithe, and is left alone.
 */
final class RealmTithes {
    static final ResourceLocation SHORT_TITHE = ResourceLocation.fromNamespaceAndPath(ExileLegends.MOD_ID, "short_tithe");
    static final String COOKED_BOOKS = "tax_evasion.cooked_books";

    private RealmTithes() {}

    static void onSeason(MinecraftServer server, SimService.Season s) {
        Optional<Index> ix = RealmTrade.index(server);
        if (ix.isEmpty()) return;
        for (RealmEvent e : s.events()) {
            if (!(e instanceof TitheMoved t)) continue;
            Holding vassal = ix.get().holding(t.from()), liege = ix.get().holding(t.to());
            if (vassal == null || liege == null || vassal.holder().isEmpty()) continue;
            if (vassal.liege().isEmpty() || !vassal.liege().get().equals(liege.id())) continue;   // tribute, not a tithe
            Optional<TownView> seat = ix.get().seatTown(vassal), court = ix.get().seatTown(liege);
            if (seat.isEmpty()) continue;
            long shortBy = TaxRules.shortfall(seat.get().incomeCopper(), vassal.titheRatePermille(), t.copper());
            if (shortBy <= 0) continue;
            for (Seat seated : s.after().seats()) {
                if (!seated.person().equals(vassal.holder().get())) continue;
                ServerPlayer p = player(server, seated.character());
                if (p == null || !NicheActs.real(p)) continue;
                NicheActs.credit(p, SHORT_TITHE, null, TaxRules.level(shortBy));
                if (ExileSkills.has(p, COOKED_BOOKS) || court.isEmpty()) continue;   // the books never show it
                ServerLevel level = server.overworld();
                RealmBorders.townIn(server, court.get().land(), p.blockPosition()).ifPresent(town -> {
                    UUID at = town.settlement.id, who = Characters.id(p);
                    Crime crime = Crime.of(CrimeKind.FRAUD, who, at, shortBy);
                    Law.addHeat(level, at, who, Heat.of(crime, Law.charter(level, at)), Optional.of(crime));
                });
            }
        }
    }

    private static ServerPlayer player(MinecraftServer server, String character) {
        try {
            return Characters.awake(server, UUID.fromString(character));
        } catch (IllegalArgumentException e) {
            return null;   // a seat from before characters had ids
        }
    }
}
