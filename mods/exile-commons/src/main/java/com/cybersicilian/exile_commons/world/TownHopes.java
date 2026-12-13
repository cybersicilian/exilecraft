package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.Optional;
import java.util.function.BiFunction;

/**
 * What a townsperson hopes to see in their town's stores, as another mod knows it (Exile Legends' wants, #1899).
 * While the stores hold none of it, the person asks a player for it as an everyday errand ({@link TownErrands}), so
 * it shows in talk, on the quest tracker and on the notice board like any other.
 */
public final class TownHopes {
    private TownHopes() {}

    /** The commodity a person hopes for, or empty; nobody hopes for anything until a mod sets this. */
    public static volatile BiFunction<Settlement, Townsperson, Optional<String>> good = (s, p) -> Optional.empty();
}
