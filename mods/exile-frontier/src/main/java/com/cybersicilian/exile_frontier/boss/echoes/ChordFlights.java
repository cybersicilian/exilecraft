package com.cybersicilian.exile_frontier.boss.echoes;

import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * What the Broken Chord's free notes fly between calls (docs/bosses/21-echoes.md § The Broken Chord; #3111): the
 * Arpeggio (they rise over the heart and dive one at a time on circles under players) and the Sweep (they drift out and
 * spin at radius 9). A Cadence is both at once. Each takes its notes from {@link ChordFight} and gives them back.
 */
final class ChordFlights {
    static final int ARP_TELL = ChordFight.ARP_TELL, ARP_GAP = ChordFight.ARP_GAP, SWEEP_TELL = ChordFight.SWEEP_TELL,
            SWEEP_RUN = ChordFight.SWEEP_RUN;
    static final double ORBIT = ChordFight.ORBIT, DIVE_R = ChordFight.DIVE_R, SWEEP_R = ChordFight.SWEEP_R,
            SWEEP_IN = ChordFight.SWEEP_IN, SWEEP_OUT = ChordFight.SWEEP_OUT, SWEEP_DEG = ChordFight.SWEEP_DEG,
            NOTE_HIT = ChordFight.NOTE_HIT;
    static final float DIVE = ChordFight.DIVE, SWEEP = ChordFight.SWEEP;

    /** One note's dive in an arpeggio: where, and the arpeggio's tick it lands on. */
    private static final class Dive {
        final int note, lands;
        Vec3 at;

        Dive(int note, Vec3 at, int lands) {
            this.note = note;
            this.at = at;
            this.lands = lands;
        }
    }

    private final EchoEntity chord;
    private final ChordFight fight;
    /** Arpeggio: ticks since its tell began, or -1; its dives. */
    private int arpeggio = -1;
    private final List<Dive> dives = new ArrayList<>();
    /** Sweep: ticks since its tell began, or -1; its notes; who it has struck. */
    private int sweep = -1;
    private final List<Integer> sweepers = new ArrayList<>();
    private final Set<UUID> swept = new HashSet<>();

    ChordFlights(EchoEntity chord, ChordFight fight) {
        this.chord = chord;
        this.fight = fight;
    }

    /** True while no note is diving or sweeping. */
    boolean idle() {
        return arpeggio < 0 && sweep < 0;
    }

    void tick(ServerLevel level, List<Player> players) {
        tickArpeggio(level, players);
        tickSweep(level, players);
    }

    /** The dive circles ride the turning islands. */
    void ride(EchoShard shard, double by) {
        for (Dive d : dives) d.at = shard.turned(d.at, by);
    }

    void standDown() {
        dives.clear();
        sweepers.clear();
        arpeggio = -1;
        sweep = -1;
    }

    // ---- Arpeggio ----

    /** Up to {@code most} free notes rise and dive, each on a circle under a player; a Cadence keeps them off the sweep's ring. */
    void startArpeggio(ServerLevel level, List<Player> players, int most, boolean cadence) {
        dives.clear();
        Vec3 heart = chord.position();
        for (int i = 0; i < Math.min(most, players.size()); i++) {
            int note = fight.take(ChordFight.ON_ARP);
            if (note < 0) break;
            Vec3 at = players.get((i + chord.getRandom().nextInt(players.size())) % players.size()).position();
            double d = Math.hypot(at.x - heart.x, at.z - heart.z);
            if (cadence && d > SWEEP_IN - DIVE_R && d < SWEEP_OUT + DIVE_R && d > 1.0E-3) { // out of the sweep's ring
                double to = d < SWEEP_R ? SWEEP_IN - DIVE_R - 0.5 : SWEEP_OUT + DIVE_R + 0.5;
                at = new Vec3(heart.x + (at.x - heart.x) / d * to, at.y, heart.z + (at.z - heart.z) / d * to);
            }
            dives.add(new Dive(note, at, ARP_TELL + i * ARP_GAP));
            BossSound.play(level, heart, "boss.broken_chord.arpeggio", 1.5F, 1.0F + 0.2F * i);
        }
        if (dives.isEmpty()) return;
        arpeggio = 0;
        chord.act("arpeggio");
    }

