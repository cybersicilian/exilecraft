package com.cybersicilian.exile.rules.realm.model;

import com.cybersicilian.exile.rules.realm.event.Cause;
import com.cybersicilian.exile.rules.realm.model.Ids.CultureId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Ids.SiteId;

import java.util.Optional;

/**
 * A place the history made (docs/lore-generation.md, "What the history leaves in the world"): what it is, the land it
 * stands on and where in it (the free-site slot a settlement took, the feature it lies at), the people who built it
 * and the house that did, the event that made it and, once it falls, the one that ended it. Sites are state, not
 * output: the history reads them (a battle at a ford returns to its battlefield, a house buries its dead in one
 * crypt), and the worldgen builds each from its record, its style from the builder, its decay from the years since
 * it fell and its contents from how. The events at a site are the ones whose {@code Head.site} names it.
 */
public record Site(SiteId id, Kind kind, LandId land, Optional<Integer> slot, Optional<Integer> feature,
                   CultureId builder, Optional<HouseId> house, Cause made, Optional<Fall> fell) {

    public enum Kind {
        /** A founding house's seat. */
        SEAT,
        /** A settlement founded in the history. */
        HAMLET,
        /** Workings on the ore body a settlement stands at. */
        MINE,
        /** Where a siege was fought, at the crossing the attacker came in by. */
        BATTLEFIELD,
        /** A house's crypt by its seat, where its title-holders are buried; each house digs its own. */
        TOMB,
        /** A tower over a crossing held against a siege; whoever holds the crossing later keeps it. */
        WATCHTOWER,
        /** A landless order's house, built in its people's style (the Starwatch's is an observatory). */
        ORDER_HOUSE;

        /** Whether two houses' sites of this kind at one place are two sites (crypts) or one (a tower). */
        public boolean perHouse() {
            return this == TOMB;
        }
    }

    /** How a site fell. */
    public enum How {
        /** Sacked and burnt to the ground. */
        RAZED
    }

    /** The event that ended a site, and how. */
    public record Fall(Cause by, How how) {
    }

    /**
     * A site before it is made: everything but its id and the event that makes it. Two plans for the same kind, land
     * and feature (and house, for {@link Kind#perHouse()} kinds) are one place: a second battle at a ford returns to
     * its battlefield.
     */
    public record Plan(Kind kind, LandId land, Optional<Integer> slot, Optional<Integer> feature, CultureId builder,
                       Optional<HouseId> house) {
        public Site make(SiteId id, Cause made) {
            return new Site(id, kind, land, slot, feature, builder, house, made, Optional.empty());
        }

        public boolean is(Site s) {
            return s.kind() == kind && s.land().equals(land) && s.feature().equals(feature)
                    && (!kind.perHouse() || s.house().equals(house));
        }
    }

    public boolean standing() {
        return fell.isEmpty();
    }

    /** A seat or hamlet. */
    public boolean settlement() {
        return kind == Kind.SEAT || kind == Kind.HAMLET;
    }

    /**
     * Where a land's events happen when they have no closer place: a standing settlement, else a standing order's
     * house, else the ruin of a settlement; lower is likelier, and -1 is never.
     */
    public int dwelling() {
        if (settlement()) return standing() ? 0 : 2;
        return kind == Kind.ORDER_HOUSE && standing() ? 1 : -1;
    }

    public Site fallen(Fall f) {
        return new Site(id, kind, land, slot, feature, builder, house, made, Optional.of(f));
    }
}
