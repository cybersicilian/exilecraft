package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.House;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.Rank;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.people.People;
import com.cybersicilian.exile.rules.realm.trade.TradeLaw;
import com.cybersicilian.exile.rules.realm.world.Land;
import com.cybersicilian.exile.rules.sim.SimService;
import com.cybersicilian.exile_core.api.ExileServices;
import com.mojang.brigadier.CommandDispatcher;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/**
 * {@code /legends realm} (ops): how the history stands, what it left, whose land this is and the law on its roads into
 * each neighbouring realm; {@code turn} forces a season.
 */
final class RealmCommand {
    private RealmCommand() {}

    static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("legends").then(Commands.literal("realm").requires(s -> s.hasPermission(2))
                .executes(c -> show(c.getSource()))
                .then(Commands.literal("turn").executes(c -> turn(c.getSource())))));
    }

    /** Forces the next season (docs/realms.md R4): it comes back as the calendar's would, told and with its hamlets. */
    private static int turn(CommandSourceStack src) {
        if (!RealmSeasons.force(src.getServer())) {
            src.sendFailure(Component.literal("No world to turn: it has no history, or its records are out of reach"));
            return 0;
        }
        src.sendSuccess(() -> Component.literal("Season " + ExileServices.sim().turn() + " sent to the simulation"), true);
        return 1;
    }

    private static int show(CommandSourceStack src) {
        SimService.Status s = ExileServices.sim().status();
        RealmData data = RealmData.get(src.getServer());
        List<String> lines = new ArrayList<>();
        int requested = ExileServices.sim().turn();
        boolean live = s.state() == SimService.State.LIVE;
        lines.add("Simulation: " + s.state() + (s.why().isEmpty() ? "" : " (" + s.why() + ")")
                + ", season " + (live ? s.turn() : requested)
                + (live && requested > s.turn() ? ", queued through " + requested : ""));
        if (s.state() == SimService.State.LIVE) {
            lines.add("Realm clock: " + (ExileServices.sim().clocked() ? "economy" : "game calendar"));
        }
        lines.add(data.made().map(m -> "History: " + m.survey().lands().size() + " lands, " + m.sites().size() + " sites")
                .orElse(data.owed() ? "History: owed, asked for at the next start" : "History: none"));
        if (!data.hamlets().isEmpty()) lines.add(data.hamlets().size() + " hamlets founded, waiting for their ground to load");
        ExileServices.sim().records().ifPresent(r -> lines.add(r.houses().stream().filter(House::living).count() + " houses, "
                + r.holdings().size() + " holdings, " + r.wars().size() + " wars"));
        here(src).ifPresent(lines::add);
        lines.addAll(trade(src));
        lines.forEach(l -> src.sendSuccess(() -> Component.literal(l), false));
        return 1;
    }

    private static Optional<String> here(CommandSourceStack src) {
        return RealmTrade.landAt(src.getServer(), src.getLevel(), BlockPos.containing(src.getPosition()))
                .map(l -> l.name() + ": " + ExileServices.sim().records().map(r -> holder(r, l)).orElse("its records are out of reach"));
    }

    /** The law on the roads from this land's realm into each realm that borders it (TradeLaw). */
    private static List<String> trade(CommandSourceStack src) {
        Optional<Land> land = RealmTrade.landAt(src.getServer(), src.getLevel(), BlockPos.containing(src.getPosition()));
        Optional<Index> ix = RealmTrade.index(src.getServer());
        Optional<HouseId> realm = land.flatMap(l -> ix.flatMap(i -> i.realmHouse(l.id())));
        if (realm.isEmpty()) return List.of();
        List<String> out = new ArrayList<>();
        TradeLaw.neighbours(ix.get(), realm.get()).forEach((h, p) -> out.add("Trade with " + houseName(ix.get().s, h) + ": " + plain(p)));
        return out;
    }

    /** A crossing in plain words, with its number. */
    static String plain(TradeLaw.Passage p) {
        return switch (p.kind()) {
            case OPEN -> p.why() == TradeLaw.Why.ALLIANCE ? "free, allied"
                    : p.why() == TradeLaw.Why.PACT ? "free, trade pact" : "free, standing " + p.standing();
            case TOLLED -> "toll " + p.tollPermille() / 10 + "% of the price, standing " + p.standing();
            case CLOSED -> p.why() == TradeLaw.Why.WAR ? "shut, at war"
                    : p.why() == TradeLaw.Why.ALLY_AT_WAR ? "shut, for an ally at war" : "shut, embargo at standing " + p.standing();
        };
    }

    private static String holder(RealmState r, Land land) {
        Optional<Holding> held = r.holdings().stream().filter(h -> h.rank() == Rank.BARONY && h.lands().contains(land.id())).findFirst();
        if (held.isEmpty()) return "held by no one";
        Holding h = held.get();
        Optional<Person> p = h.holder().flatMap(id -> r.people().stream().filter(x -> x.id().equals(id)).findFirst());
        String who = p.map(x -> x.given() + " of " + house(r, x)).orElse("no one");
        String law = RealmPeoples.INSTANCE.peoples().stream().map(People::culture).filter(c -> c.id().equals(h.culture()))
                .findFirst().map(c -> ", " + c.law().name().toLowerCase(java.util.Locale.ROOT)).orElse("");
        return "held by " + who + " (" + h.culture().v() + law + ")"
                + h.liege().flatMap(l -> r.holdings().stream().filter(x -> x.id().equals(l)).findFirst())
                        .map(l -> ", under a " + l.rank().name().toLowerCase(java.util.Locale.ROOT)).orElse("");
    }

    private static String house(RealmState r, Person p) {
        return houseName(r, p.house());
    }

    private static String houseName(RealmState r, HouseId id) {
        return r.houses().stream().filter(x -> x.id().equals(id)).findFirst()
                .map(x -> x.nameKey().replaceFirst("^house\\.", "")).orElse("no house");
    }
}
