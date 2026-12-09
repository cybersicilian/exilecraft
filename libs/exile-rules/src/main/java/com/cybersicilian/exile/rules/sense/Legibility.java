package com.cybersicilian.exile.rules.sense;

import java.util.Locale;

/**
 * How well a character makes out writing in the world, by their Reading skill (Ian, 2026-12-03: "a Reading skill [...]
 * that affects just how well you can read written text in books, signs, etc. (not in the UI, blessedly, just actually
 * in the world)"; docs/reading.md). Pure rules: the sign and book renderers ask {@link #clarity} and write the text
 * through {@link #read}. Menus, tooltips, the Ledger and item names never pass through here.
 *
 * <p>A piece of writing has a <b>clarity</b>, 0..1: the share of words made out, hardest last. Untrained, close up in
 * good light, an original reads at {@link #UNTRAINED}; at {@link #PLAIN_PRINT} it reads whole. Three things smudge it:
 * distance (a sign past your {@link #reach}), dim light (under {@link #DIM}, until {@link #LAMPLIGHT}; glow ink is
 * always lit) and copying (a copy or a draft, until {@link #FAIR_COPY}; a tattered copy, until {@link #WELL_READ}).
 * Your own hand always reads.
 *
 * <p>A word not made out is <b>misread</b>, not hidden: some of its letters show as look-alikes ("bridge" as "bnidqe"),
 * always the same ones for the same word, so the shape stays and a guess is possible. Words of up to
 * {@link #SHORT} letters, digits and punctuation always read, so numbers on a sign never lie.
 */
public final class Legibility {
    /** Reading's fixed unlocks. */
    public static final int PLAIN_PRINT = 20, FAIR_COPY = 45, LAMPLIGHT = 70, WELL_READ = 99;
    /** The share of words an untrained reader makes out of a near, well-lit original. */
    public static final double UNTRAINED = 0.6;
    /** How far a sign reads in full, in blocks: untrained, and at 98 (from {@link #WELL_READ}, any distance). */
    public static final double REACH_UNTRAINED = 6, REACH_TRAINED = 24;
    /** Light (0..15) under which writing smudges until {@link #LAMPLIGHT}. */
    public static final int DIM = 7;
    /** The most clarity darkness takes, in pitch black, untrained. */
    public static final double DARK_LOSS = 0.6;
    /** The clarity each copy step takes, untrained (a copy, a copy of a copy), and a tattered book's. */
    public static final double COPY_LOSS = 0.2, TATTERED_LOSS = 0.6;
    /** A written book's generation past copies: vanilla's "Tattered". A draft (book and quill) reads as a copy. */
    public static final int TATTERED = 3, DRAFT = 1;
    /** Words this short always read. */
    public static final int SHORT = 3;
    /** The least share of a misread word's letters that show wrong. */
    static final double LEAST_WRONG = 0.3;

    private Legibility() {}

    // ---- Clarity ---------------------------------------------------------------------------------------------------

    /** The share of words made out of a near, well-lit original: {@link #UNTRAINED} untrained, all from Plain Print. */
    public static double base(int reading) {
        int r = Math.max(0, reading);
        return r >= PLAIN_PRINT ? 1 : UNTRAINED + (1 - UNTRAINED) * r / PLAIN_PRINT;
    }

    /** How far a sign reads in full, in blocks; infinite from Well Read. */
    public static double reach(int reading) {
        int r = Math.max(0, reading);
        if (r >= WELL_READ) return Double.POSITIVE_INFINITY;
        return REACH_UNTRAINED + (REACH_TRAINED - REACH_UNTRAINED) * r / (WELL_READ - 1);
    }

    /** The share of clarity left at {@code distance}: all within {@link #reach}, none at twice it. */
    public static double far(int reading, double distance) {
        double reach = reach(reading);
        if (!(distance > reach)) return 1;
        return Math.max(0, 1 - (distance - reach) / reach);
    }

    /** The clarity {@code light} (0..15) takes: none from {@link #DIM} up or from Lamplight, else up to {@link #DARK_LOSS}. */
    public static double dark(int reading, int light) {
        int r = Math.max(0, reading);
        if (r >= LAMPLIGHT || light >= DIM) return 0;
        return DARK_LOSS * (DIM - Math.max(0, light)) / DIM * (1 - (double) r / LAMPLIGHT);
    }

    /** The clarity a copy {@code generation} (0 an original, 1..2 copies, 3 tattered) takes. */
    public static double worn(int reading, int generation) {
        int r = Math.max(0, reading);
        if (generation <= 0) return 0;
        if (generation >= TATTERED) return r >= WELL_READ ? 0 : TATTERED_LOSS * (1 - (double) r / WELL_READ);
        return r >= FAIR_COPY ? 0 : COPY_LOSS * generation * (1 - (double) r / FAIR_COPY);
    }

