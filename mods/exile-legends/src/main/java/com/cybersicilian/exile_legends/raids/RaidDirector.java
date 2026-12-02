package com.cybersicilian.exile_legends.raids;

import com.cybersicilian.exile.rules.story.Blow;
import com.cybersicilian.exile.rules.story.Pacing;
import com.cybersicilian.exile.rules.story.Tension;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;

/**
 * The raid rules (Living world tab, idea 6), with no Minecraft types: which town is raided tonight, how big the band
 * is and what it is made of, when a raid ends, where a leader who got away makes camp, and what it is called. The
 * glue ({@code RaidManager}) spawns the mobs and reads their deaths.
 *
 * <p>Caps: one raid on the whole server at a time, at most one roll per night, and only a town whose pace allows it
 * ({@link Pacing}, #1718): after a raid, or anything as loud, it rests.
 */
public final class RaidDirector {
    /** Below this pressure a town is not worth a raid. */
    public static final double THRESHOLD = 30;
    /** Chance per night at the threshold; rises with pressure, to at most {@link #MAX_CHANCE}. */
    public static final double BASE_CHANCE = 0.08;
    public static final double MAX_CHANCE = 0.35;
    public static final int MIN_BAND = 3;
    public static final int MAX_BAND = 10;
    public static final int LAIR_MIN = 300;
    public static final int LAIR_MAX = 600;

    /** Raiders of a band, by what they are (the glue maps each to a vanilla mob). */
    public enum Role { MELEE, SHIELDED, RANGED, CLIMBER, SAPPER }

    /** Why a raid ended. */
    public enum End { NONE, LEADER_ESCAPED, LEADER_SLAIN, BAND_FADED }

    private static final List<ThreatPressure> SOURCES = new CopyOnWriteArrayList<>(
            List.of(ThreatPressure.SIZE, ThreatPressure.WEALTH));

    private RaidDirector() {
    }

    /** Adds a pressure source (RaidsInit adds the two of smoke). Sources add up. */
    public static void addSource(ThreatPressure source) {
        SOURCES.add(source);
    }

    public static double pressure(ThreatPressure.TownThreat town) {
        double sum = 0;
        for (ThreatPressure s : SOURCES) sum += s.pressure(town);
        return sum;
    }

    /** {@link #pressure} as a town this hurt draws it (#1719): a raid's odds and its band are read from this. */
    public static double pressure(ThreatPressure.TownThreat town, Pacing pace, Tension tension) {
        return pace.ease(tension, pressure(town));
    }

    /** What draws raiders to a town most: the biggest source that is told, or none when none of them draws. */
    public static Optional<RaidCause> cause(ThreatPressure.TownThreat town) {
        return cause(town, SOURCES);
    }

    static Optional<RaidCause> cause(ThreatPressure.TownThreat town, Collection<ThreatPressure> sources) {
        return sources.stream().filter(s -> s.cause().isPresent() && s.pressure(town) > 0)
                .max(Comparator.comparingDouble(s -> s.pressure(town))).flatMap(ThreatPressure::cause);
    }

    public static double chance(double pressure) {
        if (pressure < THRESHOLD) return 0;
        return Math.min(MAX_CHANCE, BASE_CHANCE + (pressure - THRESHOLD) / 200.0);
    }

    /**
     * Tonight's target, if any. {@code eligible} are towns where a raid could be seen (a player near). Each town's
     * pace may hold it back, its hurt eases its pressure, and a long quiet raises its chance, to at most
     * {@link #MAX_CHANCE}.
     */
    public static Optional<UUID> choose(Collection<ThreatPressure.TownThreat> eligible, Pacing pace,
                                        Function<UUID, Tension> tension, boolean raidActive, Random rng) {
        if (raidActive) return Optional.empty();
        UUID top = null;
        double most = 0;
        for (ThreatPressure.TownThreat t : eligible) {
            Tension now = tension.apply(t.id());
            double pressure = pressure(t, pace, now);
            if (pressure < THRESHOLD || pressure <= most || !pace.may(now, Blow.RAID)) continue;
            top = t.id();
            most = pressure;
        }
        if (top == null) return Optional.empty();
        double odds = pace.odds(tension.apply(top), chance(most), MAX_CHANCE);
        return rng.nextDouble() < odds ? Optional.of(top) : Optional.empty();
    }

    /** Band size (the leader not counted): 3 at the threshold, one more per 12 pressure, at most 10. */
    public static int bandSize(double pressure) {
        int n = MIN_BAND + (int) Math.max(0, (pressure - THRESHOLD) / 12);
        return Math.min(MAX_BAND, n);
    }

    /**
     * The band: melee raiders, with a third of them (at least one) changed by the leader's trick. Fire ward
     * changes no one's kind (the glue wards them all); sappers are at most two.
     */
    public static List<Role> band(int size, Trick trick) {
        List<Role> out = new ArrayList<>();
        int changed = switch (trick) {
            case NONE, FIRE_WARD -> 0;
            case SAPPERS -> Math.min(2, Math.max(1, size / 3));
            case SHIELDS -> Math.max(1, size / 2);
            default -> Math.max(1, size / 3);
        };
        Role special = switch (trick) {
            case SHIELDS -> Role.SHIELDED;
            case RANGED -> Role.RANGED;
            case CLIMBERS -> Role.CLIMBER;
            case SAPPERS -> Role.SAPPER;
            default -> Role.MELEE;
        };
        for (int i = 0; i < size; i++) out.add(i < changed ? special : Role.MELEE);
        return out;
    }

    /**
     * Checked a few times a minute while a raid runs. A leader slain ends it; a leader alive escapes at dawn or
     * when fewer than a third of its band still stand; a band gone with no leader in sight fades.
     */
    public static End check(boolean leaderAlive, boolean leaderLoaded, int bandAlive, int bandTotal, boolean dawn) {
        if (!leaderAlive) return End.LEADER_SLAIN;
        if (dawn || bandAlive * 3 < bandTotal) return End.LEADER_ESCAPED;
        if (!leaderLoaded && bandAlive == 0) return End.BAND_FADED;
        return End.NONE;
    }

    /** Where a leader who got away makes camp: 300 to 600 blocks from its town, any direction. */
    public static int[] lair(int townX, int townZ, Random rng) {
        double angle = rng.nextDouble() * Math.PI * 2;
        double dist = LAIR_MIN + rng.nextDouble() * (LAIR_MAX - LAIR_MIN);
        return new int[] {townX + (int) Math.round(Math.cos(angle) * dist), townZ + (int) Math.round(Math.sin(angle) * dist)};
    }
}
