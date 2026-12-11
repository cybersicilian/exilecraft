package com.cybersicilian.exile_frontier.boss.echoes;

import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Broken Chord's fight (docs/bosses/21-echoes.md § The Broken Chord; #3111): four notes ({@link ChordNoteEntity})
 * orbit the heart and leave it on <b>calls</b>. Its verb is the group's: stand together on the call.
 *
 * <ul>
 *   <li><b>Unison</b>: a note plants over a radius-3 circle with N pips (20-tick call, 80-tick fuse). N players inside
 *   hold the chord: the heart loses 4% and staggers 40 ticks (×1.5 taken). Fewer: 15% per dark pip to everyone
 *   inside. Nobody: the note bursts, 40% within 8.</li>
 *   <li><b>Discord</b>: a note circles one player inside a radius-5 ring; at the end every other player in the ring
 *   takes 30%. A marked player lights no pips.</li>
 *   <li><b>Arpeggio</b>: notes rise over the heart (25 ticks) and dive one at a time, 8 ticks apart, each on a
 *   radius-2 circle under one of up to four players; 20% each.</li>
 *   <li><b>Sweep</b>: notes drift out (30 ticks) and spin at radius 9 for 90 ticks, 4° a tick; 25% to anyone they
 *   pass through (inside 6 or outside 11 is safe).</li>
 * </ul>
 * Calls come every 120 ticks (100 in phase 2, 80 in phase 3), Unison and Discord in turn; from phase 2 both at once,
 * the discord on a player the count does not need. N is 2 (3 from phase 2 with four or more players) and never more
 * than the players who can answer. Not yet (#3111's remainder): the islands, Chord Pair, Walking Unison, Cadence, Hum
 * Break, Hold the Chord and the Cracked Heart.
 */
final class ChordFight {
    static final int NOTES = 4, CALL_TELL = 20, FUSE = 80, STAGGER = 40, ARP_TELL = 25, ARP_GAP = 8, SWEEP_TELL = 30,
            SWEEP_RUN = 90, REST = 60;
    static final double ORBIT = 3.5, LIFT = 1.0, UNISON_R = 3.0, DISCORD_R = 5.0, BURST_R = 8.0, DIVE_R = 2.0,
            SWEEP_R = 9.0, SWEEP_DEG = 4.0, NOTE_HIT = 1.1, PLACE_SPREAD = 4.0;
    static final float HOLD_SHARE = 0.04F, DARK_PIP = 0.15F, BURST = 0.40F, DISCORD = 0.30F, DIVE = 0.20F, SWEEP = 0.25F;
    static final float STAGGER_HIT = 1.5F;

    /** A call running: where its note stands, who it marks (Discord), its pips and how long it has left. */
    private static final class Call {
        final boolean unison;
        final int note, pips;
        Vec3 at;
        final @Nullable UUID marked;
        int left = CALL_TELL + FUSE;

        Call(boolean unison, int note, Vec3 at, @Nullable UUID marked, int pips) {
            this.unison = unison;
            this.note = note;
            this.at = at;
            this.marked = marked;
            this.pips = pips;
        }
    }

    private final EchoEntity chord;
    private final List<ChordNoteEntity> notes = new ArrayList<>();
    private final List<Call> calls = new ArrayList<>();
    private int clock, rest = REST, stagger, nextUnison = 1;
    private double spin;
    /** Arpeggio: ticks since its tell began, or -1; its circles in dive order. */
    private int arpeggio = -1;
    private final List<Vec3> dives = new ArrayList<>();
    /** Sweep: ticks since its tell began, or -1; who it has struck. */
    private int sweep = -1;
    private final Set<UUID> swept = new HashSet<>();

    ChordFight(EchoEntity chord) {
        this.chord = chord;
    }

    boolean staggered() {
        return stagger > 0;
    }

    float taken(float amount) {
        return stagger > 0 ? amount * STAGGER_HIT : amount;
    }

    void tick(ServerLevel level) {
        if (notes.isEmpty()) callOut(level);
        notes.removeIf(n -> n.isRemoved());
        if (notes.size() < NOTES) {
            clear();
            return;
        }
        spin += 3.0;
        if (stagger > 0) stagger--;
        List<Player> players = chord.players();
        tickCalls(level, players);
        tickArpeggio(level);
        tickSweep(level, players);
        placeIdle();
        if (players.isEmpty() || stagger > 0) return;
        int every = chord.phase() >= 3 ? 80 : chord.phase() >= 2 ? 100 : 120;
        if (++clock >= every && freeNotes() >= 2) {
            clock = 0;
            call(level, players);
        } else if (--rest <= 0 && arpeggio < 0 && sweep < 0 && freeNotes() == NOTES && clock < every - 50) {
            rest = REST + chord.getRandom().nextInt(40);
            if (chord.getRandom().nextBoolean()) startArpeggio(level, players);
            else startSweep(level);
        }
    }

    // ---- the notes ----

    private void callOut(ServerLevel level) {
        for (int i = 0; i < NOTES; i++) {
            ChordNoteEntity note = FrontierRegistries.CHORD_NOTE.get().create(level);
            if (note == null) return;
            note.moveTo(orbit(i));
            level.addFreshEntity(note);
            notes.add(note);
        }
    }

    private Vec3 orbit(int i) {
        double a = Math.toRadians(spin + i * 90.0);
        return chord.position().add(Math.cos(a) * ORBIT, LIFT, Math.sin(a) * ORBIT);
    }

    private boolean busy(int note) {
        for (Call c : calls) if (c.note == note) return true;
        return arpeggio >= 0 || sweep >= 0;
    }

    private int freeNotes() {
        int n = 0;
        for (int i = 0; i < NOTES; i++) if (!busy(i)) n++;
        return n;
    }

    private int freeNote(Set<Integer> taken) {
        for (int i = 0; i < NOTES; i++) if (!busy(i) && !taken.contains(i)) return i;
        return -1;
    }

    /** Every note not on a call, an arpeggio or a sweep keeps its orbit. */
    private void placeIdle() {
        for (int i = 0; i < NOTES; i++) if (!busy(i)) notes.get(i).glide(orbit(i));
    }

    // ---- calls ----

    private void call(ServerLevel level, List<Player> players) {
        boolean both = chord.phase() >= 2 && players.size() >= 2;
        int want = chord.phase() >= 2 && players.size() >= 4 ? 3 : 2;
        Set<Integer> taken = new HashSet<>();
        Player marked = null;
        if (both || nextUnison == 0) {
            marked = players.get(chord.getRandom().nextInt(players.size()));
            int note = freeNote(taken);
            taken.add(note);
            calls.add(new Call(false, note, marked.position(), marked.getUUID(), 0));
            BossSound.play(level, marked.position(), "boss.broken_chord.discord", 2.0F, 0.8F);
        }
        if (both || nextUnison == 1) {
            int note = freeNote(taken);
            if (note >= 0) {
                int answer = players.size() - (marked != null ? 1 : 0);
                int pips = Math.max(1, Math.min(want, answer));
                Vec3 at = placeUnison(players, marked);
                calls.add(new Call(true, note, at, null, pips));
                BossSound.play(level, at, "boss.broken_chord.unison", 2.0F, 1.0F);
            }
        }
        if (!both) nextUnison = 1 - nextUnison;
        chord.act("call");
    }

    /** Near the players who can answer, a little off their middle, so they can all reach it at a walk. */
    private Vec3 placeUnison(List<Player> players, @Nullable Player marked) {
        Vec3 sum = Vec3.ZERO;
        int n = 0;
        for (Player p : players) {
            if (p == marked) continue;
            sum = sum.add(p.position());
            n++;
        }
        Vec3 mid = n == 0 ? chord.position() : sum.scale(1.0 / n);
        double a = chord.getRandom().nextDouble() * Math.PI * 2.0, r = chord.getRandom().nextDouble() * PLACE_SPREAD;
        return new Vec3(mid.x + Math.cos(a) * r, Math.floor(mid.y), mid.z + Math.sin(a) * r);
    }

    private void tickCalls(ServerLevel level, List<Player> players) {
        for (int k = calls.size() - 1; k >= 0; k--) {
            Call c = calls.get(k);
            c.left--;
            ChordNoteEntity note = notes.get(c.note);
            if (!c.unison && c.marked != null) {
                Player m = level.getPlayerByUUID(c.marked);
                if (m != null && m.isAlive()) c.at = m.position();
                double a = Math.toRadians(spin * 2.0);
                note.glide(c.at.add(Math.cos(a) * DISCORD_R, 1.0, Math.sin(a) * DISCORD_R));
            } else {
                note.glide(c.at.add(0.0, 3.0, 0.0));
            }
            if (c.left % 4 == 0) drawCall(level, c, players);
            if (c.left > 0) continue;
            calls.remove(k);
            if (c.unison) resolveUnison(level, c, players);
            else resolveDiscord(level, c, players);
        }
    }

    private boolean inside(Player p, Vec3 at, double r) {
        double dx = p.getX() - at.x, dz = p.getZ() - at.z;
        return dx * dx + dz * dz <= r * r && Math.abs(p.getY() - at.y) <= 3.0;
    }

    private boolean marked(Player p) {
        for (Call c : calls) if (!c.unison && p.getUUID().equals(c.marked)) return true;
        return false;
    }

    private void resolveUnison(ServerLevel level, Call c, List<Player> players) {
        List<Player> in = new ArrayList<>();
        for (Player p : players) if (inside(p, c.at, UNISON_R) && !marked(p)) in.add(p);
        notes.get(c.note).strike();
        if (in.isEmpty()) {
            BossSound.play(level, c.at, "boss.broken_chord.burst", 3.0F, 0.6F);
            ring(level, c.at, BURST_R, EchoesRig.fx(EchoesRig.P_STARFIRE));
            for (Player p : players) if (inside(p, c.at, BURST_R)) chord.strike(p, "broken_chord_burst", BURST);
        } else if (in.size() >= c.pips) {
            BossSound.play(level, c.at, "boss.broken_chord.unison", 3.0F, 1.5F);
            chord.hurtHeld(HOLD_SHARE);
            stagger = STAGGER;
            chord.act(EchoesRig.STAGGER);
        } else {
            float share = DARK_PIP * (c.pips - in.size());
            for (Player p : in) chord.strike(p, "broken_chord_unison", share);
        }
    }

    private void resolveDiscord(ServerLevel level, Call c, List<Player> players) {
        notes.get(c.note).strike();
        BossSound.play(level, c.at, "boss.broken_chord.discord", 3.0F, 0.6F);
        ring(level, c.at, DISCORD_R, EchoesRig.fx(EchoesRig.P_SPARK));
        for (Player p : players) {
            if (!p.getUUID().equals(c.marked) && inside(p, c.at, DISCORD_R)) chord.strike(p, "broken_chord_discord", DISCORD);
        }
    }

    /** The circle and its pips (lit by those inside), or the discord's ring, and the fuse's clock. */
    private void drawCall(ServerLevel level, Call c, List<Player> players) {
        double r = c.unison ? UNISON_R : DISCORD_R;
        ring(level, c.at, r, EchoesRig.fx(c.unison ? EchoesRig.P_MOTE : EchoesRig.P_SPARK));
        double fuse = 1.0 - (double) c.left / (CALL_TELL + FUSE);
        double hand = Math.PI * 2.0 * fuse;
        level.sendParticles(EchoesRig.fx(EchoesRig.P_STARFIRE), c.at.x + Math.cos(hand) * r * 0.8, c.at.y + 0.1,
                c.at.z + Math.sin(hand) * r * 0.8, 1, 0.0, 0.0, 0.0, 0.0);
        if (!c.unison) return;
        int lit = 0;
        for (Player p : players) if (inside(p, c.at, UNISON_R) && !marked(p)) lit++;
        for (int i = 0; i < c.pips; i++) {
            double a = Math.PI * 2.0 * i / c.pips;
            ParticleOptions pip = EchoesRig.fx(i < lit ? EchoesRig.P_STARFIRE : EchoesRig.P_SHARD);
            level.sendParticles(pip, c.at.x + Math.cos(a) * (r + 0.6), c.at.y + 0.3, c.at.z + Math.sin(a) * (r + 0.6),
                    2, 0.05, 0.05, 0.05, 0.0);
        }
    }

    private static void ring(ServerLevel level, Vec3 at, double r, ParticleOptions fx) {
        int n = Mth.ceil(r * 6.0);
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2.0 * i / n;
            level.sendParticles(fx, at.x + Math.cos(a) * r, at.y + 0.1, at.z + Math.sin(a) * r, 1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    // ---- Arpeggio ----

    private void startArpeggio(ServerLevel level, List<Player> players) {
        arpeggio = 0;
        dives.clear();
        for (int i = 0; i < Math.min(NOTES, players.size()); i++) dives.add(players.get(i).position());
        chord.act("arpeggio");
        for (int i = 0; i < NOTES; i++) BossSound.play(level, chord.position(), "boss.broken_chord.arpeggio", 1.5F, 1.0F + 0.2F * i);
    }

    private void tickArpeggio(ServerLevel level) {
        if (arpeggio < 0) return;
        arpeggio++;
        for (int i = 0; i < NOTES; i++) {
            int lands = ARP_TELL + i * ARP_GAP;
            if (i >= dives.size() || arpeggio < lands - ARP_GAP) {
                notes.get(i).glide(chord.position().add((i - 1.5) * 1.2, 4.0 + i * 0.5, 0.0)); // risen over the heart
                continue;
            }
            Vec3 at = dives.get(i);
            if (arpeggio < lands) {
                double t = 1.0 - (double) (lands - arpeggio) / ARP_GAP;
                notes.get(i).glide(at.add(0.0, 6.0 * (1.0 - t), 0.0));
            } else if (arpeggio == lands) {
                notes.get(i).strike();
                BossSound.play(level, at, "boss.broken_chord.dive", 2.0F, 1.0F + 0.2F * i);
                for (Player p : chord.players()) if (inside(p, at, DIVE_R)) chord.strike(p, "broken_chord_dive", DIVE);
            }
            if (arpeggio < lands && arpeggio % 3 == 0) ring(level, at, DIVE_R, EchoesRig.fx(EchoesRig.P_SPARK));
        }
        if (arpeggio >= ARP_TELL + NOTES * ARP_GAP + 10) arpeggio = -1;
    }

    // ---- Sweep ----

    private void startSweep(ServerLevel level) {
        sweep = 0;
        swept.clear();
        chord.act("sweep");
        BossSound.play(level, chord.position(), "boss.broken_chord.sweep", 2.5F, 0.8F);
    }

    private void tickSweep(ServerLevel level, List<Player> players) {
        if (sweep < 0) return;
        sweep++;
        double r = sweep < SWEEP_TELL ? ORBIT + (SWEEP_R - ORBIT) * sweep / SWEEP_TELL : SWEEP_R;
        double turn = sweep < SWEEP_TELL ? 0.0 : (sweep - SWEEP_TELL) * SWEEP_DEG;
        Vec3 c = chord.position();
        for (int i = 0; i < NOTES; i++) {
            double a = Math.toRadians(turn + i * 90.0);
            Vec3 at = new Vec3(c.x + Math.cos(a) * r, c.y + 1.0 + (i % 2), c.z + Math.sin(a) * r);
            notes.get(i).glide(at);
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
            ring(level, c, SWEEP_R - 1.5, EchoesRig.fx(EchoesRig.P_MOTE));
            ring(level, c, SWEEP_R + 1.5, EchoesRig.fx(EchoesRig.P_MOTE));
        }
        if (sweep >= SWEEP_TELL + SWEEP_RUN) sweep = -1;
    }

    /** Its notes gone with it (death, a reset, an unload). */
    void clear() {
        notes.forEach(n -> n.discard());
        notes.clear();
        calls.clear();
        arpeggio = -1;
        sweep = -1;
    }
}
