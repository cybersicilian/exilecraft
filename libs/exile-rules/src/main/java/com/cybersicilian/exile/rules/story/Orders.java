package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.story.Reward.Title.Rank;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Order lines: Skyrim's faction questlines on the R8 titles. A house's line is service that climbs its titles (Friend
 * of the realm, Warden of its roads) and then the house's own crisis, the questline the director already chose for it.
 * Its endings are the crisis's, so the line ends in the house's real history.
 */
final class Orders {
    private Orders() {
    }

    static Questline wrap(Questline crisis, StoryWorld w) {
        Ref patron = crisis.role(Role.PATRON).orElseThrow();
        HouseId h = w.houseOf(((Ref.PersonRef) patron).id()).orElseThrow();
        Ref.HouseRef house = Ref.of(h);
        String base = "story.order_line";
        List<Undertaking> u = new ArrayList<>();
        List<Objective> friend = new ArrayList<>();
        w.at(h).ifPresent(l -> friend.add(Objective.of(Verb.REACH, l, Optional.of(l))));
        friend.add(Objective.of(Verb.TALK, patron, w.landOf(patron).map(l -> Ref.of(l))));
        u.add(Undertaking.of(Beat.SERVICE, base + ".friend", friend, List.of(Reward.title(Rank.FRIEND, house))));
        w.seatTown(h).ifPresent(t -> u.add(Undertaking.of(Beat.SERVICE, base + ".warden",
                List.of(Objective.of(Verb.DEFEND, Ref.of(t.id()), w.at(t.land()))),
                List.of(Reward.title(Rank.WARDEN, house)))));
        u.addAll(crisis.undertakings());
        return new Questline("order:" + crisis.id(), Archetype.ORDER_LINE, Optional.of(crisis.archetype()),
                crisis.shape(), crisis.hook(), crisis.band(), crisis.cast(), u, crisis.endings(), crisis.telling(),
                base + "." + crisis.archetype().name().toLowerCase(Locale.ROOT));
    }
}
