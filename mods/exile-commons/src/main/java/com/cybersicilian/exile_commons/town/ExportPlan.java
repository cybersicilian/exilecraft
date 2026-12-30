package com.cybersicilian.exile_commons.town;

import com.cybersicilian.exile_commons.economy.Commodity;
import java.util.Optional;

/**
 * An export floor is a standing instruction for all roads. Only the ordinary haul can choose a buyer, charge a
 * toll or move stock. A revision compares the previous floor before changing it, even when two desks are open.
 */
public final class ExportPlan {
    public record Revision(String good, int before, int after) {
        public boolean apply(Settlement s, Commodity c) {
            if (!c.id().equals(good) || s.keep(c) != before || after < 0 || after > Settlement.KEEP_ALL) return false;
            s.setKeep(good, after);
            return true;
        }
    }

    public record Release(Revision change, int extra) {}

    private ExportPlan() {}

    /** Units available at current stock, before price, road capacity, spoilage and treasury checks. */
    public static int spare(double stock, double target, int keep) {
        return (int) Math.floor(Math.max(0, stock - Math.max(target, keep)));
    }

    /** Leave this town its household target and a full work shift. Free at most the linked buyer's shortfall,
     * counting units already available, with the same whole-unit test as TownTrade. */
    public static Optional<Release> release(String good, int keep, double stock, double target,
                                             int reserve, double neighbourGap) {
        int safe = Math.max((int) Math.ceil(target), reserve);
        if (keep <= safe || neighbourGap <= 0) return Optional.empty();
        int open = spare(stock, target, keep);
        int offer = Math.min(spare(stock, target, safe), (int) Math.ceil(neighbourGap));
        if (offer <= open) return Optional.empty();
        int next = (int) Math.floor(stock) - offer;
        if (next < safe || next >= keep) return Optional.empty();
        return Optional.of(new Release(new Revision(good, keep, next), offer - open));
    }
}
