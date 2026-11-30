package com.cybersicilian.exile_commons.town;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiPredicate;

/**
 * Who is away from their job today, by any mod's rule (Legends' Calling: a maker answering it at their station,
 * #172). Someone away produces nothing and takes no work seat in {@code Settlement}'s daily step; their needs and
 * mood go on as usual. No rules registered: nobody is away.
 */
public final class Absences {
    private static final List<BiPredicate<Settlement, Townsperson>> RULES = new CopyOnWriteArrayList<>();

    private Absences() {
    }

    public static void register(BiPredicate<Settlement, Townsperson> away) {
        RULES.add(away);
    }

    public static boolean away(Settlement town, Townsperson person) {
        for (BiPredicate<Settlement, Townsperson> r : RULES) if (r.test(town, person)) return true;
        return false;
    }
}
