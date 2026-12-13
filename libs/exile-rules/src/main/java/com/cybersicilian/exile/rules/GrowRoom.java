package com.cybersicilian.exile.rules;

import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

/**
 * The grow room (docs/food-late.md § One rule underneath, #2382): where the sky or the air fails a crop, it grows only
 * in a room that makes up for it. One rule judges the room around a crop, read from the one room scanner's
 * {@link RoomSummary}. Three tests, in the order a builder meets them:
 * <ol>
 *   <li>{@link Test#LIT}: the room is closed and has one lit grow light per {@link Spec#floorPerLamp} floor columns
 *       (at least one). Needed wherever the sky fails a crop ({@link #needs}).</li>
 *   <li>{@link Test#SEALED}: the clean room's own SEALED test ({@link CleanRoom}), called, not copied.</li>
 *   <li>{@link Test#FILTERED}: the clean room's own filter count for the room's volume.</li>
 * </ol>
 * A place says which tests it needs; most places need none, and then nothing is scanned. The numbers are data (Exile
 * Core's {@code exile/grow_room/*.json} and {@code exile/clean_room/*.json}); this class is the rule.
 */
public final class GrowRoom {
    private GrowRoom() {}

    /** What a room can fail, in the order it is checked. */
    public enum Test {
        LIT, SEALED, FILTERED;

        public String id() { return name().toLowerCase(); }
    }

    /** The clean greenhouse's needs (Act 7, #2385): sealed and filtered, so smog neither slows nor taints a crop. */
    public static final Set<Test> CLEAN_AIR = Set.copyOf(EnumSet.of(Test.SEALED, Test.FILTERED));

    /**
     * @param floorPerLamp floor columns one grow light covers (16: a 4x4 patch per lamp)
     * @param minSkyLight  sky light at the crop below which the sky fails it (underground, low sun)
     */
    public record Spec(int floorPerLamp, int minSkyLight) {
        public static final Spec DEFAULT = new Spec(16, 10);

        public Spec {
            floorPerLamp = Math.max(1, floorPerLamp);
            minSkyLight = Math.max(0, Math.min(15, minSkyLight));
        }
    }

    /**
     * Where a crop stands, as the sky sees it.
     *
     * @param sunless   a sunless place (the Otherside, the End): the sky never lights it
     * @param skyLight  sky light at the crop, 0-15, without the time of day
     * @param offSeason the crop is out of its season here
     * @param vacuum    an airless place (the Moon, orbit, #1075): a crop grows only in a sealed room
     */
    public record Place(boolean sunless, int skyLight, boolean offSeason, boolean vacuum) {
        public Place(boolean sunless, int skyLight, boolean offSeason) { this(sunless, skyLight, offSeason, false); }
    }

    /**
     * @param failed      the first needed test the room fails; empty when it passes all it needs
     * @param lamps       lit grow lights found
     * @param lampsNeeded grow lights its floor needs
     */
    public record Verdict(Optional<Test> failed, int lamps, int lampsNeeded) {
        public static final Verdict PASS = new Verdict(Optional.empty(), 0, 0);

        public boolean passes() { return failed.isEmpty(); }
    }

    /**
     * The tests a crop in {@code place} needs: LIT wherever the sky fails it (sunless, dark or out of season), SEALED
     * wherever there is no air (#1075).
     */
    public static Set<Test> needs(Place place, Spec spec) {
        Set<Test> out = EnumSet.noneOf(Test.class);
        if (skyFails(place, spec)) out.add(Test.LIT);
        if (place.vacuum()) out.add(Test.SEALED);
        return out;
    }

    /** Does the sky fail a crop here? A sunless place, sky light under {@link Spec#minSkyLight}, or an off season. */
    public static boolean skyFails(Place place, Spec spec) {
        return place.sunless() || place.skyLight() < spec.minSkyLight() || place.offSeason();
    }

    /** Grow lights a room covering {@code floorArea} columns needs: one per {@link Spec#floorPerLamp}, at least one. */
    public static int lampsNeeded(int floorArea, Spec spec) {
        return Math.max(1, ceilDiv(Math.max(0, floorArea), spec.floorPerLamp()));
    }

    /** The LIT test alone: closed, with enough lit grow lights for its floor. */
    public static boolean lit(RoomClimate.Effects room, Spec spec) {
        return room.enclosed() && room.lamps() >= lampsNeeded(room.floorArea(), spec);
    }

    /**
     * Judges the room around a crop for the tests it {@code needs}, checked in {@link Test} order; the first failed one
     * is named. SEALED and FILTERED are the clean room's ({@code clean}); its SURFACES test is not used, since a
     * greenhouse is meant to hold crops. A null room (no open cell by the crop) fails the first test needed.
     */
    public static Verdict judge(RoomSummary room, Set<Test> needs, Spec spec, CleanRoom.Spec clean) {
        if (needs.isEmpty()) return Verdict.PASS;
        RoomClimate.Effects fx = room == null ? RoomClimate.Effects.NONE : room.climate();
        int needed = lampsNeeded(fx.floorArea(), spec);
        CleanRoom.Verdict cv = room == null || !(needs.contains(Test.SEALED) || needs.contains(Test.FILTERED))
                ? null : CleanRoom.judge(room, clean);
        for (Test t : Test.values()) {
            if (!needs.contains(t)) continue;
            boolean ok = room != null && switch (t) {
                case LIT -> lit(fx, spec);
                case SEALED -> cv.failed().orElse(null) != CleanRoom.Test.SEALED;
                case FILTERED -> cv.filters() >= cv.filtersNeeded();
            };
            if (!ok) return new Verdict(Optional.of(t), fx.lamps(), needed);
        }
        return new Verdict(Optional.empty(), fx.lamps(), needed);
    }

    /**
     * Carbon dioxide feeds a grow room's crops (#3120): a crop that has just grown in a room that passes LIT may take
     * a second step at once, the likelier the more carbon dioxide the air around the room holds, and each such step
     * takes a little of it out of the air. So a burner kept beside a lamp-lit house earns its smoke, and the house
     * thins the carbon dioxide of the yard it stands in. Soot still slows the same crops unless the house is clean.
     *
     * @param fullAt carbon dioxide (the chunk's air times its carbon dioxide share) at which the chance is whole
     * @param bonus  the chance of a second step at {@code fullAt} or more
     * @param uptake carbon dioxide one second step takes out of the air
     */
    public record Carbon(double fullAt, double bonus, double uptake) {
        /** One lit kiln's or campfire's worth of air (about 30 of carbon dioxide) feeds a house fully. */
        public static final Carbon DEFAULT = new Carbon(30, 0.5, 0.05);

        public Carbon {
            fullAt = Math.max(1e-6, fullAt);
            bonus = Math.max(0, Math.min(1, bonus));
            uptake = Math.max(0, uptake);
        }
    }

    /** The chance a crop that just grew in a lit room grows a second step, for the carbon dioxide in its air. */
    public static double carbonFeed(double carbonDioxide, Carbon c) {
        if (!(carbonDioxide > 0)) return 0;
        return c.bonus() * Math.min(1, carbonDioxide / c.fullAt());
    }

    private static int ceilDiv(int a, int b) { return (a + b - 1) / b; }
}
