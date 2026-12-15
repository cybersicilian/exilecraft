package com.cybersicilian.exile_frontier.boss.leviathan;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The Leviathan's chain and its lever (docs/bosses/13-sapper-leviathan.md § Lever, #2999): the anchor in the hangar's
 * wall, the reach its maw can strike to, the links that pop and lengthen it, and the one test every phase asks, "is it
 * stretched?" (its spine spans at least {@link #STRETCHED} of its length). It never asks what drew it out.
 *
 * <p>Phase one: the reach is the chain ({@link #CHAIN}) and the head ({@link #HEAD}) from the anchor, two blocks more
 * for each link that has popped ({@link #POP}, at most {@link #POPS}). A lunge stops on the line from the anchor at the
 * target or the reach, whichever is nearer; one that reaches its end overreaches. At half health the chain breaks
 * ({@link #snap}) and the worm is loose: then it is stretched end to end on a breach's arc or maw to maw in Dissonant
 * ({@link #spans}). Plain arithmetic, so the GameTest checks it without a world.
 */
final class LeviathanChain {
    /** Blocks of chain from the anchor to its collar, and from the collar to the tips of its jaws. */
    static final double CHAIN = 26.0, HEAD = 3.0;
    /** Blocks a popped link adds, and the most that pop before the chain breaks. */
    static final double POP = 2.0;
    static final int POPS = 4;
    /** Its spine spans this share of its length: stretched. */
    static final double STRETCHED = 0.95;
    /** A target this near the end of the reach draws the full overreach. */
    static final double AT_END = 0.5;
    /** Where it lies coiled before the fight and after a reset, blocks out from the anchor. */
    static final double REST = 10.0;

    private Vec3 anchor = Vec3.ZERO;
    /** Which way the yard lies from the anchor (flat, unit). */
    private Vec3 out = new Vec3(1.0, 0.0, 0.0);
    private int pops;
    private boolean broken;
    /** The share of its reach a lunge may run: 1, or less while the Concord's reins check it (#2074). */
    private double rein = 1.0;

    /** Set where it is chained, the yard lying toward {@code toward}. */
    void anchor(Vec3 at, Vec3 toward) {
        anchor = at;
        Vec3 d = flat(toward.subtract(at));
        out = d.lengthSqr() < 1.0E-6 ? new Vec3(1.0, 0.0, 0.0) : d.normalize();
    }

    Vec3 anchor() {
        return anchor;
    }

    boolean anchored() {
        return !anchor.equals(Vec3.ZERO);
    }

    Vec3 out() {
        return out;
    }

    /** Where it lies coiled, its collar {@link #REST} blocks out. */
    Vec3 rest() {
        return anchor.add(out.scale(REST));
    }

    /** How far from the anchor its maw can strike: the chain, its head and the links popped. */
    double reach() {
        return CHAIN + HEAD + pops * POP;
    }

    int pops() {
        return pops;
    }

    boolean broken() {
        return broken;
    }

    /** At half health the anchor tears out of the wall: loose from here on. */
    void snap() {
        broken = true;
    }

    /** Chained afresh at {@code at}, whole, no link popped: yoked into the Concord at its cradle (#2074). */
    void mend(Vec3 at, Vec3 toward) {
        broken = false;
        pops = 0;
        anchor(at, toward);
    }

    /** The crane's reins check every lunge at {@code share} of its reach (1: unreined), so it can never be stretched. */
    void rein(double share) {
        rein = Math.max(0.1, Math.min(1.0, share));
    }

    boolean reined() {
        return rein < 1.0;
    }

    /** Within its reach, seen from above (anywhere, once loose). */
    boolean inside(Vec3 at) {
        return broken || distance(anchor, at) < reach();
    }

    /** The flat way from the anchor to {@code at}, unit (the yard's way when {@code at} is on the anchor). */
    Vec3 toward(Vec3 at) {
        Vec3 d = flat(at.subtract(anchor));
        return d.lengthSqr() < 1.0E-6 ? out : d.normalize();
    }

    /** Where a lunge at {@code target} stops its maw: on the line from the anchor, at the target or the reach. */
    Vec3 stop(Vec3 target) {
        double d = Math.min(distance(anchor, target), reach() * rein);
        Vec3 at = anchor.add(toward(target).scale(d));
        return new Vec3(at.x, target.y, at.z);
    }

    /** A lunge at {@code target} runs to the end of its reach: the chain snaps taut and it hangs stretched. */
    boolean overreaches(Vec3 target) {
        return !broken && !reined() && distance(anchor, target) >= reach() - AT_END;
    }

    /** Its maw at {@code maw}: stretched while chained when it spans {@link #STRETCHED} of its reach. */
    boolean stretched(Vec3 maw) {
        return !broken && distance(anchor, maw) >= STRETCHED * reach();
    }

    /** Loose, its two ends {@code a} and {@code b} span {@link #STRETCHED} of {@code length}: stretched. */
    static boolean spans(Vec3 a, Vec3 b, double length) {
        return distance(a, b) >= STRETCHED * length;
    }

    /** A link pops after an overreach: two blocks more reach. False once four have gone (it breaks at half health). */
    boolean pop() {
        if (broken || pops >= POPS) return false;
        pops++;
        return true;
    }

    static double distance(Vec3 a, Vec3 b) {
        return Math.sqrt(Mth.square(a.x - b.x) + Mth.square(a.z - b.z));
    }

    static Vec3 flat(Vec3 v) {
        return new Vec3(v.x, 0.0, v.z);
    }

    void save(CompoundTag tag) {
        CompoundTag c = new CompoundTag();
        c.putDouble("X", anchor.x);
        c.putDouble("Y", anchor.y);
        c.putDouble("Z", anchor.z);
        c.putDouble("OutX", out.x);
        c.putDouble("OutZ", out.z);
        c.putInt("Pops", pops);
        c.putBoolean("Broken", broken);
        tag.put("Chain", c);
    }

    void load(CompoundTag tag) {
        if (!tag.contains("Chain")) return;
        CompoundTag c = tag.getCompound("Chain");
        anchor = new Vec3(c.getDouble("X"), c.getDouble("Y"), c.getDouble("Z"));
        Vec3 o = new Vec3(c.getDouble("OutX"), 0.0, c.getDouble("OutZ"));
        out = o.lengthSqr() < 1.0E-6 ? new Vec3(1.0, 0.0, 0.0) : o.normalize();
        pops = Mth.clamp(c.getInt("Pops"), 0, POPS);
        broken = c.getBoolean("Broken");
    }
}
