package com.cybersicilian.exile_core.crafting;

import java.util.List;

/** A focus pattern reads from the far edge toward the caster. One item per well is a reusable focus. */
final class RitualRules {
    private RitualRules() {}

    // Each cast has its own expiry. At capacity renew only the earliest one.
    static long[] stack(long[] saved,long expires) {
        long[] slots=java.util.Arrays.copyOf(saved,3);
        java.util.Arrays.sort(slots);
        slots[0]=expires;
        return slots;
    }

    static int active(long[] timers,long now) {
        int count=0;
        for (long expiry:timers) if (expiry>now) count++;
        return Math.min(3,count);
    }

    static int balance(long[] battle,long[] peace,long now) {
        return active(battle,now)-active(peace,now);
    }

    static int shift(int balance,boolean battle) {
        return Math.clamp(balance+(battle ? 1 : -1),-3,3);
    }

    static int factor(int stacks) { return Math.max(1,4*Math.clamp(stacks,0,3)); }

    static final int CUP_MB = 250;
    record Fill(int cups, int partial, int accepted) {}

    static int volume(int cups, int partial) { return Integer.bitCount(cups)*CUP_MB+partial; }

    /** A whole vessel can displace a partial measure into another empty socket, never discard it. */
    static int openCup(int cups, int partial) {
        return volume(cups,partial)>3*CUP_MB ? -1 : firstCup(cups,false);
    }

    static Fill pump(int cups, int partial, int offered) {
        int accepted = Math.clamp(offered,0,4*CUP_MB-volume(cups,partial));
        int total = partial+accepted;
        while (total>=CUP_MB) {
            cups |= 1<<firstCup(cups,false);
            total -= CUP_MB;
        }
        return new Fill(cups,total,accepted);
    }

    static int channelTicks(int ticks, int links) {
        return Math.max(10,(ticks*(10-Integer.bitCount(links))+9)/10);
    }

    static boolean canGenerate(int tier, boolean star, boolean altar, boolean free, int cups) {
        return tier==5 && star && altar && free && cups==15;
    }

    record Power(int seconds, int radius, int resonance, int ticks) {
        Power {
            if (seconds < 1 || seconds > 600 || radius < 0 || radius > 48
                    || resonance < 1 || resonance > 1000 || ticks < 10 || ticks > 400)
                throw new IllegalArgumentException("Invalid ritual power");
        }
    }

    static int drawn(int resonance, int ticks, int elapsed) {
        return Math.min(ticks, Math.max(0, elapsed)) * resonance / ticks;
    }

    record Pattern<T>(List<T> wells, Power base, int extraSeconds, int extraRadius) {
        Pattern {
            wells = List.copyOf(wells);
            if (wells.size() != 6 || extraSeconds < 0 || extraRadius < 0)
                throw new IllegalArgumentException("Expected six foci and non-negative growth");
        }
        boolean matches(List<T> actual) { return wells.equals(actual); }
        Power power(int tier) {
            if (tier < 1 || tier > 5) throw new IllegalArgumentException("Invalid tier");
            return new Power(base.seconds + (tier - 1) * extraSeconds, Math.min(48, base.radius + (tier - 1) * extraRadius),
                    base.resonance, base.ticks);
        }
    }

    static boolean corner(int x, int z, int radius) {
        return Math.abs(x) == radius && Math.abs(z) == radius;
    }

    static int area(int tier) {
        int width = 2 * tier + 1;
        return width * width;
    }

    static int tier(List<Integer> courses) {
        int tier = 1;
        for (int placed : courses) {
            if (placed != area(tier + 1)) break;
            tier++;
        }
        return tier;
    }

    /** The uninterrupted courses govern both the preview and the next pulse. */
    record Aura(int tier) {
        Aura {
            if (tier < 1 || tier > 5) throw new IllegalArgumentException("Invalid aura tier");
        }
        int radius() { return 10 + 10 * tier; }
        boolean reaches(double distanceSquared) { return distanceSquared <= radius() * radius(); }
        int amplifier() { return tier == 5 ? 1 : 0; }
    }

    static boolean canDraw(float health, long now, long nextDraw) {
        return health >= 4 && now >= nextDraw;
    }

    /** Drain in stable corner order. An insufficient balance can never produce a partial debit. */
    static int remaining(int mask, int cost) {
        if (mask < 0 || mask > 15 || cost < 1 || cost > Integer.bitCount(mask)) return -1;
        for (int i=0; i<cost; i++) mask &= mask-1;
        return mask;
    }

    static int firstCup(int mask, boolean filled) {
        for (int n = 0; n < 4; n++) if (((mask & (1 << n)) != 0) == filled) return n;
        return -1;
    }
}
