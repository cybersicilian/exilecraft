package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.realm.calc.Diplomacy;
import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.model.Claim;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.Ids.HoldingId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Pact;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.Rank;
import com.cybersicilian.exile.rules.realm.model.Seat;
import com.cybersicilian.exile.rules.realm.step.CouncilOptions;
import com.cybersicilian.exile.rules.realm.trade.TradeLaw;
import com.cybersicilian.exile.rules.realm.world.CompanyView;
import com.cybersicilian.exile.rules.realm.world.PlayerOrder.Kind;
import com.cybersicilian.exile.rules.sim.SimService;
import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_legends.realm.CouncilNetwork.Tab;
import com.cybersicilian.exile_legends.roads.RealmEnvoys;
import com.cybersicilian.exile_legends.roads.RoadGoods;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import static com.cybersicilian.exile_legends.realm.CouncilFolio.share;
import static com.cybersicilian.exile_legends.realm.CouncilFolio.words;
import static com.cybersicilian.exile_legends.realm.CouncilNetwork.Tab.*;

/** Council business from public borders and the player's house. Never reveal unsigned plots or hidden sites. */
final class CouncilPolitics {
    private final ServerPlayer player;
    private final CouncilFolio book;
    private final Index ix;
    private final HouseId h;
    private final RealmPages.Names names;
    private final CouncilOptions choices;
    private final CompanyView company;
    private final CourtAdvice court;

    CouncilPolitics(ServerPlayer p, CouncilFolio book, Index ix, HouseId h, CompanyView company) {
        this.player = p;
        this.book = book;
        book.rank = RealmOrders.authority(p);
        this.ix = ix;
        this.h = h;
        this.company = company;
        this.names = new RealmPages.Names(ix, p.server);
        var leader = company.members().stream().filter(CompanyView.Member::leader).findFirst()
                .or(() -> company.members().stream().findFirst()).flatMap(m -> ix.s.seats().stream()
                        .filter(s -> s.character().equals(m.character())).map(Seat::person).findFirst());
        this.choices = new CouncilOptions(ix, h, company.seat(), leader);
        this.court = new CourtAdvice(book, ix, names, h);
    }

    static void read(ServerPlayer p, CouncilFolio book) {
        var sim = ExileServices.sim();
        var state = sim.status().state();
        if (state != SimService.State.LIVE) {
            unavailable(book, switch (state) {
                case OFF -> "Realm simulation is off. Towns and local roads still work. Ask the host about a world with a live history.";
                case NONE -> "No realm is open. A world needs a recorded founding history for courts and titles.";
                case MAKING -> "The world history is being written. Reopen this table when the last season is ready.";
                case UNREACHABLE -> "The court cannot reach its records. Try again once the connection returns.";
                case REFUSED -> "The realm service declined this history. The host can check the simulation status.";
                case LIVE -> throw new AssertionError();
            });
            return;
        }
        var view = RealmTrade.index(p.server);
        if (view.isEmpty() || view.get().turn() != sim.turn()) {
            unavailable(book, "The court needs a surveyed history and current records. Check the Realm page after the next season.");
            return;
        }
        var house = RealmOrders.signingHouse(p);
        var report = RealmSeasons.economy(p.server).or(() -> RealmSeasons.roster(p.server));
        if (report.isEmpty()) {
            unavailable(book, "No current house roster. Older local adapters need a linked overworld town on surveyed land. "
                    + "You can still manage local charters here.");
            return;
        }
        String who = Characters.id(p).toString();
        var company = report.get().companies().stream().filter(c -> c.members().stream()
                .anyMatch(m -> m.character().equals(who))).findFirst();
        if (house.isEmpty() || company.isEmpty()) {
            unavailable(book, "Your character has no current seat. Your house, or your character alone, is reported at the "
                    + "season change. Charter an overworld town on surveyed land to give it a home.");
            return;
        }
        CouncilPolitics council = new CouncilPolitics(p, book, view.get(), house.get(), company.get());
        council.write();
    }

    private static void unavailable(CouncilFolio b, String why) {
        for (Tab t : new Tab[] { TITLES, COURT, ROADS, OFFICES }) b.note(t, "Realm Records", "Unavailable", why);
    }

    void write() {
        book.banner = names.house(h) + " · " + words(book.rank.name()) + " · Season " + ix.turn() + " · " + RealmOrders.queued(h).size() + " queued";
        RealmOrders.register().read(h, book);
        court.offices();
        court.warnings();
        holdings();
        borders();
        claims();
        court.matches();
        intrigue();
        if (ix.realm(h).isPresent()) book.decree(COURT, "Hold the Peace", "War Policy",
                "Forbid your house from starting a war this season. Existing wars and attacks against you continue.",
                "Hold Peace", h, Kind.HOLD_PEACE, 0);
        if (book.rows(COURT).isEmpty()) book.note(COURT, "At Peace", "No Petitions",
                "No current plot signs, marriage prospects or unrest. Review your titles and neighbouring roads.");
    }

