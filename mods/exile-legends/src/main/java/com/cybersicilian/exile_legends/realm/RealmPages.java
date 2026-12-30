package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.character.Roster;
import com.cybersicilian.exile.rules.company.Company;
import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.model.Claim;
import com.cybersicilian.exile.rules.realm.model.CompanyHouse;
import com.cybersicilian.exile.rules.realm.model.Grudge;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.House;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Pact;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.Plot;
import com.cybersicilian.exile.rules.realm.model.Seat;
import com.cybersicilian.exile.rules.realm.world.Land;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.character.SleeperRegister;
import com.cybersicilian.exile_core.company.CompanyRegister;
import com.cybersicilian.exile_core.ledger.RealmPage;
import com.cybersicilian.exile_core.ledger.RealmPage.Icon;
import com.cybersicilian.exile_core.ledger.RealmPage.Row;
import com.cybersicilian.exile_core.ledger.RealmPage.Section;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * The Ledger's Realm page from the realm records (#2318, docs/plans/ck3-layer.md C11): the character's house (its
 * people, who holds its titles), its titles, its claims with where they came from, its pacts and grudges both ways,
 * and the plots it knows of: the signs of a plot on it, and its own schemes. Plain words, each with its number
 * (docs/feedback.md § Plain words). Explains the table even before the records seat the character.
 */
final class RealmPages {
    private static final int SEASONS = 4;

    private RealmPages() {}

    static void init() {
        ExileServices.installRealm(RealmPages::page);
    }

    static RealmPage page(ServerPlayer p) {
        Optional<Index> found = RealmTrade.index(p.server);
        if (found.isEmpty()) return guide(false);
        Index ix = found.get();
        String me = Characters.id(p).toString();
        Person self = ix.s.seats().stream().filter(s -> s.character().equals(me)).findFirst()
                .map(s -> ix.person(s.person())).filter(Person::alive).orElse(null);
        if (self == null || !RealmOrders.belongs(p, ix.s, self.house())) return guide(true);
        Names n = new Names(ix, p.server);
        HouseId h = self.house();
        int now = ix.s.turn();
        List<Row> rows = new ArrayList<>();
        rows.add(new Row(Section.COUNCIL, Icon.TABLE, "Map Table", Integer.toString(RealmOrders.queued(h).size()),
                "Crouch-use the top of a Survey Desk to compare towns, review past decisions and sign orders. "
                        + "The number shows pending orders for the next season."));
        for (Person m : ix.members(h)) {
            if (!m.alive()) continue;
            boolean seated = ix.seated(m.id()), titled = !ix.heldBy(m.id()).isEmpty();
            Icon icon = titled ? Icon.LEADER : seated ? Icon.MEMBER : Icon.KIN;
            String what = titled ? "Holds the house's titles" : seated ? "A player's character" : "Kin of the house";
            String age = what + ", " + m.age(now) / SEASONS + " years old";
            rows.add(new Row(Section.HOUSE, icon, n.person(m.id()), "", age));
            for (Holding t : ix.heldBy(m.id())) {
                String under = t.liege().map(ix::holding).map(l -> ", sworn to " + n.holding(l) + ", "
                        + CouncilFolio.share(t.titheRatePermille()) + " tithe").orElse(", free");
                rows.add(new Row(Section.TITLES, rank(t), n.holding(t), Integer.toString(Math.max(1, t.lands().size())),
                        "Held by " + n.person(m.id()) + under + ", legitimacy " + t.legitimacy() + "%"));
            }
        }
        for (Claim c : ix.s.claims()) {
            Holding on = ix.holding(c.on());
            if (!c.house().equals(h) || on == null) continue;
            String from = switch (c.kind()) {
                case BLOOD -> "By blood";
                case MARRIAGE -> "By marriage";
                case LOST -> "Lost to another house";
                case DE_JURE -> "By right of the realm's borders";
                case FORGED -> "Forged";
                case TRIBUTE -> "Tribute refused or stopped";
            };
            rows.add(new Row(Section.CLAIMS, c.kind() == Claim.Kind.FORGED ? Icon.FORGED : Icon.CLAIM, n.holding(on),
                    Integer.toString(c.strength()),
                    from + ", since " + n.year(c.sinceTurn()) + ", strength " + c.strength()));
        }
        for (Pact pa : ix.s.pacts()) {
            if (!pa.a().equals(h) && !pa.b().equals(h)) continue;
            HouseId other = pa.a().equals(h) ? pa.b() : pa.a();
            int left = Math.max(0, pa.untilTurn() - now);
            String kind = switch (pa.kind()) {
                case ALLIANCE -> pa.marriage() ? "Alliance by marriage" : "Alliance";
                case TRUCE -> "Truce";
                case TRADE -> "Trade pact";
                case TRIBUTE -> pa.payer().get().equals(h) ? "Tribute paid" : "Tribute taken";
                case GOODWILL -> "Goodwill of a gift";
            };
            rows.add(new Row(Section.PACTS, Icon.PACT, n.house(other), Integer.toString(left),
                    kind + " with " + n.house(other) + ", " + left + " seasons left"));
        }
        for (Grudge g : ix.s.grudges()) {
            boolean ours = g.holder().equals(h);
            if (!ours && !g.against().equals(h)) continue;
            HouseId other = ours ? g.against() : g.holder();
            String why = g.tag().name().toLowerCase(Locale.ROOT).replace('_', ' ');
            rows.add(new Row(Section.GRUDGES, ours ? Icon.GRUDGE : Icon.HELD_AGAINST, n.house(other),
                    Integer.toString(g.heat()), (ours ? "Your house holds a grudge against " + n.house(other)
                    : n.house(other) + " holds a grudge against your house") + ": " + why + ", heat " + g.heat()));
        }
        for (Plot pl : ix.s.plots()) {
            if (pl.against().equals(h) && pl.sign().isPresent()) {
                rows.add(new Row(Section.PLOTS, Icon.SIGN, sign(pl.sign().get()), "",
                        "Someone plots against your house. Follow the sign to expose the plot before it strikes."));
            } else if (pl.house().equals(h) && !pl.struck()) {
                int left = Math.max(0, pl.ripeTurn() - now);
                String target = pl.victim().map(n::person).or(() -> pl.prize().map(a -> "an heirloom"))
                        .orElse(n.house(pl.against()));
                String kind = switch (pl.kind()) {
                    case MURDER -> "Murder of ";
                    case THEFT -> "Theft of ";
                    case ABDUCT -> "Abduction of ";
                };
                rows.add(new Row(Section.PLOTS, Icon.SCHEME, kind + target, Integer.toString(left),
                        kind + target + " of " + n.house(pl.against()) + ", ripe in " + left + " seasons"));
            }
        }
        return new RealmPage(n.house(h), rows);
    }

