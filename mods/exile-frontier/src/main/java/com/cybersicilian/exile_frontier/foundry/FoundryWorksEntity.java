package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_core.part.FixtureBlockEntity;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

/**
 * The Foundry's automata (DESIGN-CALLS § The Foundry, vibrant at every level): a casting ladle that pours on its own cycle
 * when it hangs over a pit of molten metal, and a bell jack that strikes the hours. Both run on the clock, so every
 * client sees the same motion without the server sending any: the ladle on the world's game time, the jack on its time
 * of day. The jack's strokes are heard (a bell, struck on the server); the ladle's pour is only seen.
 */
@KeepsState.Exempt("keeps nothing: its parts run on the clock")
public final class FoundryWorksEntity extends FixtureBlockEntity {
    /** Ladle: the bowl's tip and the stream. Jack: the hammer arm and the bell. */
    public static final int TIP = 0, STREAM = 1, ARM = 0, BELL = 1;
    /** A ladle pours into a pit this far under it, as its stream is drawn. */
    public static final int DROP = 3;

    /** A pour in ticks: rest, tip, hold, right itself. */
    private static final int POUR = 600, TIPS = 480, TIPPED = 510, RIGHTS = 570;
    /** A stroke of the jack's hammer in ticks: raise, hold, strike at {@link #HIT}, rest. */
    private static final int STROKE = 30, RAISED = 14, DOWN = 20, HIT = 23;

    private long lastDay = Long.MIN_VALUE;
    private long checked = Long.MIN_VALUE;
    private boolean pours;

    public FoundryWorksEntity(BlockPos pos, BlockState state) {
        super(FrontierRegistries.WORKS_ENTITY.get(), pos, state, 2);
    }

    // ---- the ladle -------------------------------------------------------------------------------------------

    /**
     * Whether there is a pit of molten metal {@link #DROP} under the ladle to pour into, looked at again now and then,
     * and its own metal is still molten.
     */
    public boolean pours() {
        Level level = getLevel();
        BlockState state = getBlockState();
        if (level == null || state.hasProperty(FoundryWorks.COLD) && state.getValue(FoundryWorks.COLD)) {
            return false;
        }
        if (level.getGameTime() - checked > 100) {
            checked = level.getGameTime();
            FluidState below = level.getFluidState(getBlockPos().below(DROP));
            pours = below.isSource() && below.getFluidType().getTemperature() >= 1000;
        }
        return pours;
    }

    /** Where this ladle is in its pour at game time {@code now}: each keeps its own time, so a row never pours as one. */
    private double pourAt(double now) {
        return Math.floorMod(getBlockPos().asLong() * 0x9E3779B97F4A7C15L, POUR) + now;
    }

    /** How far the bowl is tipped, 0 to 1. */
    public float tip(double now) {
        if (!pours()) {
            return 0;
        }
        double t = pourAt(now) % POUR;
        return t < TIPS ? 0 : t < TIPPED ? smooth((t - TIPS) / (TIPPED - TIPS))
                : t < RIGHTS ? 1 : 1 - smooth((t - RIGHTS) / (POUR - RIGHTS));
    }

    /** The stream: 0 to 0.5 it runs down from the lip, 0.5 it pours, 0.5 to 1 its tail falls away into the pit. */
    public float stream(double now) {
        if (!pours()) {
            return 0;
        }
        double t = pourAt(now) % POUR;
        double from = TIPPED - 5, full = TIPPED + 5, ends = RIGHTS - 5, gone = RIGHTS + 10;
        return (float) (t < from || t >= gone ? 0 : t < full ? 0.5 * (t - from) / (full - from)
                : t < ends ? 0.5 : 0.5 + 0.5 * (t - ends) / (gone - ends));
    }

    // ---- the jack --------------------------------------------------------------------------------------------

    /** How many strokes the hour starting at {@code day} gets: its hour on a twelve-hour clock (day time 0 is six). */
    static int strokes(long day) {
        int hour = (int) (Math.floorMod(day, 24000L) / 1000 + 6) % 12;
        return hour == 0 ? 12 : hour;
    }

    /** Where the stroke under way at time of day {@code day} is, in ticks, or -1 between strokes. */
    private static double stroke(double day) {
        double t = day - Math.floor(day / 1000) * 1000;
        int k = (int) (t / STROKE);
        return k < strokes((long) Math.floor(day)) ? t - k * STROKE : -1;
    }

    /** How far the hammer is raised from the bell, 0 to 1, at time of day {@code day}. */
    public static float arm(double day) {
        double t = stroke(day);
        return t < 0 ? 0 : t < RAISED ? smooth(t / RAISED) : t < DOWN ? 1 : t < HIT ? 1 - (float) ((t - DOWN) / (HIT - DOWN)) : 0;
    }

    /** How far the bell swings from the blow, 0 to 1. */
    public static float bell(double day) {
        double t = stroke(day) - HIT;
        return t < 0 ? 0 : t < 2 ? (float) (t / 2) : Math.max(0, 1 - (float) ((t - 2) / (STROKE - HIT)));
    }

    /** The jack's time of day on the client, with the partial tick. */
    public double dayAt(double now) {
        Level level = getLevel();
        return level == null ? 0 : level.getDayTime() + (now - level.getGameTime());
    }

    /** Server: rings the bell as the hammer meets it; once a tick of the day, so a stopped clock stays quiet. */
    public static void serverTick(Level level, BlockPos pos, BlockState state, FoundryWorksEntity be) {
        long day = level.getDayTime();
        if (day == be.lastDay) {
            return;
        }
        be.lastDay = day;
        long t = Math.floorMod(day, 1000L);
        if (t % STROKE == HIT && t / STROKE < strokes(day)) {
            level.playSound(null, pos, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 0.7f, 1.4f);
        }
    }

    private static float smooth(double x) {
        float s = (float) Mth.clamp(x, 0, 1);
        return s * s * (3 - 2 * s);
    }
}
