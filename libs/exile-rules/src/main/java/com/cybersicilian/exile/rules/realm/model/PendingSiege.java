package com.cybersicilian.exile.rules.realm.model;

import com.cybersicilian.exile.rules.realm.model.Ids.TownId;
import com.cybersicilian.exile.rules.realm.model.Ids.WarId;

import java.util.Comparator;

/** A siege raised near players, fought on-screen; it settles off-screen at the deadline if nobody fights it. */
public record PendingSiege(WarId war, TownId town, int raisedTurn, int deadlineTurn) {
    public static final Comparator<PendingSiege> ORDER = Comparator.comparing(PendingSiege::war)
            .thenComparing(PendingSiege::town);
}
