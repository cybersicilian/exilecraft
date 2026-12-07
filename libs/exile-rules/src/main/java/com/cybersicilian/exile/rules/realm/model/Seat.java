package com.cybersicilian.exile.rules.realm.model;

import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;

import java.util.Comparator;

/**
 * A player's character in the realm records (docs/realms.md R8, docs/plans/ck3-layer.md): the person who stands for
 * them, so they hold titles, wed, inherit, are plotted on and plot by the same rules as anyone. {@code character} is
 * the game's character id (Characters.id, a UUID), the only player detail that leaves the server. A seated person
 * never dies of age, plague, flood or a starfall; the game decides what happens to the character.
 */
public record Seat(String character, PersonId person) {
    public static final Comparator<Seat> ORDER = Comparator.comparing(Seat::character);
}
