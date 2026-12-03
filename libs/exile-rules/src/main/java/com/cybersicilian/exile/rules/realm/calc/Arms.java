package com.cybersicilian.exile.rules.realm.calc;

import java.util.SplittableRandom;

/**
 * A house's arms, read from its banner seed ({@code House.bannerSeed}): a field, a charge and how the charge lies,
 * kept to the heraldic rule of tincture (a metal on a colour, or a colour on a metal) so the arms read at a distance.
 * Colours are Minecraft's dye ids (0 white ... 15 black), so the glue paints them with the dye's own colour. The same
 * seed always gives the same arms. Pure; the toll posts wear them (#1914), and banners and town flags can.
 */
public record Arms(int field, int charge, Division division) {
    /** The metals: white (argent) and yellow (or). */
    static final int[] METALS = {0, 4};
    /** The colours: red, blue, black, green, purple and brown (murrey). */
    static final int[] COLOURS = {14, 11, 15, 13, 10, 12};

    /** How the charge lies on the field. Every one is drawn with upright rectangles. */
    public enum Division {
        /** A band across the middle. */
        FESS,
        /** A band down the middle. */
        PALE,
        /** The top third. */
        CHIEF,
        /** The field cut in four, the charge in the top left and bottom right. */
        QUARTERLY,
        /** A border round the field. */
        BORDURE,
        /** A cross, its arms to the edges. */
        CROSS
    }

    public Arms {
        if (field < 0 || field > 15 || charge < 0 || charge > 15 || field == charge || division == null) {
            throw new IllegalArgumentException("arms need two different dye colours and a division");
        }
    }

    /** The arms a banner seed gives. */
    public static Arms of(long seed) {
        SplittableRandom r = new SplittableRandom(seed);
        int metal = METALS[r.nextInt(METALS.length)];
        int colour = COLOURS[r.nextInt(COLOURS.length)];
        boolean metalField = r.nextBoolean();
        Division d = Division.values()[r.nextInt(Division.values().length)];
        return metalField ? new Arms(metal, colour, d) : new Arms(colour, metal, d);
    }

    /** Whether a dye id is a metal (white or yellow). */
    public static boolean metal(int dye) {
        for (int m : METALS) if (m == dye) return true;
        return false;
    }

    /**
     * The charge's rectangles on a field {@code w} by {@code h} (any unit; y down from the top), as
     * {@code {x0, y0, x1, y1}} rows.
     */
    public double[][] charges(double w, double h) {
        return switch (division) {
            case FESS -> new double[][] {{0, h / 3, w, 2 * h / 3}};
            case PALE -> new double[][] {{w / 3, 0, 2 * w / 3, h}};
            case CHIEF -> new double[][] {{0, 0, w, h / 3}};
            case QUARTERLY -> new double[][] {{0, 0, w / 2, h / 2}, {w / 2, h / 2, w, h}};
            case BORDURE -> {
                double b = Math.min(w, h) / 6;
                yield new double[][] {{0, 0, w, b}, {0, h - b, w, h}, {0, b, b, h - b}, {w - b, b, w, h - b}};
            }
            case CROSS -> new double[][] {{0, 2 * h / 5, w, 3 * h / 5}, {2 * w / 5, 0, 3 * w / 5, 2 * h / 5},
                    {2 * w / 5, 3 * h / 5, 3 * w / 5, h}};
        };
    }
}
