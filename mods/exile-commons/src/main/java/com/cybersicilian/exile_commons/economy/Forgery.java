package com.cybersicilian.exile_commons.economy;

import java.util.Map;
import java.util.Optional;

/**
 * Counterfeit coin. A smith with a Coin Die strikes base-metal blanks into coins that look real; the purse won't
 * take them, so they have to be passed at a Town Ledger, where the town may catch them. Passed coin becomes real
 * account money and adds to the money supply (so to inflation); caught coin is destroyed and costs standing.
 * Quality comes from Smithing above the kind's gate; Trade makes a pass less likely to draw a close look.
 */
public final class Forgery {
    /** What one coin kind is struck from: blanks per ingot and the Smithing level that can strike it. */
    public record Blank(Coins.Kind kind, String ingotTag, int coinsPerIngot, int minSmithing) {
        public Blank {
            if (coinsPerIngot < 1 || minSmithing < 1) throw new IllegalArgumentException("invalid blank " + kind);
        }
    }

    /** Tuning, from the economy data's {@code forgery} block. */
    public record Params(double worstQuality, double floorChance, double tradeShield) {
        public static final Params DEFAULTS = new Params(0.5, 0.03, 0.5);

        public Params {
            if (!(worstQuality >= 0 && worstQuality <= 1) || !(floorChance >= 0 && floorChance <= 1)
                    || !(tradeShield >= 0 && tradeShield <= 1)) throw new IllegalArgumentException("invalid forgery params");
        }
    }

    /** Silver from tin at Smithing 30, gold from brass at 50, diamond chips cut from quartz at 70 (paste, not stone) (copper isn't worth it). */
    public static final Map<Coins.Kind, Blank> DEFAULT_BLANKS = Map.of(
            Coins.Kind.SILVER, new Blank(Coins.Kind.SILVER, "c:ingots/tin", 4, 30),
            Coins.Kind.GOLD, new Blank(Coins.Kind.GOLD, "c:ingots/brass", 4, 50),
            Coins.Kind.DIAMOND, new Blank(Coins.Kind.DIAMOND, "c:gems/quartz", 2, 70));

    private Forgery() {
    }

    /** The blank this ingot tag strikes, if any. */
    public static Optional<Blank> blankFor(Map<Coins.Kind, Blank> blanks, String ingotTag) {
        return blanks.values().stream().filter(b -> b.ingotTag().equals(ingotTag)).findFirst();
    }

    /**
     * Quality 0 to 100 a smith strikes at: {@code worstQuality} at the gate, rising evenly to 100 at Smithing 99.
     * Empty below the gate.
     */
    public static Optional<Integer> quality(Params p, Blank blank, int smithing) {
        if (smithing < blank.minSmithing()) return Optional.empty();
        double span = Math.max(1, 99 - blank.minSmithing());
        double q = p.worstQuality() + (1 - p.worstQuality()) * Math.min(1, (smithing - blank.minSmithing()) / span);
        return Optional.of((int) Math.round(q * 100));
    }

    /**
     * Chance a town catches one deposit of {@code coins} forged coins. A single coin's chance is the flaw left by
     * quality, shrunk by Trade up to {@code tradeShield}, never below {@code floorChance}; a bigger handful draws
     * more scrutiny, growing with the square root of its size.
     */
    public static double catchChance(Params p, int quality, int trade, int coins) {
        if (coins <= 0) return 0;
        double flaw = 1 - Math.max(0, Math.min(100, quality)) / 100.0;
        double shield = 1 - p.tradeShield() * Math.max(0, Math.min(99, trade)) / 99.0;
        double one = Math.max(p.floorChance(), flaw * shield);
        return 1 - Math.pow(1 - Math.min(1, one), Math.sqrt(coins));
    }
}
