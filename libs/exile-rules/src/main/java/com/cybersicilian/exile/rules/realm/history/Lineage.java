package com.cybersicilian.exile.rules.realm.history;

import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;

import java.util.Optional;

/** A long-dead person folded down to the bones of a family tree (name kept), so the living list stays small. */
public record Lineage(PersonId id, HouseId house, String given, int ordinal, int bornTurn, int diedTurn,
                      Optional<PersonId> parent) {
}
