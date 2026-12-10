package com.cybersicilian.exile.rules.combat;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A hostile mob normalised to its role's budget at its level (docs/progression/balance.md § 2-4, #2250). The budgets
 * are the yardstick's per act (a role's max health and raw damage windows against the on-band player of that act,
 * {@code docs/progression/balance/yardstick.json}); each act's row stands at the middle of its level band, and a level
 * between two middles takes the geometric step between their rows, so one level never matters and fifty always do.
 *
 * <p>The mob keeps its shape: its own health over damage, against the role's at Act 0 (where the mods' native numbers
 * sit), tilts it inside the window. A glass cannon lands high in the damage window and low in the health one, a tank
 * the other way; only the totals move, and the window clamps the tilt. A mob with no native melee damage (ranged
 * mobs, casters) counts as the role's middle damage at Act 0. Health follows the player's damage and damage follows
 * the player's effective health, because the windows were written that way (§ 3), so there is no single growth
 * factor to one-shot a late kit. The same arithmetic is in {@code tools/progression/mob_budgets.py}.
 */
public final class RoleBudget {
    private RoleBudget() {}

    /** A [low, high] window. */
    public record Window(double low, double high) {
        public double mid() { return (low + high) / 2; }

        public double clamp(double v) { return Math.max(low, Math.min(high, v)); }

        public boolean holds(double v) { return v >= low - 1.0E-6 && v <= high + 1.0E-6; }

        Window toward(Window to, double t) { return new Window(geo(low, to.low, t), geo(high, to.high, t)); }
    }

    /** One role's max health and raw damage windows in one act. */
    public record Row(Window health, Window damage) {
        Row toward(Row to, double t) { return new Row(health.toward(to.health, t), damage.toward(to.damage, t)); }
    }

    /** One act's rows by role, with the act's level band ({@code Scaling.ACT_BANDS}). */
    public record Act(int act, int low, int high, Map<String, Row> roles) {
        public double mid() { return (low + high) / 2.0; }
    }

    /**
     * What the mob becomes: its max health and its hit, the factors over its own, and the role's damage growth since
     * Act 0 (what a blast scales by, since a blast's size is not its melee number).
     */
    public record Fit(double health, double damage, double healthFactor, double damageFactor, double growth) {}

    /** The role's windows at a level: the nearest act row outside the middles, the geometric step between them inside. */
    public static Optional<Row> window(List<Act> acts, String role, int level) {
        List<Act> with = acts.stream().filter(a -> a.roles().containsKey(role))
                .sorted(Comparator.comparingInt(Act::act)).toList();
        if (with.isEmpty()) return Optional.empty();
        Act first = with.get(0);
        if (level <= first.mid()) return Optional.of(first.roles().get(role));
        for (int i = 0; i + 1 < with.size(); i++) {
            Act a = with.get(i), b = with.get(i + 1);
            if (level < b.mid()) {
                double t = (level - a.mid()) / (b.mid() - a.mid());
                return Optional.of(a.roles().get(role).toward(b.roles().get(role), t));
            }
        }
        return Optional.of(with.get(with.size() - 1).roles().get(role));
    }

    /**
     * The mob's budgeted numbers at a level, from its native max health and melee damage ({@code <= 0} when it has
     * none); empty when the role has no row or the mob has no health of its own.
     */
    public static Optional<Fit> fit(List<Act> acts, String role, int level, double nativeHealth, double nativeDamage) {
        if (!(nativeHealth > 0)) return Optional.empty();
        Optional<Row> at = window(acts, role, level), base = window(acts, role, 0);
        if (at.isEmpty() || base.isEmpty()) return Optional.empty();
        Row r = at.get(), b = base.get();
        double d0 = nativeDamage > 0 ? nativeDamage : b.damage().mid();
        double tilt = Math.sqrt((nativeHealth / d0) / (b.health().mid() / b.damage().mid()));
        double health = r.health().clamp(r.health().mid() * tilt);
        double damage = r.damage().clamp(r.damage().mid() / tilt);
        return Optional.of(new Fit(health, damage, health / nativeHealth, damage / d0, r.damage().mid() / b.damage().mid()));
    }

    private static double geo(double a, double b, double t) {
        return a > 0 && b > 0 ? Math.exp(Math.log(a) * (1 - t) + Math.log(b) * t) : a + (b - a) * t;
    }
}
