package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Plot;

/**
 * A design on a player's life or goods (docs/exile-ai.md § Plots on players): one of the realm's own plots on their
 * house, or a rival's ({@link Rivalries}). It strikes only after its sign was told, a season at least before.
 */
public record Scheme(String id, PersonId plotter, Plot.Method method, Plot.Sign sign) {
}
