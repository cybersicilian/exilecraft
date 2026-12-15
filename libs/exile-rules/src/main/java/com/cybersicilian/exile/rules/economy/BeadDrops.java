package com.cybersicilian.exile.rules.economy;

import com.cybersicilian.exile.rules.Scaling;

import java.util.List;
import java.util.Map;

/**
 * What a monster's death pays in beads (Ian, 2026-12-14: "every mob should have a bead reward like terraria's coin
 * rewards", #3487). As in Terraria, every hostile mob has a worth, a tougher one a higher worth, and a kill drops that
 * worth, give or take a spread, as the fewest beads ({@link com.cybersicilian.exile.rules.Coins#split}).
 *
 * <p>The worth is one table, not a number in each loot table: a common mob's worth at each act (the act's level band
 * of {@link Scaling#ACT_BANDS}, standing at the band's middle, with the geometric step between two middles for a
 * level between them, as {@code RoleBudget} does for health and damage), times the mob's role, times an elite's
 * share. A hostile mob with no role (another mod's creature nobody listed) is sized by its own health against a
 * common mob's, inside a window, so nothing hostile pays nothing. Amounts are counted in garnets, the smallest bead.
 *
 * <p>Bosses are not in this: a boss's reward is a count of whole beads named in its own loot table (Ian,
 * 2026-12-13). Nor are kills no player made, so a farm mints no money ({@link #pays}).
 */
public final class BeadDrops {
    private BeadDrops() {}

    /**
     * How a hostile mob without a role is sized: its native max health over {@code healthPerCommon} (a common mob's
     * health where the mods' native numbers sit), kept inside {@code [min, max]}.
     */
    public record Unlisted(double healthPerCommon, double min, double max) {
        public Unlisted {
            if (!(healthPerCommon > 0) || !(min > 0) || !(max >= min)) throw new IllegalArgumentException("unlisted window");
        }

        double factor(double nativeHealth) {
            if (!(nativeHealth > 0)) return min;
            return Math.max(min, Math.min(max, nativeHealth / healthPerCommon));
        }
    }

    /**
     * The table. {@code acts} is a common mob's worth in garnets at each act, index = act (at least one, each at least
     * 1, never falling); {@code roles} a role's share of it; {@code elite} what an elite's worth is multiplied by;
     * {@code spread} how far a kill's pay strays either side of the worth (0.25 pays 75% to 125%).
     */
    public record Table(List<Long> acts, Map<String, Double> roles, Unlisted unlisted, double elite, double spread) {
        public Table {
            acts = List.copyOf(acts);
            roles = Map.copyOf(roles);
            if (acts.isEmpty()) throw new IllegalArgumentException("no act worths");
            long last = 0;
            for (long worth : acts) {
                if (worth < 1 || worth < last) throw new IllegalArgumentException("act worths start at 1 and never fall: " + acts);
                last = worth;
            }
            for (var role : roles.entrySet()) {
                if (!(role.getValue() > 0)) throw new IllegalArgumentException("role share must be above 0: " + role.getKey());
            }
            if (unlisted == null) throw new IllegalArgumentException("no window for unlisted mobs");
            if (!(elite >= 1)) throw new IllegalArgumentException("an elite never pays less: " + elite);
            if (!(spread >= 0 && spread < 1)) throw new IllegalArgumentException("spread is 0 up to 1: " + spread);
        }
    }

    /** The numbers the pack ships ({@code data/exile_commons/exile/bead_drops/drops.json} holds the same). */
    public static final Table DEFAULT = new Table(
            List.of(12L, 20L, 35L, 60L, 100L, 170L, 300L, 500L, 850L, 1500L, 2500L),
            Map.of("swarm", 0.5, "common", 1.0, "skirmisher", 1.5, "bruiser", 5.0),
            new Unlisted(20, 0.5, 10), 5, 1.0 / 3);

    /** May this death pay at all: a hostile mob that is no boss, killed by a real player (no machine's fake one). */
    public static boolean pays(boolean hostile, boolean boss, boolean killedByPlayer, boolean fakePlayer) {
        return hostile && !boss && killedByPlayer && !fakePlayer;
    }

    /** A common mob's worth at a level: its act's worth at the band's middle, the geometric step between middles. */
    public static double common(Table table, int level) {
        List<Long> acts = table.acts();
        int last = Math.min(acts.size(), Scaling.ACT_BANDS.length) - 1;
        if (level <= mid(0)) return acts.get(0);
        for (int act = 0; act < last; act++) {
            double a = mid(act), b = mid(act + 1);
            if (level < b) {
                double t = (level - a) / (b - a);
                return acts.get(act) * Math.pow((double) acts.get(act + 1) / acts.get(act), t);
            }
        }
        return acts.get(last);
    }

    /** The role's share; a mob with no role, or one the table doesn't name, is sized by its own health. */
    public static double share(Table table, String role, double nativeHealth) {
        Double listed = role == null ? null : table.roles().get(role);
        return listed != null ? listed : table.unlisted().factor(nativeHealth);
    }

    /** The mob's worth in garnets before the spread, at least 1. */
    public static double worth(Table table, int level, String role, double nativeHealth, boolean elite) {
        return Math.max(1, common(table, level) * share(table, role, nativeHealth) * (elite ? table.elite() : 1));
    }

    /**
     * What one kill pays, in garnets: the worth strayed by the spread ({@code unit} in [0, 1): 0 the least, just under
     * 1 the most), rounded, and never less than one garnet, so every paying kill drops a bead.
     */
    public static long roll(Table table, int level, String role, double nativeHealth, boolean elite, double unit) {
        double u = Math.max(0, Math.min(1, unit));
        double strayed = worth(table, level, role, nativeHealth, elite) * (1 - table.spread() + 2 * table.spread() * u);
        return Math.max(1, Math.round(strayed));
    }

    private static double mid(int act) {
        return (Scaling.ACT_BANDS[act][0] + Scaling.ACT_BANDS[act][1]) / 2.0;
    }
}
