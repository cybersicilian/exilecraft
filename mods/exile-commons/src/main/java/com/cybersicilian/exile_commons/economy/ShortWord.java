package com.cybersicilian.exile_commons.economy;

import com.cybersicilian.exile.rules.economy.Appetite;
import com.cybersicilian.exile.rules.economy.Provisioning;
import java.util.Map;
import java.util.Optional;

/**
 * What a townsperson says their town is short of (#2124): the worst-met good in their own appetite on the town's last
 * day, below {@link #BELOW}, needs before wants, said once in plain words when talked to ("No fuel in town for two
 * days."). Demand shows in the world as well as in prices (docs/economy.md). No Minecraft types, so it is unit-tested.
 */
public final class ShortWord {
    /** A good met below this share of a person's portion is short enough to mention. */
    public static final double BELOW = 0.7;
    /** Met below this share, there is none of it to speak of: "No fuel", not "Not enough fuel". */
    public static final double NONE = 0.05;

    /** The lang key of the line, the good and the days it has been short (1 when it is only today). */
    public record Line(String key, String good, int days) {}

    private ShortWord() {
    }

    /**
     * The line for one person, if any good in their appetite went short: needs before wants, then the least met, then
     * by name so it is steady. {@code days} counts each good's days short in a row ({@link TownWants#shortDays}).
     */
    public static Optional<Line> of(Appetite person, Provisioning.Day day, Map<String, Integer> days) {
        String worst = null;
        boolean worstNeed = false;
        double worstMet = BELOW;
        for (var e : person.portions().entrySet()) {
            String good = e.getKey();
            if (e.getValue().perDay() <= 0 || !day.met().containsKey(good)) continue;
            double met = day.met(good);
            if (met >= BELOW) continue;
            boolean need = e.getValue().kind() == Appetite.Kind.NEED;
            boolean better = worst == null || need && !worstNeed
                    || need == worstNeed && (met < worstMet || met == worstMet && good.compareTo(worst) < 0);
            if (better) {
                worst = good;
                worstNeed = need;
                worstMet = met;
            }
        }
        if (worst == null) return Optional.empty();
        int n = Math.max(1, days.getOrDefault(worst, 1));
        String key = "exile_commons.talk.short." + (worstMet < NONE ? "none" : "low") + (n > 1 ? "_days" : "");
        return Optional.of(new Line(key, worst, n));
    }
}
