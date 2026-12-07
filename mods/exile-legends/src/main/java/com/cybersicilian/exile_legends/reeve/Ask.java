package com.cybersicilian.exile_legends.reeve;

import com.cybersicilian.exile_commons.town.ServiceGate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;

/**
 * One of the reeve's asks on the notice board: so many of a commodity, by a day. Meeting it is a Commons
 * {@link ServiceGate.LedgerObjective} ({@link #objective()}), so a gate can ask "has this town's ask been met".
 */
public final class Ask {
    public final String id;
    public final UUID town;
    public final String commodity;
    public final int amount;
    public final long posted;
    public final long due;
    /** The disaster this is relief for ("fire", "flood", "tornado"; {@code relief/ReliefRules}), or null. */
    @Nullable public final String relief;
    public int delivered;
    /** Who brought how much, for relief (an ordinary ask thanks whoever finishes it). */
    public final Map<UUID, Integer> givers = new LinkedHashMap<>();

    public Ask(String id, UUID town, String commodity, int amount, long posted, long due) {
        this(id, town, commodity, amount, posted, due, null);
    }

    public Ask(String id, UUID town, String commodity, int amount, long posted, long due, @Nullable String relief) {
        this.id = id;
        this.town = town;
        this.commodity = commodity;
        this.amount = amount;
        this.posted = posted;
        this.due = due;
        this.relief = relief;
    }

    public boolean isRelief() {
        return relief != null;
    }

    public int remaining() {
        return Math.max(0, amount - delivered);
    }

    public boolean met() {
        return delivered >= amount;
    }

    public boolean expired(long day) {
        return !met() && day > due;
    }

    /** The ledger objective this ask stands for: "exile_legends:ask/&lt;id&gt;". */
    public String objective() {
        return objective(id);
    }

    public static String objective(String id) {
        return "exile_legends:ask/" + id;
    }

    /**
     * This ask as the pack's one ask record (#2490 M4): relief or a delivery, from {@code reeve}. Its days are the board's
     * own, so it stands while the board keeps it open ({@code ReeveData.open} drops lapsed ones).
     */
    public com.cybersicilian.exile.rules.ask.Ask asAsk(UUID reeve) {
        return new com.cybersicilian.exile.rules.ask.Ask(isRelief() ? com.cybersicilian.exile.rules.ask.Ask.Kind.RELIEF
                : com.cybersicilian.exile.rules.ask.Ask.Kind.DELIVERY, id, reeve, town, commodity, amount, delivered, Long.MAX_VALUE);
    }

    public ServiceGate.LedgerObjective asObjective() {
        return new ServiceGate.LedgerObjective(objective());
    }
}
