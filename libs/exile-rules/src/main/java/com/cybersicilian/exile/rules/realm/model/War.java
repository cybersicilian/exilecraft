package com.cybersicilian.exile.rules.realm.model;

import com.cybersicilian.exile.rules.realm.event.Cause;
import com.cybersicilian.exile.rules.realm.model.Ids.HoldingId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.WarId;

import java.util.List;

/** A war between two houses over one goal holding. Score -100..100; positive favours the attacker. */
public record War(WarId id, HouseId attacker, HouseId defender, List<HouseId> alliesA, List<HouseId> alliesD,
                  Casus casus, HoldingId goal, int score, int startTurn, int levyStartA, int levyStartD, Cause cause) {
    public enum Casus { CLAIM, CONTEST, REVOLT, CONQUEST, HOSTILITY }

    public War {
        alliesA = List.copyOf(alliesA);
        alliesD = List.copyOf(alliesD);
    }

    public War withScore(int sc) {
        return new War(id, attacker, defender, alliesA, alliesD, casus, goal, Math.max(-100, Math.min(100, sc)),
                startTurn, levyStartA, levyStartD, cause);
    }

    public boolean involves(HouseId h) {
        return attacker.equals(h) || defender.equals(h) || alliesA.contains(h) || alliesD.contains(h);
    }
}
