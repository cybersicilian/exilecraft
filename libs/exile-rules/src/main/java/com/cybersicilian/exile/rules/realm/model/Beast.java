package com.cybersicilian.exile.rules.realm.model;

import com.cybersicilian.exile.rules.realm.event.Cause;
import com.cybersicilian.exile.rules.realm.model.Ids.BeastId;
import com.cybersicilian.exile.rules.realm.model.Ids.CultureId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Ids.SiteId;

import java.util.List;
import java.util.Optional;
import java.util.ArrayList;
import java.util.TreeSet;

/**
 * A beast the history knows (docs/lore-generation.md, "Beasts and their lairs"): its kind (a key in the config's
 * roster, {@code people.BeastKind}), the land and lair it woke at, the season it woke, the people who named it (the
 * first to suffer it; empty while it has troubled no one), the houses it has wronged (whose heroes hunt it) and, once
 * a hero kills it, who and in which event. A beast never slain lives on into the present, at its lair.
 */
public record Beast(BeastId id, String kind, LandId land, SiteId lair, int woke, Optional<CultureId> namer,
                    List<HouseId> wronged, Optional<Slain> slain) {
    /** The builder of a lair: no people built it. */
    public static final CultureId WILD = new CultureId("wild");

    public Beast {
        wronged = List.copyOf(new TreeSet<>(wronged));
    }

    /** The hero who killed it, and the event. */
    public record Slain(PersonId by, Cause cause) {
    }

    public boolean alive() {
        return slain.isEmpty();
    }

    /** After a raid: the house it wronged joins the hunt, and the raided people name it if no one has. */
    public Beast raided(Optional<HouseId> house, Optional<CultureId> named) {
        List<HouseId> w = new ArrayList<>(wronged);
        house.ifPresent(w::add);
        return new Beast(id, kind, land, lair, woke, namer.or(() -> named), w, slain);
    }

    public Beast slainBy(PersonId hero, Cause cause) {
        return new Beast(id, kind, land, lair, woke, namer, wronged, Optional.of(new Slain(hero, cause)));
    }
}
