package com.cybersicilian.exile_frontier.boss.echoes;

import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The Hall of Voices (docs/bosses/21-echoes.md § The memorable moment; #3111): the First Voice's scene as phase 2
 * begins. Twelve figures (eight against one player, sixteen for eight) stand in a ring of radius {@link #R} facing in
 * and sing single notes, clockwise from the Voice, {@link #BEAT} ticks apart, three times round. No attacks.
 * <ul>
 *   <li>A blow on the Voice <b>silences</b> the hall: the answers shatter into light and the Voice is Struck for
 *   {@link #STRUCK} ticks (200% damage taken).</li>
 *   <li>Three hollow blows on answers, or the end of the third round, and the hall <b>rings wrong</b>: every figure
 *   claps inward, clockwise, {@link #WRONG_GAP} ticks apart. Each wedge is 60° and 10 long, so the well itself (inside
 *   radius 4) and outside radius 15 are safe.</li>
 * </ul>
 * Either way the diagonal sounding boards then fall and the fight goes on with eight figures.
 */
final class HallOfVoices {
    static final int BEAT = 10, ROUNDS = 3, WRONG_GAP = 6, HOLLOW = 3, STRUCK = 160, GATHER = 20;
    static final double R = 14.0;

    private final EchoEntity voice;
    private final VoiceFight fight;
    private final int figures;
    private int t, hollow, wrong = -1;
    private boolean silenced;

    HallOfVoices(EchoEntity voice, VoiceFight fight, int players) {
        this.voice = voice;
        this.fight = fight;
        this.figures = players <= 1 ? 8 : players >= 8 ? 16 : 12;
    }

    boolean silenced() {
        return silenced;
    }

    /** One tick of the scene; true when it has ended. */
    boolean tick(ServerLevel level, List<Player> players) {
        t++;
        if (t == 1) {
            fight.hold(R);
            fight.resize(level, figures, voice.getRandom().nextInt(figures));
            BossSound.play(level, voice.shard().well(), "boss.first_voice.swap", 4.0F, 0.6F);
        }
        if (silenced) return true;
        if (wrong >= 0) return tickWrong(level, players);
        int beat = t - GATHER;
        if (beat >= 0 && beat % BEAT == 0) {
            int n = beat / BEAT;
            if (n >= figures * ROUNDS) {
                wrong(level);
                return false;
            }
            boolean first = n % figures == 0;
            int i = Math.floorMod(fight.slot() - n, figures); // clockwise from the Voice
            fight.flare(level, i);
            Vec3 at = fight.at(i);
            BossSound.play(level, at, first ? "boss.first_voice.hall" : "boss.first_voice.hall_answer", first ? 2.6F : 2.0F, 1.0F);
        }
        return false;
    }

    /** The Voice was struck: the eleven answers shatter and it lies Struck. */
    void silence(ServerLevel level) {
        if (wrong >= 0 || silenced) return;
        silenced = true;
        Vec3 well = voice.shard().well();
        BossSound.play(level, well, "boss.first_voice.fold", 4.0F, 1.4F);
        BossImpact.shake(level, well, 32.0, 0.5F, 16);
    }

    /** A blow rang hollow on an answer: the third turns the hall. */
    void hollow(ServerLevel level) {
        if (wrong >= 0 || silenced) return;
        if (++hollow >= HOLLOW) {
            BossSound.play(level, voice.shard().well(), "boss.first_voice.answer_sour", 3.0F, 1.0F);
            wrong(level);
        }
    }

    private void wrong(ServerLevel level) {
        wrong = 0;
        BossSound.play(level, voice.shard().well(), "boss.first_voice.converge", 4.0F, 0.6F);
    }

    /** Every figure claps inward in turn; the scene ends when the last clap has landed. */
    private boolean tickWrong(ServerLevel level, List<Player> players) {
        if (wrong % WRONG_GAP == 0 && wrong / WRONG_GAP < figures) {
            int i = Math.floorMod(fight.slot() - wrong / WRONG_GAP, figures);
            Vec3 at = fight.at(i), well = voice.shard().well();
            fight.flare(level, i);
            fight.act(i, "clap");
            fight.clap(at, Math.atan2(well.z - at.z, well.x - at.x));
        }
        wrong++;
        fight.runPending(level, players);
        return wrong > figures * WRONG_GAP && fight.quiet();
    }
}