    private void holdings() {
        var own = ix.s.holdings().stream().filter(g -> ix.houseOf(g).filter(h::equals).isPresent())
                .sorted(Comparator.comparing(Holding::rank).reversed().thenComparing(Holding::id)).toList();
        if (own.isEmpty()) {
            String seat = company.seat().flatMap(ix::barony).map(b -> "Your charter stands in " + names.holding(b)
                    + ". An independent NPC ruler can grant a directly held barony outside the capital in exchange for an oath.")
                    .orElse(company.seat().isPresent() ? "The court can charter the vacant land under your town next season."
                    : "Charter a town on surveyed overworld land. Its owner or house can receive an independent barony on vacant land.");
            book.note(TITLES, names.house(h), "Landless", seat);
        }
        boolean demands = false;
        for (Holding g : own) {
            String duty = g.liege().map(ix::holding).map(l -> "Owes " + share(g.titheRatePermille())
                    + " of income to " + names.holding(l) + ".").orElse("Independent title.");
            String who = g.holder().map(names::person).orElse("Vacant");
            String succession = g.holder().map(ix::person)
                    .map(ruler -> SuccessionBrief.describe(ix, company, names, g, ruler))
                    .orElse("Vacant title.");
            book.note(TITLES, names.holding(g), "Power ~" + ix.power(g), "Holder  " + who + "\n" + succession
                    + "\nLegitimacy  " + g.legitimacy() + "    Direct Vassals  " + ix.vassals(g).size()
                    + "\n" + duty);
            for (var v : ix.vassals(g)) court.vassal(g, v);
            if (court.petition(g)) demands = true;
        }
        if (demands) {
            book.decree(COURT, "Grant Demands", "Vassals", "Cut each demanding vassal’s tithe by 30% to reduce the risk of revolt. "
                    + "This applies across your house.", "Grant Demands", h, Kind.GRANT, 0);
            book.decree(COURT, "Refuse Demands", "Vassals", "Keep your terms. Refused vassals gain a tax grudge "
                    + "and may revolt together. This applies across your house.", "Refuse Demands", h, Kind.REFUSE, 0);
        }
        for (Holding ruler : ix.tops()) {
            choices.oath(ruler).ifPresent(o -> {
                String title = names.holding(o.subject()), liege = names.holding(ruler);
                String result = o.grant() ? "Your leader would receive " + title + " as a vassal."
                        : title + " would give up independence.";
                book.decree(TITLES, liege, share(o.tithePermille()) + " Tithe",
                        "Liege  " + liege + "\n" + result + "\nSeasonal Tithe  " + share(o.tithePermille())
                        + " of the seat’s income. The oath lasts beyond this season.",
                        "Swear Fealty", h, Kind.SWEAR, ruler.id().v());
            });
        }
    }

    private void borders() {
        var neighbours = TradeLaw.neighbours(ix, h);
        for (var entry : neighbours.entrySet()) {
            HouseId other = entry.getKey();
            var realm = ix.realm(other);
            if (realm.isEmpty()) continue;
            var law = entry.getValue();
            String name = names.house(other);
            String toll = law.kind() == TradeLaw.Kind.TOLLED ? share(law.tollPermille()) + " Toll" : words(law.kind().name());
            String body = name + " · " + toll + " · " + words(law.why().name()) + ". Estimated standing " + law.standing() + ". ";
            var pact = ix.rel().pact(h, other, Pact.Kind.TRADE);
            if (choices.canTreat(other)) {
                book.decree(ROADS, name, toll, body + "Request free passage for " + Diplomacy.TRADE_TURNS
                        + " seasons. Requires standing " + Diplomacy.TRADE_ASKED_AT + " at agreement. War or standing below "
                        + Diplomacy.TRADE_BREAK + " can break the pact.", "Seek Trade Pact", h, Kind.TREAT, realm.get().id().v());
            } else {
                String why = pact.map(p -> "Trade pact · " + Math.max(0, p.untilTurn() - ix.turn()) + " seasons left.")
                        .orElse("A trade pact needs an independent realm, peace, no allied embargo and standing "
                                + Diplomacy.TRADE_ASKED_AT + ".");
                book.note(ROADS, name, toll, body + why);
            }
        }
        Set<HouseId> recipients = new LinkedHashSet<>(neighbours.keySet());
        for (Holding top : ix.tops()) ix.houseOf(top).filter(id -> !h.equals(id)).ifPresent(recipients::add);
        for (HouseId to : recipients) {
            if (ix.rel().atWar(h, to)) continue;
            ix.realm(to).ifPresent(r -> gift(to, r));
        }
        if (book.rows(ROADS).isEmpty()) book.note(ROADS, "No Neighbours", "Roads",
                "Link two chartered towns or gain an independent realm bordering another house.");
    }