    void tickArpeggio(ServerLevel level, List<Player> players) {
        if (arpeggio < 0) return;
        arpeggio++;
        int last = 0;
        for (int i = 0; i < dives.size(); i++) {
            Dive d = dives.get(i);
            last = Math.max(last, d.lands);
            ChordNoteEntity note = fight.note(d.note);
            if (arpeggio < d.lands - ARP_GAP) {
                note.glide(chord.position().add((i - 1.5) * 1.2, 4.0 + i * 0.5, 0.0)); // risen over the heart
            } else if (arpeggio < d.lands) {
                double t = 1.0 - (double) (d.lands - arpeggio) / ARP_GAP;
                note.glide(d.at.add(0.0, 6.0 * (1.0 - t), 0.0));
            } else if (arpeggio == d.lands) {
                note.glide(d.at);
                note.strike();
                BossSound.play(level, d.at, "boss.broken_chord.dive", 2.0F, 1.0F + 0.2F * i);
                for (Player p : players) if (ChordFight.inside(p, d.at, DIVE_R)) chord.strike(p, "broken_chord_dive", DIVE);
            }
            if (arpeggio < d.lands && arpeggio % 3 == 0) ChordFight.ring(level, d.at, DIVE_R, EchoesRig.fx(EchoesRig.P_SPARK));
        }
        if (arpeggio < last + 10) return;
        for (Dive d : dives) fight.release(d.note);
        dives.clear();
        arpeggio = -1;
    }

    // ---- Sweep ----

    void startSweep(ServerLevel level, int most) {
        sweepers.clear();
        for (int i = 0; i < most; i++) {
            int note = fight.take(ChordFight.ON_SWEEP);
            if (note >= 0) sweepers.add(note);
        }
        if (sweepers.isEmpty()) return;
        sweep = 0;
        swept.clear();
        chord.act("sweep");
        BossSound.play(level, chord.position(), "boss.broken_chord.sweep", 2.5F, 0.8F);
    }

    void tickSweep(ServerLevel level, List<Player> players) {
        if (sweep < 0) return;
        sweep++;
        double r = sweep < SWEEP_TELL ? ORBIT + (SWEEP_R - ORBIT) * sweep / SWEEP_TELL : SWEEP_R;
        double turn = sweep < SWEEP_TELL ? 0.0 : (sweep - SWEEP_TELL) * SWEEP_DEG;
        Vec3 c = chord.position();
        for (int i = 0; i < sweepers.size(); i++) {
            double a = Math.toRadians(turn + i * 360.0 / sweepers.size());
            Vec3 at = new Vec3(c.x + Math.cos(a) * r, c.y + 1.0 + (i % 2), c.z + Math.sin(a) * r);
            fight.note(sweepers.get(i)).glide(at);
            if (sweep < SWEEP_TELL) continue;
            for (Player p : players) {
                double dx = p.getX() - at.x, dz = p.getZ() - at.z;
                if (dx * dx + dz * dz <= NOTE_HIT * NOTE_HIT && p.getY() <= at.y + 3.0 && p.getY() + p.getBbHeight() >= at.y
                        && swept.add(p.getUUID())) {
                    chord.strike(p, "broken_chord_sweep", SWEEP);
                }
            }
        }
        if (sweep < SWEEP_TELL && sweep % 4 == 0) {
            ChordFight.ring(level, c, SWEEP_IN, EchoesRig.fx(EchoesRig.P_MOTE));
            ChordFight.ring(level, c, SWEEP_OUT, EchoesRig.fx(EchoesRig.P_MOTE));
        }
        if (sweep < SWEEP_TELL + SWEEP_RUN) return;
        for (int note : sweepers) fight.release(note);
        sweepers.clear();
        sweep = -1;
    }
}
