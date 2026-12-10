package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.character.Roster;
import com.cybersicilian.exile.rules.company.Company;
import com.cybersicilian.exile.rules.company.Companies;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.world.CompanyView;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.character.SleeperRegister;
import com.cybersicilian.exile_core.company.CompanyRegister;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;

/**
 * The players' companies as the realm turn reads them (#2309, docs/plans/ck3-layer.md): one {@link CompanyView} per
 * players' house (keyed by the house id, its leader flagged) and one per character in no house ({@code c:} and the
 * character id), every character in the Wake Hall's register, asleep ones too. A company's seat is the land of the
 * first overworld town (by id) one of its members chartered ({@code SettlementData.Town.charteredBy}).
 *
 * <p>Characters have no sex of their own yet: the records read a slender build as female, a broad one as male, so the
 * Court step can seat heirs (a stand-in until creation asks; noted on #2309). The companies ride the economy's report
 * ({@link RealmSeasons#economy}); a season on the rules' stand-in towns reports none, and the last ones stand.
 */
final class RealmCompanies {
    static final String ALONE = "c:";

    private RealmCompanies() {}

    static List<CompanyView> report(MinecraftServer server) {
        Map<UUID, Person.Sex> sexes = new HashMap<>();
        for (Roster r : SleeperRegister.get(server).rosters()) {
            for (Roster.Sleeper s : r.sleepers()) sexes.put(s.id(), s.look().slender() ? Person.Sex.FEMALE : Person.Sex.MALE);
        }
        Map<UUID, LandId> seats = seats(server);
        Companies all = CompanyRegister.get(server).all();
        Map<String, CompanyView> out = new TreeMap<>();
        for (Company c : all.all()) {
            if (c.kind() != Company.Kind.HOUSE || c.size() == 0) continue;
            UUID leader = c.leader().map(Company.Member::character).orElse(null);
            List<CompanyView.Member> members = new ArrayList<>();
            Optional<LandId> seat = Optional.empty();
            for (Company.Member m : c.members().stream().sorted(Comparator.comparing(m -> m.character().toString())).toList()) {
                members.add(new CompanyView.Member(m.character().toString(), sexes.getOrDefault(m.character(), Person.Sex.MALE), m.character().equals(leader)));
                if (seat.isEmpty()) seat = Optional.ofNullable(seats.get(m.character()));
            }
            // The house's own law and heir (#3110): set by its leader on the Ledger's Company page.
            CompanyView.Law law = CompanyView.Law.valueOf(c.succession().name());
            out.put(c.id().toString(), new CompanyView(c.id().toString(), seat, members, law, c.heir().map(UUID::toString)));
        }
        for (Map.Entry<UUID, Person.Sex> e : sexes.entrySet()) {
            UUID who = e.getKey();
            if (all.houseOf(who).isPresent()) continue;
            String key = ALONE + who;
            out.put(key, new CompanyView(key, Optional.ofNullable(seats.get(who)), List.of(new CompanyView.Member(who.toString(), e.getValue(), true))));
        }
        return List.copyOf(out.values());
    }

    /** Each charterer's seat: the land of the first overworld town (by id) they chartered that stands in a land. */
    private static Map<UUID, LandId> seats(MinecraftServer server) {
        String overworld = Level.OVERWORLD.location().toString();
        Map<UUID, LandId> seats = new HashMap<>();
        List<SettlementData.Town> towns = new ArrayList<>();
        SettlementData.get(server).towns().forEach(towns::add);
        towns.sort(Comparator.comparing(t -> t.settlement.id.toString()));
        for (SettlementData.Town t : towns) {
            if (t.charteredBy == null || !overworld.equals(t.dimension) || seats.containsKey(t.charteredBy)) continue;
            RealmTrade.land(server, t.settlement.id).ifPresent(l -> seats.put(t.charteredBy, l));
        }
        return seats;
    }
}