    /** The clarity of writing {@code distance} blocks off in {@code light}, of copy {@code generation}. 0..1. */
    public static double clarity(int reading, double distance, int light, int generation) {
        double c = base(reading) * far(reading, distance) - dark(reading, light) - worn(reading, generation);
        return Math.max(0, Math.min(1, c));
    }

    /** A sign's clarity; glow ink is always lit. */
    public static double sign(int reading, double distance, int light, boolean glowing) {
        return clarity(reading, distance, glowing ? 15 : light, 0);
    }

    /** A book's clarity, read in {@code light}; your own hand always reads. */
    public static double book(int reading, int light, int generation, boolean own) {
        return own ? 1 : clarity(reading, 0, light, generation);
    }

    // ---- Words -----------------------------------------------------------------------------------------------------

    /**
     * How hard a word is to make out, 0..1: 0 for {@link #SHORT} words, else longer words harder, with a fixed share
     * of its own (the same word is always as hard). A word reads when its hardness is under the clarity.
     */
    public static double hardness(String word) {
        int letters = 0;
        for (int i = 0; i < word.length(); i++) if (Character.isLetter(word.charAt(i))) letters++;
        if (letters <= SHORT) return 0;
        double length = Math.min(1, (letters - SHORT) / 9.0);
        return 0.4 * length + 0.6 * unit(hash(word.toLowerCase(Locale.ROOT)));
    }

    /** Whether {@code word} is made out at {@code clarity}: always for a {@link #SHORT} word (hardness 0). */
    public static boolean madeOut(String word, double clarity) {
        double h = hardness(word);
        return clarity >= 1 || h == 0 || h < clarity;
    }

    /**
     * {@code text} as it is read at {@code clarity}: every word made out as written, the rest misread. Anything but
     * runs of letters (digits, spaces, punctuation) stays as it is. Returns {@code text} itself when all of it reads.
     */
    public static String read(String text, double clarity) {
        if (clarity >= 1 || text.isEmpty()) return text;
        StringBuilder out = null;
        int i = 0, n = text.length();
        while (i < n) {
            if (!Character.isLetter(text.charAt(i))) {
                if (out != null) out.append(text.charAt(i));
                i++;
                continue;
            }
            int end = i;
            while (end < n && Character.isLetter(text.charAt(end))) end++;
            String word = text.substring(i, end);
            if (madeOut(word, clarity)) {
                if (out != null) out.append(word);
            } else {
                if (out == null) out = new StringBuilder(n).append(text, 0, i);
                out.append(misread(word, hardness(word) - clarity));
            }
            i = end;
        }
        return out == null ? text : out.toString();
    }

    /**
     * {@code word} misread by {@code by} (how far its hardness passes the clarity): its first letter kept, and at least
     * {@link #LEAST_WRONG} of the rest shown as look-alikes, more the further past. The same word and depth always
     * misread the same way.
     */
    public static String misread(String word, double by) {
        double share = Math.min(1, LEAST_WRONG + Math.max(0, by));
        int seed = hash(word.toLowerCase(Locale.ROOT));
        char[] cs = word.toCharArray();
        boolean changed = false;
        for (int i = 1; i < cs.length; i++) {
            int h = mix(seed + i * 0x9E3779B9);
            if (unit(h) >= share) continue;
            char c = lookAlike(cs[i], h >>> 8);
            changed |= c != cs[i];
            cs[i] = c;
        }
        if (!changed && cs.length > 1) cs[cs.length - 1] = lookAlike(cs[cs.length - 1], seed >>> 8);
        return new String(cs);
    }

    private static final String[] LOOK_ALIKE = {
            "oe", "hd", "eo", "bc", "co", "t", "qy", "bn", "lj", "i", "h", "it", "n", "mhr", "ace", "q", "gp", "n", "z",
            "fl", "vn", "uy", "v", "k", "vg", "s"};

    /** A letter that could be taken for {@code c}, picked by {@code pick}; {@code c} itself if it has none (not a-z). */
    static char lookAlike(char c, int pick) {
        char lower = Character.toLowerCase(c);
        if (lower < 'a' || lower > 'z') return c;
        String opts = LOOK_ALIKE[lower - 'a'];
        char to = opts.charAt(Math.floorMod(pick, opts.length()));
        return Character.isUpperCase(c) ? Character.toUpperCase(to) : to;
    }

    /** FNV-1a over the chars, then mixed: the same on every machine. */
    static int hash(String s) {
        int h = 0x811C9DC5;
        for (int i = 0; i < s.length(); i++) h = (h ^ s.charAt(i)) * 0x01000193;
        return mix(h);
    }

    private static int mix(int h) {
        h ^= h >>> 16;
        h *= 0x85EBCA6B;
        h ^= h >>> 13;
        h *= 0xC2B2AE35;
        return h ^ (h >>> 16);
    }

    /** {@code h} as a fraction in [0, 1). */
    private static double unit(int h) { return (h >>> 8) / (double) (1 << 24); }
}
