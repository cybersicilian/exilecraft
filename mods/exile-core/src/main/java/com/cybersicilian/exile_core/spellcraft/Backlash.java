package com.cybersicilian.exile_core.spellcraft;

import com.cybersicilian.exile_core.chemistry.SaltLine;
import com.cybersicilian.exile_core.pollution.PollutionService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Backlash (#2507, docs/progression/thaumaturgy.md § 3 and § 4): magic that overreaches leaves a mark on the place,
 * as the one pollution number ({@link PollutionService#addAir}); there is no second meter. Two causes: a cast that
 * drains the bar to its dregs ({@link #cast}), and a finished craft at the enchanting apparatus ({@link #working}).
 * One answer for both: a salt ring ({@link SaltLine}) round the spot, {@value #RING} or more lines within
 * {@value #RADIUS} blocks, takes the whole of it, so Act 4's apparatus teaches Act 2's chemistry. Scrubbers and the
 * land clear what does get out, as they clear a factory's smoke.
 */
public final class Backlash {
    /** Air one overreaching cast leaves in its chunk (a lit kiln adds 2 a minute). */
    public static final double CAST = 4;
    /** Air one unsteadied apparatus craft leaves. */
    public static final double WORKING = 12;
    /** A cast overreaches when it leaves less than this share of the bar. */
    public static final float DREGS = 0.1f;
    /** Salt lines that make a ring, and how far round the spot they are counted. */
    public static final int RING = 8, RADIUS = 3;

    private Backlash() {}

    /**
     * A cast that costs {@code cost} from a bar holding {@code mana} of {@code max}: when it leaves the bar under
     * {@link #DREGS}, the caster's place takes {@link #CAST}. Returns the air added.
     */
    public static double cast(ServerPlayer caster, float mana, float max, float cost) {
        if (cost <= 0 || max <= 0 || caster.isCreative() || mana - cost >= max * DREGS) return 0;
        return add(caster.serverLevel(), caster.blockPosition(), CAST);
    }

    /** A finished apparatus craft at {@code pos}: {@link #WORKING} unless a salt ring steadies it. */
    public static double working(ServerLevel level, BlockPos pos) { return add(level, pos, WORKING); }

    /** Adds {@code amount} of Backlash at {@code pos} unless it stands in a salt ring; returns what was added. */
    public static double add(ServerLevel level, BlockPos pos, double amount) {
        if (amount <= 0 || salted(level, pos)) return 0;
        PollutionService.INSTANCE.addAir(level, pos, amount);
        return amount;
    }

    /** Whether {@link #RING} or more salt lines lie within {@link #RADIUS} blocks across and one up or down. */
    public static boolean salted(ServerLevel level, BlockPos pos) {
        int n = 0;
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-RADIUS, -1, -RADIUS), pos.offset(RADIUS, 1, RADIUS))) {
            if (level.getBlockState(at).is(SaltLine.BLOCK.get()) && ++n >= RING) return true;
        }
        return false;
    }
}
