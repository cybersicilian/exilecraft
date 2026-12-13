package com.cybersicilian.exile.rules.folk;

import java.util.UUID;

/**
 * Haggling as a verb (#2280, docs/plans/town-npc-life.md): a short exchange on a price, not a minigame. The buyer asks
 * for so many percent off; the trader takes it, counters once with what they would give, or takes offence. What a
 * trader gives depends on who they are ({@link Temper}, drawn once per person), their mood, their goodwill toward the
 * buyer, the buyer's Bartering, and the tongue: in the trader's home tongue it goes better, through broken common
 * worse. Each people also has a trade {@link Custom}; where prices are fixed, asking at all is the insult.
 *
 * <p>Pure: no dice. The same trader, buyer and ask give the same answer, so a player learns a trader.
 */
public final class Haggle {
    private Haggle() {
    }

    /** How a trader bargains: the most they ever give, percent off, and how hard a push they bear before offence. */
    public enum Temper {
        STINGY(4, 3.0), FAIR(10, 2.5), SOFT(16, 3.0), GULLIBLE(24, 4.0), PROUD(10, 1.5);

        /** Most percent off this trader gives a buyer they like, on a good day, in their own tongue. */
        public final int most;
        /** An ask past this many times what they would give is an insult. */
        public final double bears;

        Temper(int most, double bears) {
            this.most = most;
            this.bears = bears;
        }
    }

    /** A people's way of trading, from its seed; shown once as a process card. */
    public enum Custom {
        /** Haggle as you like. */
        OPEN,
        /** A gift first: a buyer the trader holds no goodwill for gets nothing off. */
        GIFT_FIRST,
        /** The price is the price; to haggle is an insult, and it is remembered. */
        FIXED_PRICE,
        /** Talk before business: nothing off for a buyer who has not spoken with them today. */
        TEA_FIRST,
        /** Goods for goods: coin buys nothing off, goods offered count for more. */
        BARTER_ONLY,
        /** Credit to kin: their own people get the most they give without asking. */
        KIN_CREDIT
    }

    /** Goodwill a taken offence costs, and for how many days it sours. */
    public static final int OFFENCE_GOODWILL = 10;
    public static final int OFFENCE_DAYS = 3;
    /** Bartering level at which the skill's whole share is given. */
    public static final int SKILL_FULL = 50;
    /** A fixed-price people remembers an ask this many days: no talk of prices with that buyer till then. */
    public static final int FIXED_REMEMBERED_DAYS = 7;

    /**
     * The buyer at the counter.
     *
     * @param goodwill  the trader's goodwill toward them, -100 to 100
     * @param bartering their Bartering level
     * @param fluency   how well they speak the tongue the haggle is in, 0 to 1
     * @param homeTongue whether that tongue is the trader's own
     * @param greeted   whether they have spoken with the trader today (tea before business)
     * @param kin       whether they are of the trader's people
     * @param goods     whether they pay in goods, not coin
     */
    public record Buyer(int goodwill, int bartering, double fluency, boolean homeTongue, boolean greeted, boolean kin,
                        boolean goods) {
    }

    public enum Answer { TAKEN, COUNTERED, REFUSED, OFFENDED }

    /**
     * @param answer   what the trader does
     * @param percent  percent off the deal goes at: the ask when taken, the trader's counter when countered, else 0
     * @param goodwill change to the trader's goodwill toward the buyer (0 or negative)
     * @param sourDays days the offence is remembered
     */
    public record Reply(Answer answer, int percent, int goodwill, int sourDays) {
        static Reply of(Answer a, int percent) {
            return new Reply(a, percent, 0, 0);
        }
    }

    /** A person's temper, theirs for life: fair most often, the rest in equal shares. */
    public static Temper temper(UUID person) {
        long mixed = (person.getLeastSignificantBits() ^ person.getMostSignificantBits()) * 0x9E3779B97F4A7C15L;
        int roll = (int) ((mixed >>> 33) % 10);
        return switch (roll) {
            case 0, 1 -> Temper.STINGY;
            case 2, 3 -> Temper.SOFT;
            case 4 -> Temper.GULLIBLE;
            case 5, 6 -> Temper.PROUD;
            default -> Temper.FAIR;
        };
    }

    /** A people's custom, from its seed. */
    public static Custom custom(long cultureSeed) {
        Custom[] all = Custom.values();
        return all[(int) Math.floorMod(cultureSeed * 0x9E3779B97F4A7C15L >>> 32, (long) all.length)];
    }

    /**
     * The most this trader gives this buyer today, percent off; 0 when custom or temper gives nothing. Shares of the
     * temper's most: a quarter for the trader's mood, a quarter for goodwill, a quarter for Bartering, a quarter for
     * the tongue (fluency, and whole only in the trader's own).
     *
     * @param mood the trader's mood, 0 to 100
     */
    public static int gives(Temper temper, Custom custom, int mood, Buyer b) {
        switch (custom) {
            case FIXED_PRICE -> { return 0; }
            case GIFT_FIRST -> { if (b.goodwill() <= 0) return 0; }
            case TEA_FIRST -> { if (!b.greeted()) return 0; }
            case BARTER_ONLY -> { if (!b.goods()) return 0; }
            case KIN_CREDIT -> { if (b.kin()) return temper.most; }
            default -> { }
        }
        double moodShare = clamp(mood / 100.0);
        double goodwillShare = clamp((b.goodwill() + 20) / 100.0);
        double skillShare = clamp(b.bartering() / (double) SKILL_FULL);
        double tongueShare = clamp(b.fluency()) * (b.homeTongue() ? 1.0 : 0.5);
        double share = (moodShare + goodwillShare + skillShare + tongueShare) / 4.0;
        int gives = (int) Math.floor(temper.most * share + 1e-9);
        return custom == Custom.BARTER_ONLY ? Math.min(temper.most, gives + temper.most / 4) : gives;
    }

    /**
     * The trader's answer to an ask of {@code ask} percent off. Within what they give, taken. Past it, countered with
     * what they give, once ({@code countered} says they already have: then refused, walk away or pay). An ask past
     * what their temper bears, or any ask where prices are fixed, is an offence: nothing off, goodwill sours.
     */
    public static Reply answer(Temper temper, Custom custom, int mood, Buyer b, int ask, boolean countered) {
        if (ask <= 0) return Reply.of(Answer.TAKEN, 0);
        if (custom == Custom.FIXED_PRICE) {
            return new Reply(Answer.OFFENDED, 0, -OFFENCE_GOODWILL, FIXED_REMEMBERED_DAYS);
        }
        int gives = gives(temper, custom, mood, b);
        if (ask <= gives) return Reply.of(Answer.TAKEN, ask);
        if (ask > Math.max(1, gives) * temper.bears) {
            return new Reply(Answer.OFFENDED, 0, -OFFENCE_GOODWILL, OFFENCE_DAYS);
        }
        if (countered || gives <= 0) return Reply.of(Answer.REFUSED, 0);
        return Reply.of(Answer.COUNTERED, gives);
    }

    /** The price after a deal at {@code percent} off, never under one copper. */
    public static long price(long copper, int percent) {
        return Math.max(1, copper - copper * Math.max(0, Math.min(100, percent)) / 100);
    }

    private static double clamp(double v) {
        return Math.max(0, Math.min(1, v));
    }
}
