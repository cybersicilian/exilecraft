package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.boss.TollingRingNotes.Note;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The Last Hour (docs/bosses/01-tolling-ring.md § The memorable moment, #2592): at {@link #AT} of its health (a
 * Dissonant world's {@link #AT_DISSONANT}, after its third phase), once, the Ring stops everything else. It rings a
 * peal round the hoop and comes down over the anchor with its tenor dropped low on its chain, in reach of every sword;
 * the toll line grinds in to {@link TollingRingLine#LAST_HOUR}; its loose bells fly home and its shield is off for
 * good. Then it strikes twelve, the phrase the group has learned all fight: tolls 1 to 4 {@code 30} ticks apart, a
 * Hush, tolls 6 to 8 {@code 25} apart, a Hush, tolls 10 and 11 {@code 20} apart, each with its usual 20-tick tell and
 * {@link #STROKE} of each caught player's health. The twelfth is the Hour: a 40-tick tell (the toll's swing twice over)
 * and {@link #HOUR} to anyone on the ground. Every stroke sends a star across the sky ({@link StarStreak}), all on one
 * bearing, and the crater its death brings down lands that way. After the twelve the fight goes on: its bar again,
 * shield off, the tenor still low.
 *
 * <p>Fair as the plan asks: one tell at a time (the Hour's 40-tick tell starts as the eleventh lands, not over it), every
 * stroke at least 20 ticks after the last, and nothing over 40%.
 */
final class TollingRingLastHour {
    /** Entity event: the Last Hour begins (the tenor drops on every client). */
    static final byte EVENT = 76;
    static final float AT = 0.15F;
    static final float AT_DISSONANT = 0.10F;
    static final float STROKE = 0.25F;
    static final float HOUR = 0.40F;
    /** It hangs this high over the anchor: the tenor, dropped, has its lip 2 blocks off the ground. */
    static final double UP = 3.5;
    /** The state the model reads ({@link TollingRingEntity#hourState}). */
    static final int NONE = 0, STRIKING = 1, STRUCK = 2;
    private static final int TELL = 20;
    private static final int HOUR_TELL = 40;
    /** Ticks it takes to come down over the anchor and ring its peal before the first stroke's tell. */
    private static final int SETTLE = 30;
    private static final Note[] NOTES = {Note.TOLL, Note.TOLL, Note.TOLL, Note.TOLL, Note.HUSH, Note.TOLL, Note.TOLL,
            Note.TOLL, Note.HUSH, Note.TOLL, Note.TOLL, Note.TOLL};
    /** Ticks from one stroke's landing to the next's; the last gap is the Hour's 40-tick tell. */
    private static final int[] GAPS = {30, 30, 30, 30, 25, 25, 25, 25, 20, 20, HOUR_TELL};
    /** Each stroke's landing, in ticks from the start. */
    private static final int[] LANDS = lands();
    /** Client: ticks the tenor takes to drop on its chain. */
    private static final float DROP_TICKS = 20.0F;

    private final TollingRingEntity ring;
    private final TollingRingNotes notes;
    private final TollingRingLine line;
    private int ticks;
    private int stroke;
    /** Where its stars streak, radians from east toward south (Minecraft's +x toward +z); NaN until the first. */
    private float bearing = Float.NaN;
    /** Client: when the tenor began to drop. */
    private int droppedAt = -1000;

    TollingRingLastHour(TollingRingEntity ring, TollingRingNotes notes, TollingRingLine line) {
        this.ring = ring;
        this.notes = notes;
        this.line = line;
    }

    private static int[] lands() {
        int[] out = new int[NOTES.length];
        out[0] = SETTLE + TELL;
        for (int i = 1; i < out.length; i++) out[i] = out[i - 1] + GAPS[i - 1];
        return out;
    }

    /** Server: it has come to its Last Hour and not yet begun it. */
    boolean due(boolean dissonant) {
        if (ring.hourState() != NONE || !ring.isAlive()) return false;
        if (dissonant && ring.phase() < 3) return false;
        return ring.getHealth() <= ring.getMaxHealth() * (dissonant ? AT_DISSONANT : AT);
    }

    /** True from its start: the shield never holds again. */
    boolean shieldOff() {
        return ring.hourState() != NONE;
    }

    /** The top of its health it rests back up to: its phase's, or the Last Hour's once that has come. */
    float restTop(boolean dissonant) {
        if (ring.hourState() != NONE) return dissonant ? AT_DISSONANT : AT;
        return ring.phase() >= 3 ? 0.25F : ring.phase() == 2 ? 0.5F : 1.0F;
    }

    /** Where it hangs through the Last Hour and after: low over the anchor, the tenor in reach. */
    Vec3 hang() {
        return line.anchor().add(0.0, UP, 0.0);
    }

    /** Server: the Last Hour begins. */
    void start(ServerLevel level) {
        ticks = 0;
        stroke = 0;
        bearing = ring.getRandom().nextFloat() * Mth.TWO_PI;
        ring.hourState(STRIKING);
        notes.pealRound();
        level.broadcastEntityEvent(ring, EVENT);
        line.contract(level, TollingRingLine.LAST_HOUR);
        ring.sorties().recallLoose();
        Vec3 at = line.anchor();
        level.playSound(null, at.x, at.y, at.z, TollingRingNotes.sound("the_hour"), SoundSource.HOSTILE, 6.0F, 0.6F);
        BossImpact.shake(level, at, 40.0, 0.4F, 30);
    }

    /** Server, every tick: true while the twelve are being struck (it starts nothing else meanwhile). */
    boolean tick(ServerLevel level) {
        if (ring.hourState() != STRIKING) return false;
        ticks++;
        if (ticks >= LANDS[stroke]) { // strike first: the next stroke's tell may start on this very tick
            boolean hour = stroke == NOTES.length - 1;
            notes.strike(level, NOTES[stroke], hour ? HOUR : STROKE);
            ring.playSound(TollingRingNotes.sound("stroke"), 5.0F, 1.0F - stroke * 0.03F);
            StarStreak.launch(level, line.anchor(), bearing + (ring.getRandom().nextFloat() - 0.5F) * 0.3F, false);
            if (++stroke == NOTES.length) {
                ring.hourState(STRUCK);
                return false;
            }
        }
        boolean hour = stroke == NOTES.length - 1;
        int land = LANDS[stroke];
        if (ticks == land - (hour ? HOUR_TELL : TELL) || hour && ticks == land - TELL) {
            notes.tell(level, NOTES[stroke]); // the Hour swings twice: every bell and the tenor
            if (hour && ticks == land - HOUR_TELL) ring.playSound(TollingRingNotes.sound("the_hour"), 6.0F, 0.5F);
        }
        return true;
    }

    /**
     * Server, as its death ends: the first star of the Second Starfall, a long streak from the zenith down to the
     * horizon on the Last Hour's bearing (a fresh one if it died before it). Returns the bearing, for the crater.
     */
    float lastStar(ServerLevel level) {
        if (Float.isNaN(bearing)) bearing = ring.getRandom().nextFloat() * Mth.TWO_PI;
        StarStreak.launch(level, line.anchor(), bearing, true);
        return bearing;
    }

    /** Client: the Last Hour began now. */
    void began(int tickCount) {
        droppedAt = tickCount;
    }

    /** Client: how far the tenor has dropped on its chain, 0 to 1 (all the way at once on a Ring loaded mid-hour). */
    float tenorDrop(float partial) {
        if (ring.hourState() == NONE) return 0.0F;
        float since = ring.tickCount - droppedAt + partial;
        if (since < 0.0F || since > DROP_TICKS) return 1.0F;
        float t = since / DROP_TICKS;
        return t * t; // it falls, and its chain catches it
    }

    void save(CompoundTag tag) {
        tag.putInt("LastHour", ring.hourState());
        tag.putInt("LastHourStroke", stroke);
        tag.putInt("LastHourTicks", ticks);
        if (!Float.isNaN(bearing)) tag.putFloat("StarBearing", bearing);
    }

    void load(CompoundTag tag) {
        ring.hourState(tag.getInt("LastHour"));
        stroke = Math.min(tag.getInt("LastHourStroke"), NOTES.length - 1);
        ticks = tag.getInt("LastHourTicks");
        if (tag.contains("StarBearing")) bearing = tag.getFloat("StarBearing");
    }
}