    private void gift(HouseId to, Holding realm) {
        var seat = ix.seatTown(realm);
        if (seat.isEmpty()) return;
        String name = names.house(to);
        long threshold = Math.max(1, seat.get().incomeCopper() * Diplomacy.GIFT_NOTICED / 1000);
        ItemStack held = player.getMainHandItem();
        var good = held.isEmpty() ? Optional.<String>empty() : RoadGoods.INSTANCE.commodity(held.getItem());
        int units = good.isEmpty() ? 0 : held.getCount();
        long value = good.map(g -> RealmEnvoys.worth(Map.of(g, units))).orElse(RealmOrders.GIFT_COPPER);
        String fee = units == 0 ? Coins.format(value) + " from your own purse" : "all " + units + " × "
                + held.getHoverName().getString() + " in hand, worth " + Coins.format(value);
        String body = "Send " + fee + " to " + name + " now. An envoy may be robbed. Gifts arriving together need about "
                + Coins.format(threshold) + " for " + Diplomacy.GOODWILL_TURNS + " seasons of goodwill. "
                + "Estimated standing · " + ix.rel().tie(h, to) + ".";
        if (units > 0 && !held.getComponentsPatch().isEmpty()) {
            book.note(ROADS, name, "Gift", "Keep this modified item. Carry ordinary trade goods or open the table empty-handed.");
        } else if (units == 0 && !Purse.free(player) && Purse.balance(player) < value) {
            book.note(ROADS, name, "Gift", body + " Carry trade goods in your main hand or fill your purse.");
        } else {
            book.offer(ROADS, name, "Gift", body, "Send Gift", new CouncilFolio.Present(h, to, realm.id().v(),
                    good.orElse(""), units, value));
        }
    }

    private void claims() {
        Set<HoldingId> seen = new HashSet<>();
        for (Claim claim : ix.s.claims()) {
            if (!claim.house().equals(h) || !seen.add(claim.on())) continue;
            Holding on = ix.holding(claim.on());
            if (on == null) continue;
            var defender = ix.houseOf(ix.top(on));
            String name = names.holding(on);
            String reason = words(claim.kind().name()) + " claim on " + name + ". ";
            var press = court.press(on);
            if (press.isEmpty()) {
                book.note(TITLES, name, "Claim", reason + "Pressing a claim needs an independent, warlike house "
                        + "outside any war and a rival without an alliance, truce or tribute pact with you.");
                continue;
            }
            book.decree(TITLES, name, "Claim", reason + "Declare war against " + names.house(defender.orElseThrow())
                    + ". Estimated power before allies · " + press.get().ours() + " against " + press.get().theirs()
                    + ". War shuts the border and can end allied trade agreements.",
                    "Declare War", h, Kind.DECLARE, on.id().v());
        }
        for (Holding g : ix.s.holdings()) {
            if (g.rank() != Rank.BARONY || g.holder().isEmpty() || !choices.canForge(g)) continue;
            book.decree(TITLES, names.holding(g), "Unclaimed", "Forge a claim on " + names.holding(g)
                    + ". Discovery can leave a grudge. A claim gives you a reason to fight. It grants no land by itself.",
                    "Forge Claim", h, Kind.FABRICATE, g.id().v());
        }
    }

    private void intrigue() {
        Set<PersonId> targets = new LinkedHashSet<>();
        for (var grudge : ix.s.grudges()) if (grudge.holder().equals(h)) {
            ix.ruler(grudge.against()).map(Person::id).ifPresent(targets::add);
        }
        for (Claim c : ix.s.claims()) if (c.house().equals(h) && ix.holding(c.on()) != null)
            ix.holding(c.on()).holder().ifPresent(targets::add);
        Set<PersonId> heirs = new HashSet<>();
        for (PersonId who : targets) {
            if (choices.canPlot(Kind.SCHEME, who.v())) book.decree(COURT, names.person(who), "Intrigue",
                    "Plot the death of " + names.person(who) + ". A discovered plot can start a feud.",
                    "Plot Murder", h, Kind.SCHEME, who.v());
            for (Person child : ix.children(who)) {
                if (!heirs.add(child.id()) || !choices.canPlot(Kind.ABDUCT, child.id().v())) continue;
                book.decree(COURT, names.person(child.id()), "Intrigue",
                        "Take the heir of " + names.person(who) + " as a ward of your house. Discovery brings a grudge.",
                        "Abduct Heir", h, Kind.ABDUCT, child.id().v());
            }
        }
        for (var a : ix.s.artifacts()) {
            if (a.holder().isEmpty() || !choices.canPlot(Kind.STEAL, a.id().v())) continue;
            book.decree(COURT, words(a.form().name()), "Heirloom", "Steal this heirloom from "
                    + names.house(a.holder().get()) + ". Discovery can leave a grudge.", "Plot Theft", h, Kind.STEAL, a.id().v());
        }
    }
}
