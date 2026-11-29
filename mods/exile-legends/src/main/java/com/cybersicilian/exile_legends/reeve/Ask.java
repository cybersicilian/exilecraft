package com.cybersicilian.exile_legends.reeve;

import com.cybersicilian.exile_commons.town.ServiceGate;
import java.util.UUID;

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
    public int delivered;

    public Ask(String id, UUID town, String commodity, int amount, long posted, long due) {
        this.id = id;
        this.town = town;
        this.commodity = commodity;
        this.amount = amount;
        this.posted = posted;
        this.due = due;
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

    public ServiceGate.LedgerObjective asObjective() {
        return new ServiceGate.LedgerObjective(objective());
    }
}
