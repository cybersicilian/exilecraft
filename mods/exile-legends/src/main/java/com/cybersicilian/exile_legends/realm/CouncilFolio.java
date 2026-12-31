package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.company.Company.Rank;
import com.cybersicilian.exile.rules.realm.court.Office;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.step.CouncilOptions;
import com.cybersicilian.exile.rules.realm.world.PlayerOrder;
import com.cybersicilian.exile_commons.town.ExportPlan;
import com.cybersicilian.exile_legends.realm.CouncilNetwork.Line;
import com.cybersicilian.exile_legends.realm.CouncilNetwork.Tab;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/** One reading of the map table. The exact proposed action is also the stale-review check. */
final class CouncilFolio {
    sealed interface Action permits Reserve, Decree, Present, Appointment {}
    record Appointment(HouseId house, Office office, Optional<PersonId> previous, Optional<PersonId> next) implements Action {}
    record Reserve(UUID town, UUID beneficiary, ExportPlan.Revision change) implements Action {}
    record Decree(PlayerOrder order) implements Action {}
    record Present(HouseId house, HouseId receiver, int holding, String commodity, int units, long value) implements Action {}
    record Entry(Line text, Action action) {}

    String banner;
    boolean hasCharter;
    Rank rank = Rank.MEMBER;

    static boolean authorized(Rank rank, PlayerOrder.Kind kind) {
        return kind == PlayerOrder.Kind.EXPOSE || rank.above(Rank.MEMBER);
    }

    final int season;
    private final EnumMap<Tab, List<Entry>> rows = new EnumMap<>(Tab.class);

    CouncilFolio(String banner, int season) {
        this.banner = banner;
        this.season = season;
        for (Tab t : Tab.values()) rows.put(t, new ArrayList<>());
    }

    List<Entry> rows(Tab t) { return rows.get(t); }

    void note(Tab t, String title, String figure, String body) {
        rows(t).add(new Entry(new Line(title, figure, body, ""), null));
    }

    void offer(Tab t, String title, String figure, String body, String verb, Action action) {
        rows(t).add(new Entry(new Line(title, figure, body, verb), action));
    }

    void decree(Tab t, String title, String figure, String body, String verb, HouseId house, PlayerOrder.Kind kind, int id) {
        PlayerOrder order = new PlayerOrder(house, kind, id);
        var pending = RealmOrders.queued(house).stream().filter(o -> CouncilOptions.conflicts(kind, o.kind())).findFirst();
        if (pending.isPresent()) {
            if (pending.get().equals(order)) note(t, title, "Queued", verb + " · awaiting the next season. " + body);
            else if (kind == PlayerOrder.Kind.TREAT) note(t, title, figure, body + " Another pact is already queued.");
            return;
        }
        if (!authorized(rank, kind)) {
            note(t, title, figure, body + " A house leader or officer can sign.");
            return;
        }
        offer(t, title, figure, body + " The court rules next season.", verb, new Decree(order));
    }

    CouncilNetwork.Book page(long token, long previous, Tab t, int index, String notice) {
        List<Entry> entries = rows(t);
        int focus = Math.clamp(index, 0, entries.size() - 1);
        int first = focus / CouncilNetwork.WINDOW * CouncilNetwork.WINDOW;
        return new CouncilNetwork.Book(token, previous, banner, notice, t.ordinal(), first, entries.size(), focus,
                entries.subList(first, Math.min(entries.size(), first + CouncilNetwork.WINDOW))
                        .stream().map(Entry::text).toList());
    }

    static String words(String id) {
        String s = id.toLowerCase(Locale.ROOT).replace('_', ' ');
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    /** Road losses leave fractional goods. Round the sum once, never the individual loads. */
    static String amount(double n) {
        var shown = java.math.BigDecimal.valueOf(n).setScale(2, java.math.RoundingMode.HALF_UP).stripTrailingZeros();
        return (Math.abs(shown.doubleValue() - n) > 1e-8 ? "≈" : "") + shown.toPlainString();
    }

    static String share(int permille) {
        return permille % 10 == 0 ? (permille / 10) + "%" : String.format(Locale.ROOT, "%.1f%%", permille / 10.0);
    }
}
