package com.cybersicilian.exile_frontier.boss.dreadqueen;

import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.boss.dreadqueen.DreadQueenRig.Act;
import java.util.List;
import net.minecraft.server.level.ServerLevel;

/**
 * The Review (docs/bosses/29-dread-queen.md § The memorable moment; #3113), once, at {@link #AT} of her health in the
 * Last Stand. She raises the sword and every standard in the hall flies at once, a fifth in white. The riders form a
 * single file ({@link #FILE} ticks, the first two beats) and ride the track at a full gallop under a drum of
 * {@link #BEATS} hoofbeats, {@link #BEAT} ticks apart, a rider's gap between each. The drum is the tell and the
 * length: when its last beat falls the Review is over. Each rider unseated in the pass (a torn standard, a broken
 * foreleg, a block set in the track) is {@link #HELPLESS} ticks of her helpless on the dais after it, and they stack:
 * all five is usually the kill. The white rider goes back to its stable when the drum stops.
 */
final class DreadReview {
    static final float AT = 0.15F;
    static final int BEATS = 7, BEAT = 20, LENGTH = BEATS * BEAT, FILE = 2 * BEAT, HELPLESS = 100;
    /** The gap between two riders of the file, in radians of the track: a heartbeat at the gallop. */
    static final double GAP = 0.6;

    private final DreadQueenEntity queen;
    private int ticks = -1;
    private int helpless;
    private boolean done;

    DreadReview(DreadQueenEntity queen) {
        this.queen = queen;
    }

    boolean running() {
        return ticks >= 0;
    }

    boolean done() {
        return done;
    }

    void setDone(boolean done) {
        this.done = done;
    }

    /** Whether it is time: once, in the Last Stand, off the throne, at {@link #AT} of her health. */
    boolean due() {
        return !done && ticks < 0 && queen.phase() >= 3 && queen.standing()
                && queen.getHealth() <= queen.getMaxHealth() * AT;
    }

    void begin(ServerLevel level) {
        done = true;
        ticks = 0;
        helpless = 0;
        queen.dropBlows();
        queen.courts().levy(level, queen.pairs());
        queen.courts().white(level);
        List<DreadRiderEntity> file = queen.courts().riders();
        double lead = file.isEmpty() ? 0.0 : file.get(0).angle();
        for (int i = 0; i < file.size(); i++) file.get(i).review(lead - i * GAP, FILE);
        queen.act(Act.REVIEW);
        queen.windUp(LENGTH, null, () -> end(level));
    }

    /** A rider went down in the pass: a standard down, and {@link #HELPLESS} more ticks of her helpless after it. */
    void riderDown() {
        helpless += HELPLESS;
    }

    /** The drum: one hoofbeat every {@link #BEAT} ticks, {@link #BEATS} in all, each a little higher. */
    void tick(ServerLevel level) {
        if (ticks < 0) return;
        if (ticks % BEAT == 0 && ticks / BEAT < BEATS) {
            BossSound.play(level, queen.position(), "entity.dread_queen.review", 4.0F, 0.5F + 0.04F * (ticks / BEAT));
        }
        if (++ticks > LENGTH + 2) end(level); // her wind-up ends it on the beat; this is for a wind-up called off
    }

    private void end(ServerLevel level) {
        if (ticks < 0) return;
        ticks = -1;
        for (DreadRiderEntity r : queen.courts().riders()) r.endReview();
        if (!queen.courts().hollowUsed()) queen.courts().dismissWhite(level);
        if (helpless > 0 && queen.isAlive()) queen.helpless(helpless);
        helpless = 0;
    }

    /** A reset or her death mid-Review: the file breaks up. */
    void stop() {
        ticks = -1;
        helpless = 0;
    }
}
