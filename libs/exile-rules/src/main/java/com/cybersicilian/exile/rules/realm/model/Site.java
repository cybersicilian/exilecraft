package com.cybersicilian.exile.rules.realm.model;

import com.cybersicilian.exile.rules.realm.event.Cause;
import com.cybersicilian.exile.rules.realm.model.Ids.CultureId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Ids.SiteId;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * A place the history made (docs/lore-generation.md, "What the history leaves in the world"): what it is, the land it
 * stands on and where in it (the free-site slot a settlement took, the feature it lies at), the people who built it
 * and the house that did, the event that made it and, once it falls, the one that ended it. Sites are state, not
 * output: the history reads them (a battle at a ford returns to its battlefield, a house buries its dead in one
 * crypt), and the worldgen builds each from its record, its style from the builder, its decay from the years since
 * it fell and its contents from how. The events at a site are the ones whose {@code Head.site} names it. A road or
 * bridge runs from {@code land} to {@code to}. {@code names} are the names it has borne, each in the people and the
 * season that gave it ({@code calc.SiteNames} spells them from the Peoples data).
 */
public record Site(SiteId id, Kind kind, LandId land, Optional<LandId> to, Optional<Integer> slot,
                   Optional<Integer> feature, CultureId builder, Optional<HouseId> house, Cause made,
                   Optional<Fall> fell, List<Name> names) {
    public Site {
        names = List.copyOf(names);
    }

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
        ORDER_HOUSE,
        /** A road between two settlements whose towns trade, over the crossing between their lands. */
        ROAD,
        /** A road's bridge, where the crossing between the lands is a bridge. */
        BRIDGE,
        /** Where a house that died out with no heir sealed its heirlooms. */
        VAULT,
        /** A people's holy place, at the feature it wants most on the lands of the house that keeps its relic. */
        SHRINE,
        /** The camp of a house driven from the town it built, beside it, until it holds land again or dies out. */
        CAMP,
        /** A beast's lair, at a den its kind takes (a cave, a crater) or in a ruin; no people built it
         * ({@link Beast#WILD}), and it is cleared when the beast is slain. */
        LAIR;

        /** Whether two houses' sites of this kind at one place are two sites (crypts) or one (a tower). */
        public boolean perHouse() {
            return this == TOMB || this == VAULT || this == CAMP;
        }

        /** Whether its people give it a name (the rest are named for their place: the field at the ford). */
        public boolean named() {
            return this == SEAT || this == HAMLET || this == ORDER_HOUSE || this == SHRINE;
        }
    }

    /** A name a site bore: the people who gave it and when; the spelling comes from the world seed and its place. */
    public record Name(CultureId people, int turn) {
    }

    /** How a site fell. */
    public enum How {
        /** Sacked and burnt to the ground. */
        RAZED,
        /** Left: an exiles' camp when its house holds land again or dies out. */
        ABANDONED,
        /** Ravaged by a beast: a hamlet it left too few to stand. */
        RAVAGED,
        /** A lair whose beast was slain. */
        CLEARED
    }

    /** The event that ended a site, and how. */
    public record Fall(Cause by, How how) {
    }

    /**
     * A site before it is made: everything but its id and the event that makes it. Two plans for the same kind, land
     * and feature (and house, for {@link Kind#perHouse()} kinds) are one place: a second battle at a ford returns to
     * its battlefield.
     */
    public record Plan(Kind kind, LandId land, Optional<LandId> to, Optional<Integer> slot, Optional<Integer> feature,
                       CultureId builder, Optional<HouseId> house) {
        public Plan(Kind kind, LandId land, Optional<Integer> slot, Optional<Integer> feature, CultureId builder,
                    Optional<HouseId> house) {
            this(kind, land, Optional.empty(), slot, feature, builder, house);
        }

        /** The site, named by its builder in the season it was made when its kind is named. */
        public Site make(SiteId id, Cause made) {
            List<Name> n = kind.named() ? List.of(new Name(builder, made.turn())) : List.of();
            return new Site(id, kind, land, to, slot, feature, builder, house, made, Optional.empty(), n);
        }

        public boolean is(Site s) {
            return s.kind() == kind && s.land().equals(land) && s.to().equals(to) && s.feature().equals(feature)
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
        return new Site(id, kind, land, to, slot, feature, builder, house, made, Optional.of(f), names);
    }

    public Site renamed(Name n) {
        List<Name> l = new ArrayList<>(names);
        l.add(n);
        return new Site(id, kind, land, to, slot, feature, builder, house, made, fell, l);
    }

    /** The people whose name for it is current: the last to name it, else its builder. */
    public CultureId namer() {
        return names.isEmpty() ? builder : names.get(names.size() - 1).people();
    }
}