    private static RealmPage guide(boolean records) {
        String reason = records ? "Your house is awaiting a seat in the current records. Check again after a season."
                : "Diplomacy needs a live realm with a surveyed history. Charter management works without one.";
        return new RealmPage("Realm", List.of(
                new Row(Section.COUNCIL, Icon.TABLE, "Map Table", "",
                        "Crouch-use the top of a Survey Desk to compare your house's chartered towns and set export reserves."),
                new Row(Section.COUNCIL, Icon.PACT, "Realm Records", "", reason),
                new Row(Section.HOUSE, Icon.MEMBER, "Town Life", "",
                        "Read the Census Board for work. Use the scroll on an Export Post to supply a shortage."),
                new Row(Section.HOUSE, Icon.BARONY, "Charter", "",
                        "Found a town or join a founder's house. A charter on surveyed land gives your house a home.")));
    }

    private static Icon rank(Holding t) {
        return switch (t.rank()) {
            case BARONY -> Icon.BARONY;
            case DUCHY -> Icon.DUCHY;
            case KINGDOM -> Icon.KINGDOM;
        };
    }

    private static String sign(Plot.Sign s) {
        return switch (s) {
            case WARNING_LETTER -> "A friend's letter of warning";
            case RUMOUR -> "A rumour of a plot";
            case WATCHER -> "A stranger watching the house";
            case TASTER_ILL -> "A taster taken ill";
        };
    }

    /**
     * Names as the page writes them: characters by their own names, houses styled, titles in their people's words. The
     * atlas's realms are named by it too ({@link RealmMap}).
     */
    static final class Names {
        private final Index ix;
        private final Map<String, String> characters = new HashMap<>();
        private final Map<String, String> companies = new HashMap<>();
        private final Map<LandId, String> lands = new HashMap<>();

        Names(Index ix, MinecraftServer server) {
            this(ix);
            for (Roster r : SleeperRegister.get(server).rosters()) {
                for (Roster.Sleeper s : r.sleepers()) characters.put(s.id().toString(), s.name());
            }
            for (Company c : CompanyRegister.get(server).all().all()) companies.put(c.id().toString(), c.name());
        }

        /** Public titles need no character or company records. */
        Names(Index ix) {
            this.ix = ix;
            for (Land l : ix.w.lands()) lands.put(l.id(), l.name());
        }

        String person(PersonId id) {
            Optional<Seat> seat = ix.s.seats().stream().filter(s -> s.person().equals(id)).findFirst();
            if (seat.isPresent()) return characters.getOrDefault(seat.get().character(), "a traveller");
            Person p = ix.person(id);
            if (p == null || p.given().isEmpty()) return "someone";
            return p.given() + (p.ordinal() > 1 ? " " + roman(p.ordinal()) : "");
        }

        String house(HouseId id) {
            House h = ix.house(id);
            if (h == null) return "a fallen house";
            if (h.player()) {
                String key = ix.s.companies().stream().filter(c -> c.house().equals(id)).map(CompanyHouse::company)
                        .findFirst().orElse("");
                if (key.startsWith(RealmCompanies.ALONE)) {
                    String who = key.substring(RealmCompanies.ALONE.length());
                    return "House of " + characters.getOrDefault(who, "a traveller");
                }
                return companies.getOrDefault(key, "A players' house");
            }
            String n = h.nameKey().replaceFirst("^house\\.", "");
            return n.startsWith("the ") ? n : "House " + n;
        }

        String holding(Holding h) {
            String place = lands.getOrDefault(ix.seat(h), "the wilds");
            return ix.culture(h.culture()).names().title(h.rank()) + " of " + place;
        }

        String year(int turn) {
            return "year " + Math.floorDiv(turn, SEASONS);
        }

        private static String roman(int n) {
            String[] r = {"X", "IX", "V", "IV", "I"};
            int[] v = {10, 9, 5, 4, 1};
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < v.length; i++) while (n >= v[i]) { b.append(r[i]); n -= v[i]; }
            return b.toString();
        }
    }
}
