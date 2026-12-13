package com.cybersicilian.exile_frontier.boss.echoes;

import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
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
 *   <li><b>Arpeggio</b>: free notes rise over the heart (25 ticks) and dive one at a time, 8 ticks apart, each on a
 *   radius-2 circle under a player; 20% each. <b>Sweep</b>: free notes drift out (30 ticks) and spin at radius 9 for 90
 *   ticks, 4° a tick; 25% (inside 6 or outside 11 is safe). Both are flown by the notes no call holds, two at most,
 *   so a call always has its note.</li>
 *   <li><b>Hold the Chord</b> (phase 2 begins): {@link HoldTheChord}; then the slab splits into four islands.</li>
 *   <li>On the islands: <b>Unison and Discord together</b> (the discord on a player the count does not need),
 *   <b>Chord Pair</b> (two circles on two islands, 2 pips each; both held staggers it 60) and the <b>Hum Break</b>
 *   (one gap widens to 6 for 160 ticks; no call needs a crossing that hums).</li>
 *   <li><b>The Cracked Heart</b> (phase 3 begins): it sheds its side plates over 40 untargetable ticks and the islands
 *   begin to turn. Then <b>Walking Unison</b> (the circle slides 6 blocks along a drawn path over its fuse, perhaps
 *   over a gap), <b>Cadence</b> (a Sweep and an Arpeggio at once, no dive in the sweep's ring) and two gaps humming.</li>
 * </ul>
 * Calls come every 120 ticks, 100 on the islands and 80 from the Cracked Heart. N is 2, then 3 with four players (4
 * with six, 5 with eight), and never more than the players who can answer it in walking reach: those in the fight, not
 * in the catch, not marked, and not across a humming gap. Alone, N is 1 and discords are arpeggios. Dissonant's Exact
 * Chord (from the Cracked Heart): more feet than pips sours a unison (15% to all inside, no stagger) and two discords
 * come at once. Hollow: two players within 3 blocks for 200 ticks outside a unison get the next discord.
 */
final class ChordFight {
    static final int NOTES = 4, CALL_TELL = 20, FUSE = 80, STAGGER = 40, PAIR_STAGGER = 60, ARP_TELL = 25, ARP_GAP = 8,
            SWEEP_TELL = 30, SWEEP_RUN = 90, REST = 60, CRACK = 40, SPLIT_TELL = 40, HUM_EVERY = 300, HUDDLE = 200,
            FILLER_NOTES = 2;
    static final double ORBIT = 3.5, LIFT = 1.0, UNISON_R = 3.0, DISCORD_R = 5.0, BURST_R = 8.0, DIVE_R = 2.0,
            SWEEP_R = 9.0, SWEEP_IN = 7.5, SWEEP_OUT = 10.5, SWEEP_DEG = 4.0, NOTE_HIT = 1.1, PLACE_SPREAD = 4.0,
            WALK_LEN = 6.0, REACH = 12.0, HUDDLE_R = 3.0, EDGE = 5.0;
    static final float HOLD_SHARE = 0.04F, DARK_PIP = 0.15F, BURST = 0.40F, DISCORD = 0.30F, DIVE = 0.20F, SWEEP = 0.25F;
    static final float STAGGER_HIT = 1.5F, STRUCK_HIT = 2.0F;
    static final int IDLE = 0, ON_CALL = 1, ON_ARP = 2, ON_SWEEP = 3;

    /** A call running: its note, where it stands, who it marks (Discord), its pips, its path (Walking) and its fuse. */
    static final class Call {
        final boolean unison, exact;
        final int note, pips, set;
        Vec3 at;
        final @Nullable UUID marked;
        @Nullable Vec3 from, to;
        int left = CALL_TELL + FUSE;

        Call(boolean unison, int note, Vec3 at, @Nullable UUID marked, int pips, int set, boolean exact) {
            this.unison = unison;
            this.note = note;
            this.at = at;
            this.marked = marked;
            this.pips = pips;
            this.set = set;
            this.exact = exact;
        }
    }

    private final EchoEntity chord;
    private final List<ChordNoteEntity> notes = new ArrayList<>();
    private final List<Call> calls = new ArrayList<>();
    private final int[] job = new int[NOTES];
    /** Per set of calls made together: how many unisons it had, and how many were held. */
    private final Map<Integer, int[]> sets = new HashMap<>();
    private int clock, rest = REST, stagger, nextUnison = 1, set, humClock, huddle, crack = -1, split = -1;
    private float staggerHit = STAGGER_HIT;
    private double spin;
    private @Nullable UUID huddled;
    private @Nullable HoldTheChord hold;
    private final ChordFlights flights;

    ChordFight(EchoEntity chord) {
        this.chord = chord;
        this.flights = new ChordFlights(chord, this);
    }

    boolean staggered() {
        return stagger > 0;
    }

    float taken(float amount) {
        return stagger > 0 ? amount * staggerHit : amount;
    }

    /** True through Hold the Chord and the Cracked Heart. */
    boolean untargetable() {
        return hold != null || crack >= 0;
    }

    ChordNoteEntity note(int i) {
        return notes.get(i);
    }

    /** The heart lies on the floor for {@code ticks}, taking {@code hit} times the damage. */
    void strike(int ticks, float hit) {
        stagger = ticks;
        staggerHit = hit;
        chord.act(EchoesRig.STAGGER);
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
        EchoShard shard = chord.shard();
        List<Player> players = chord.arena().standing();
        ride(shard);
        if (hold != null) {
            if (!hold.tick(level, players)) return;
            split = (hold.won() ? HoldTheChord.STRUCK : 0) + SPLIT_TELL;
            hold = null;
        }
        if (crack >= 0) {
            placeIdle();
            if (++crack >= CRACK) {
                crack = -1;
                shard.setStage(level, 3);
            }
            return;
        }
        if (split >= 0) {
            if (split <= SPLIT_TELL && split % 4 == 0) for (int arm = 0; arm < 4; arm++) shard.crackle(level, arm);
            if (--split < 0) shard.setStage(level, 2);
        }
        tickCalls(level, players);
        flights.tick(level, players);
        placeIdle();
        if (players.isEmpty()) return;
        int stage = shard.stage();
        if (chord.phase() > stage) { // a scene is due: it waits for the calls and dives already begun
            if (split >= 0 || !quiet()) return;
            if (stage < 2) {
                hold = new HoldTheChord(chord, this);
            } else {
                crack = 0;
                chord.act(EchoesRig.STAGGER);
                BossSound.play(level, chord.position(), "boss.broken_chord.burst", 4.0F, 0.5F);
                level.sendParticles(EchoesRig.fx(EchoesRig.P_SHARD), chord.getX(), chord.getY() + 1.5, chord.getZ(), 40, 1.0, 1.0, 1.0, 0.2);
            }
            return;
        }
        if (stagger > 0 || split >= 0) return;
        huddle(players);
        if (stage >= 2 && ++humClock >= HUM_EVERY) humBreak(level, shard, stage >= 3 ? 2 : 1);
        int every = stage >= 3 ? 80 : stage >= 2 ? 100 : 120;
        if (++clock >= every && call(level, players, stage)) clock = 0;
        if (--rest <= 0 && flights.idle() && free() >= 1) {
            rest = REST + chord.getRandom().nextInt(40);
            boolean both = stage >= 3 && free() >= 2 && chord.getRandom().nextBoolean();
            if (both) { // Cadence
                flights.startSweep(level, 1);
                flights.startArpeggio(level, players, 1, true);
            } else if (free() >= 2 && chord.getRandom().nextBoolean()) {
                flights.startSweep(level, FILLER_NOTES);
            } else {
                flights.startArpeggio(level, players, FILLER_NOTES, false);
            }
        }
    }

    private boolean quiet() {
        return calls.isEmpty() && flights.idle();
    }

    /** Circles and dives ride the turning islands. */
    private void ride(EchoShard shard) {
        double by = shard.turning();
        if (by == 0.0) return;
        for (Call c : calls) {
            if (!c.unison) continue;
            c.at = shard.turned(c.at, by);
            if (c.from != null) c.from = shard.turned(c.from, by);
            if (c.to != null) c.to = shard.turned(c.to, by);
        }
        flights.ride(shard, by);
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

    private int free() {
        int n = 0;
        for (int i = 0; i < NOTES; i++) if (job[i] == IDLE) n++;
        return n;
    }

    /** Takes a free note for {@code work}, or -1. */
    int take(int work) {
        for (int i = 0; i < NOTES; i++) {
            if (job[i] == IDLE) {
                job[i] = work;
                return i;
            }
        }
        return -1;
    }

    /** Note {@code i} has nothing to do again. */
    void release(int i) {
        job[i] = IDLE;
    }

    /** Every note with nothing to do keeps its orbit. */
    private void placeIdle() {
        for (int i = 0; i < NOTES; i++) if (job[i] == IDLE) notes.get(i).glide(orbit(i));
    }

    // ---- who can answer ----

    /** The pips a unison asks of {@code players} at {@code stage}, before it is cut to those who can reach it. */
    static int pips(int stage, int players) {
        if (players <= 1) return 1;
        int want = stage < 2 ? 2 : players >= 8 ? 5 : players >= 6 ? 4 : players >= 4 ? 3 : 2;
        return Math.min(want, players);
    }

    private boolean marked(Player p) {
        for (Call c : calls) if (!c.unison && p.getUUID().equals(c.marked)) return true;
        return false;
    }

    static boolean inside(Player p, Vec3 at, double r) {
        double dx = p.getX() - at.x, dz = p.getZ() - at.z;
        return dx * dx + dz * dz <= r * r && Math.abs(p.getY() - at.y) <= 3.0;
    }

    /** Hollow: a pair that huddles outside any unison is split by the next discord. */
    private void huddle(List<Player> players) {
        if (!Resonance.hollow(chord.level().getServer())) return;
        Player found = null;
        for (int i = 0; i < players.size() && found == null; i++) {
            Player a = players.get(i);
            if (inUnison(a)) continue;
            for (int k = i + 1; k < players.size(); k++) {
                if (!inUnison(players.get(k)) && a.distanceToSqr(players.get(k)) <= HUDDLE_R * HUDDLE_R) {
                    found = a;
                    break;
                }
            }
        }
        if (found == null) huddle = 0;
        else if (++huddle >= HUDDLE) {
            huddle = 0;
            huddled = found.getUUID();
        }
    }

    private boolean inUnison(Player p) {
        for (Call c : calls) if (c.unison && inside(p, c.at, UNISON_R)) return true;
        return false;
    }

    // ---- calls ----

    /** Makes the next call or set of calls; false if the notes it needs are not free yet. */
    private boolean call(ServerLevel level, List<Player> players, int stage) {
        boolean solo = players.size() == 1, exact = stage >= 3 && Resonance.dissonant(level.getServer());
        int want = pips(stage, players.size()), id = ++set;
        Player forced = huddled == null ? null : level.getPlayerByUUID(huddled);
        if (forced != null && !players.contains(forced)) forced = null;
        if (stage < 2) {
            boolean unison = (nextUnison == 1 && forced == null) || solo;
            if (solo && nextUnison == 0) { // alone, a discord's turn is an arpeggio's
                nextUnison = 1;
                if (flights.idle() && free() >= 1) flights.startArpeggio(level, players, FILLER_NOTES, false);
                return true;
            }
            if (free() < 1) return false;
            if (unison) plant(level, players, List.of(), want, id, exact, false);
            else discord(level, forced != null ? forced : players.get(chord.getRandom().nextInt(players.size())), id);
            nextUnison = unison ? 0 : 1;
        } else {
            int kind = solo ? (stage >= 3 ? chord.getRandom().nextInt(2) * 2 : 0) : chord.getRandom().nextInt(stage >= 3 ? 3 : 2);
            if (kind == 1) { // Chord Pair: two circles on two islands (three with eight players)
                int circles = players.size() >= 8 ? 3 : 2;
                if (free() < circles) return false;
                int each = Math.max(1, Math.min(2, players.size() / circles));
                Set<Integer> used = new HashSet<>();
                for (int i = 0; i < circles; i++) {
                    Call c = plant(level, players, List.of(), each, id, exact, false, used);
                    if (c != null) used.add(EchoShard.chordIsland(c.at.x - chord.shard().well().x, c.at.z - chord.shard().well().z,
                            chord.shard().turn()));
                }
            } else {
                int discords = solo ? 0 : Math.min(players.size() - 1, players.size() >= 8 || exact ? 2 : 1);
                if (free() < discords + 1) return false;
                List<Player> marks = new ArrayList<>();
                List<Player> pool = new ArrayList<>(players);
                if (forced != null && discords > 0) {
                    marks.add(forced);
                    pool.remove(forced);
                }
                while (marks.size() < discords && !pool.isEmpty()) marks.add(pool.remove(chord.getRandom().nextInt(pool.size())));
                for (Player m : marks) discord(level, m, id);
                plant(level, players, marks, want, id, exact, kind == 2);
            }
        }
        if (forced != null) huddled = null;
        chord.act("call");
        return true;
    }

    private void discord(ServerLevel level, Player marked, int id) {
        int note = take(ON_CALL);
        if (note < 0) return;
        calls.add(new Call(false, note, marked.position(), marked.getUUID(), 0, id, false));
        BossSound.play(level, marked.position(), "boss.broken_chord.discord", 2.0F, 0.8F);
    }

    private @Nullable Call plant(ServerLevel level, List<Player> players, List<Player> marks, int want, int id, boolean exact, boolean walking) {
        return plant(level, players, marks, want, id, exact, walking, Set.of());
    }

    /**
     * Plants a unison where the players who can answer it can reach it at a walk, on an island not in {@code taken}.
     * Its pips are cut to those players, so the count always works.
     */
    private @Nullable Call plant(ServerLevel level, List<Player> players, List<Player> marks, int want, int id, boolean exact,
            boolean walking, Set<Integer> taken) {
        EchoShard shard = chord.shard();
        Vec3 well = shard.well();
        List<Player> able = new ArrayList<>();
        for (Player p : players) if (!marks.contains(p) && !marked(p)) able.add(p);
        if (able.isEmpty()) return null;
        Vec3 at;
        int island = -1;
        if (shard.stage() < 2) {
            Player seed = able.get(chord.getRandom().nextInt(able.size()));
            able.sort((a, b) -> Double.compare(a.distanceToSqr(seed), b.distanceToSqr(seed)));
            Vec3 sum = Vec3.ZERO;
            int n = Math.min(want, able.size());
            for (int i = 0; i < n; i++) sum = sum.add(able.get(i).position());
            double a = chord.getRandom().nextDouble() * Math.PI * 2.0, r = chord.getRandom().nextDouble() * PLACE_SPREAD;
            at = ChordGround.clamp(shard, sum.scale(1.0 / n).add(Math.cos(a) * r, 0.0, Math.sin(a) * r), -1);
        } else {
            int[] on = new int[4];
            for (Player p : able) on[EchoShard.chordIsland(p.getX() - well.x, p.getZ() - well.z, shard.turn())]++;
            int best = -1;
            for (int i = 0; i < 4; i++) {
                if (taken.contains(i)) continue;
                if (best < 0 || ChordGround.reach(shard, on, i) > ChordGround.reach(shard, on, best) || (ChordGround.reach(shard, on, i) == ChordGround.reach(shard, on, best) && on[i] > on[best])) best = i;
            }
            if (best < 0) return null;
            island = best;
            Vec3 sum = Vec3.ZERO;
            int n = 0;
            for (Player p : able) {
                if (EchoShard.chordIsland(p.getX() - well.x, p.getZ() - well.z, shard.turn()) != island) continue;
                sum = sum.add(p.position());
                n++;
            }
            at = ChordGround.clamp(shard, n == 0 ? shard.islandMiddle(island) : sum.scale(1.0 / n), island);
        }
        at = new Vec3(at.x, well.y, at.z);
        int can = 0;
        for (Player p : able) {
            if (Math.hypot(p.getX() - at.x, p.getZ() - at.z) > REACH + UNISON_R) continue;
            if (island >= 0 && !ChordGround.crosses(shard, EchoShard.chordIsland(p.getX() - well.x, p.getZ() - well.z, shard.turn()), island)) continue;
            can++;
        }
        int note = take(ON_CALL);
        if (note < 0) return null;
        Call c = new Call(true, note, at, null, Math.max(1, Math.min(want, can)), id, exact);
        if (walking) walk(shard, c, island);
        calls.add(c);
        sets.computeIfAbsent(id, k -> new int[2])[0]++;
        BossSound.play(level, at, "boss.broken_chord.unison", 2.0F, 1.0F);
        return c;
    }

    /** A Walking Unison's path: 6 blocks, over the gap beside it if that gap is quiet, else toward its island's middle. */
    private void walk(EchoShard shard, Call c, int island) {
        Vec3 well = shard.well(), out = new Vec3(c.at.x - well.x, 0.0, c.at.z - well.z);
        boolean cross = island >= 0 && !shard.humming(island) && chord.getRandom().nextBoolean();
        Vec3 dir;
        if (cross) { // across arm `island`, the gap clockwise-behind this island
            double a = Math.toRadians(shard.turn() + island * 90.0);
            Vec3 arm = new Vec3(Math.cos(a), 0.0, Math.sin(a));
            double along = Mth.clamp(out.dot(arm), EDGE + 1.0, EchoShard.CHORD_HALF - UNISON_R - 1.0);
            Vec3 side = new Vec3(-arm.z, 0.0, arm.x); // toward this island
            c.at = well.add(arm.scale(along)).add(side.scale(3.5)).add(0.0, c.at.y - well.y, 0.0);
            dir = side.scale(-1.0);
        } else {
            Vec3 mid = island >= 0 ? shard.islandMiddle(island) : well;
            Vec3 to = new Vec3(mid.x - c.at.x, 0.0, mid.z - c.at.z);
            dir = to.lengthSqr() < 1.0E-3 ? new Vec3(1.0, 0.0, 0.0) : to.normalize();
        }
        c.from = c.at;
        c.to = c.at.add(dir.scale(WALK_LEN));
    }

    /** The Hum Break: {@code gaps} quiet arms that no circle or path stands beside open to 6. */
    private void humBreak(ServerLevel level, EchoShard shard, int gaps) {
        Vec3 well = shard.well();
        List<Integer> arms = new ArrayList<>(List.of(0, 1, 2, 3));
        java.util.Collections.shuffle(arms, new java.util.Random(chord.getRandom().nextLong()));
        int opened = 0;
        for (int arm : arms) {
            if (opened >= gaps || shard.humming(arm)) continue;
            double a = Math.toRadians(shard.turn() + arm * 90.0);
            boolean needed = false;
            for (Call c : calls) {
                if (!c.unison) continue;
                for (Vec3 p : c.to == null ? List.of(c.at) : List.of(c.at, c.to)) {
                    double x = p.x - well.x, z = p.z - well.z;
                    double along = x * Math.cos(a) + z * Math.sin(a), across = Math.abs(-x * Math.sin(a) + z * Math.cos(a));
                    if (along > 0.0 && across < EchoShard.HUM_GAP / 2.0 + UNISON_R + 1.0) needed = true;
                }
            }
            if (needed) continue;
            shard.humBreak(arm);
            opened++;
        }
        if (opened > 0) {
            humClock = 0;
            BossSound.play(level, chord.position(), "boss.broken_chord.hum", 3.0F, 0.7F);
        }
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
                if (c.from != null && c.to != null && c.left < FUSE) c.at = c.from.lerp(c.to, 1.0 - (double) c.left / FUSE);
                note.glide(c.at.add(0.0, 3.0, 0.0));
            }
            if (c.left % 4 == 0) drawCall(level, c, players);
            if (c.left > 0) continue;
            calls.remove(k);
            job[c.note] = IDLE;
            if (c.unison) resolveUnison(level, c, players);
            else resolveDiscord(level, c, players);
        }
    }

    private void resolveUnison(ServerLevel level, Call c, List<Player> players) {
        List<Player> in = new ArrayList<>();
        for (Player p : players) if (inside(p, c.at, UNISON_R) && !marked(p)) in.add(p);
        notes.get(c.note).strike();
        int[] tally = sets.getOrDefault(c.set, new int[2]);
        if (in.isEmpty()) {
            BossSound.play(level, c.at, "boss.broken_chord.burst", 3.0F, 0.6F);
            ring(level, c.at, BURST_R, EchoesRig.fx(EchoesRig.P_STARFIRE));
            for (Player p : players) if (inside(p, c.at, BURST_R)) chord.strike(p, "broken_chord_burst", BURST);
        } else if (c.exact && in.size() > c.pips) { // Exact Chord: too many feet sour it
            BossSound.play(level, c.at, "boss.broken_chord.discord", 3.0F, 1.2F);
            for (Player p : in) chord.strike(p, "broken_chord_unison", DARK_PIP);
        } else if (in.size() >= c.pips) {
            BossSound.play(level, c.at, "boss.broken_chord.held", 3.0F, 1.0F);
            chord.hurtHeld(HOLD_SHARE);
            tally[1]++;
            strike(tally[0] >= 2 && tally[1] >= tally[0] ? PAIR_STAGGER : Math.max(stagger, STAGGER), STAGGER_HIT);
            chord.finisher().free(); // Unison's way out is the Chord's verb: the group stood together on the call
        } else {
            float share = DARK_PIP * (c.pips - in.size());
            for (Player p : in) chord.strike(p, "broken_chord_unison", share);
        }
        boolean open = false;
        for (Call other : calls) if (other.unison && other.set == c.set) open = true;
        if (!open) sets.remove(c.set);
    }

    private void resolveDiscord(ServerLevel level, Call c, List<Player> players) {
        notes.get(c.note).strike();
        BossSound.play(level, c.at, "boss.broken_chord.discord", 3.0F, 0.6F);
        ring(level, c.at, DISCORD_R, EchoesRig.fx(EchoesRig.P_SPARK));
        for (Player p : players) {
            if (!p.getUUID().equals(c.marked) && inside(p, c.at, DISCORD_R)) chord.strike(p, "broken_chord_discord", DISCORD);
        }
    }

    /** The circle and its pips (lit by those inside), or the discord's ring, the path, and the fuse's clock. */
    private void drawCall(ServerLevel level, Call c, List<Player> players) {
        double r = c.unison ? UNISON_R : DISCORD_R;
        ring(level, c.at, r, EchoesRig.fx(c.unison ? EchoesRig.P_MOTE : EchoesRig.P_SPARK));
        double fuse = 1.0 - (double) c.left / (CALL_TELL + FUSE);
        double hand = Math.PI * 2.0 * fuse;
        level.sendParticles(EchoesRig.fx(EchoesRig.P_STARFIRE), c.at.x + Math.cos(hand) * r * 0.8, c.at.y + 0.1,
                c.at.z + Math.sin(hand) * r * 0.8, 1, 0.0, 0.0, 0.0, 0.0);
        if (!c.unison) return;
        if (c.to != null) {
            for (double t = 0.0; t <= 1.0; t += 0.125) {
                Vec3 p = c.at.lerp(c.to, t);
                level.sendParticles(EchoesRig.LIGHT, p.x, p.y + 0.1, p.z, 1, 0.1, 0.0, 0.1, 0.0);
            }
        }
        int lit = 0;
        for (Player p : players) if (inside(p, c.at, UNISON_R) && !marked(p)) lit++;
        pips(level, c.at, r, c.pips, lit);
    }

    /** {@code n} pips round a circle, the first {@code lit} of them lit. */
    static void pips(ServerLevel level, Vec3 at, double r, int n, int lit) {
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2.0 * i / n;
            ParticleOptions pip = EchoesRig.fx(i < lit ? EchoesRig.P_STARFIRE : EchoesRig.P_SHARD);
            level.sendParticles(pip, at.x + Math.cos(a) * (r + 0.6), at.y + 0.3, at.z + Math.sin(a) * (r + 0.6),
                    2, 0.05, 0.05, 0.05, 0.0);
        }
    }

    static void ring(ServerLevel level, Vec3 at, double r, ParticleOptions fx) {
        int n = Mth.ceil(r * 6.0);
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2.0 * i / n;
            level.sendParticles(fx, at.x + Math.cos(a) * r, at.y + 0.1, at.z + Math.sin(a) * r, 1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    /** Nobody is in the fight: every call and dive is dropped and the notes go back to their orbit. */
    void standDown() {
        calls.clear();
        flights.standDown();
        sets.clear();
        java.util.Arrays.fill(job, IDLE);
        hold = null;
        crack = -1;
        clock = 0;
    }

    /** Its notes gone with it (death, a reset, an unload). */
    void clear() {
        notes.forEach(n -> n.discard());
        notes.clear();
        standDown();
    }
}
