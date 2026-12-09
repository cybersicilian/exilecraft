package com.cybersicilian.exile.rules.crime;

/**
 * Heat: how badly one holding's law wants a player (docs/crime/README.md). Each crime a witness carries to the law adds
 * heat (its severity times the holding's {@link Charter#weight}); heat fades day by day; its {@link Band} says what
 * the town's guards do about it. The bounty, fine and sentence all follow from heat and the charter. Pure.
 *
 * <p>Lane 1 of the law (#1427) owns the numbers; these are a sound start and the shape the other lanes code against.
 */
public final class Heat {
    /** What the watch does. CLEAN: nothing. SUSPECT: guards watch you, shops are cool. WANTED: guards stop you. OUTLAW: guards attack on sight. */
    public enum Band { CLEAN, SUSPECT, WANTED, OUTLAW }

    /** Heat at which each band starts. */
    public static final int SUSPECT = 1, WANTED = 4, OUTLAW = 20;
    /** Heat lost each in-game day with no new crime. */
    public static final int FADE_PER_DAY = 1;

    private Heat() {}

    /** The heat one carried report of {@code crime} adds under {@code charter}: severity times weight, at least 1 when it counts. */
    public static int of(Crime crime, Charter charter) {
        double w = charter.weight(crime.kind());
        if (w <= 0) return 0;
        long valueHeat = crime.valueCopper() / 500;   // every 5 silver taken adds a point
        return (int) Math.max(1, Math.round(crime.kind().severity() * w) + Math.min(valueHeat, 5));
    }

    public static Band band(int heat) {
        if (heat >= OUTLAW) return Band.OUTLAW;
        if (heat >= WANTED) return Band.WANTED;
        if (heat >= SUSPECT) return Band.SUSPECT;
        return Band.CLEAN;
    }

    /** Heat left after {@code days} quiet days. */
    public static int fade(int heat, long days) {
        return (int) Math.max(0, heat - Math.max(0, days) * FADE_PER_DAY);
    }

    /** The bounty on the board, in copper. */
    public static long bounty(int heat, Charter charter) {
        return Math.max(0, heat) * charter.copperPerHeat();
    }

    /** The fine a guard asks to settle it now, in copper. */
    public static long fine(int heat, Charter charter) {
        return Math.round(bounty(heat, charter) * charter.fineShare());
    }

    /** Real seconds in a cell to serve it off. */
    public static int sentenceSeconds(int heat, Charter charter) {
        return Math.max(0, heat) * charter.jailSecondsPerHeat();
    }

    /** A player's standing with one holding, from its heat and charter. */
    public static Standing standing(java.util.UUID town, java.util.UUID player, int heat, Charter charter) {
        return new Standing(town, player, heat, band(heat), bounty(heat, charter), fine(heat, charter),
                sentenceSeconds(heat, charter));
    }
}
