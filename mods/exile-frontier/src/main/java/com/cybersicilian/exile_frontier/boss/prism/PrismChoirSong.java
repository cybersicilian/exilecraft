package com.cybersicilian.exile_frontier.boss.prism;

import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Choir's song through phases 1 and 2 and the Octave (docs/bosses/19-prism-choir.md, "Attacks", #3101): the
 * scheduler that starts a Hymn every {@link #HYMN_EVERY} ticks (a Duet in phase 2), a Facet Fall between them, a Solo
 * at anyone flying more than 3 blocks up (and, in phase 2, at the player it has left alone longest), the Dome Focus on
 * anyone hanging 6 up, the Rising Chord at the end of each unvoiced window, and at 30% the Octave. Phase 3, the Heart,
 * is {@link PrismChoirHeart}. The same tell always means the same attack, and no two of its blows land on one player
 * within {@link ChoirBeams#GRACE} ticks.
 *
 * <p><b>Hollow</b> (#3454; plan § Resonance modes: "Wait by a mirror and it sings to the one nobody is near"): a hymn
 * or Duet half is <i>camped</i> when a player stood within {@link #CAMP} blocks of its mirror as its tell began. Once
 * {@link #CAMPED_RETURNS} camped beams have been returned in a Hollow world, every later hymn and Duet half sings at
 * the free mirror farthest from any player ({@link #farthest}; ties go clockwise), and the Octave knocks the far
 * mirrors furthest off home ({@link #octaveSteps}). The answer is to spread out.
 */
final class PrismChoirSong {
    static final int HYMN_EVERY = 140, HYMN_TELL = 50, DUET_TELL = 45, HOLD = 30;
    static final int SOLO_TELL = 50, SOLO_HOLD = 40, SOLO_EVERY = 120;
    static final int FACET_TELL = 30, FACET_EVERY_P2 = 240, FACET_MARKS = 3;
    static final int CHORD_TELL = 20, CHORD_RADIUS = 6;
    static final int UNVOICED = 80, DUET_BOTH = 100, DUET_ONE = 50;
    static final int FLY_UP = 3, FLY_TICKS = 20, FOCUS_UP = 6, FOCUS_TICKS = 60, FOCUS_TELL = 40;
    static final float HYMN = 0.30F, SOLO = 0.25F, SOLO_FIRST = 0.05F, FACET = 0.12F, CHORD = 0.10F, FOCUS = 0.20F;
    /** Hollow: how near its mirror a player waits to have camped a hymn, and how many camped returns it learns from. */
    static final double CAMP = 3.0;
    static final int CAMPED_RETURNS = 3;

    private final PrismChoirEntity choir;
    private final PrismBelfry belfry;
    private final ChoirBeams beams;
    private final RandomSource random;
    private final int[] cracks = new int[PrismChoirRig.BELL_COUNT];
    /** Each Duet's returns so far, by group, and how many halves are still out. */
    private final Map<Integer, int[]> duets = new HashMap<>();
    private final Map<UUID, Integer> high = new HashMap<>();
    private final Map<UUID, Long> lastSolo = new HashMap<>();
    private final List<Vec3> marks = new ArrayList<>();
    private int hymnIn = 60, facetIn = 130, soloIn = SOLO_EVERY, facetTell, chordTell, unvoicedLeft;
    private int focusTell;
    /** Ticks to the next echo bell (phase 2). */
    static final int BELL_EVERY = 200;
    private int bellIn = BELL_EVERY;
    private @Nullable Player focused;
    private boolean firstHymn = true, firstSolo = true;
    /** Hollow: hymns returned by a player who was waiting at the mirror. */
    private int campedReturns;
    private final PrismChoirOctave octave;

    PrismChoirSong(PrismChoirEntity choir, PrismBelfry belfry, ChoirBeams beams) {
        this.choir = choir;
        this.belfry = belfry;
        this.beams = beams;
        this.random = choir.getRandom();
        this.octave = new PrismChoirOctave(choir, belfry, beams, cracks);
    }

    PrismChoirOctave octave() {
        return octave;
    }

    boolean silenced(int bell) {
        return cracks[bell] >= 2 || choir.bellGone(bell);
    }

    int silencedCount() {
        int n = 0;
        for (int b = 0; b < PrismChoirRig.BELL_COUNT; b++) if (silenced(b)) n++;
        return n;
    }

    /** One server tick of phases 1 and 2 (the Octave's own when it runs). */
    void tick(ServerLevel level, List<Player> fighters) {
        if (octave.running()) {
            octave.tick(level);
            beams.tick(level, b -> octave.ended(level, b));
            return;
        }
        beams.tick(level, b -> ended(level, b));
        fliers(level, fighters);
        tickFacets(level, fighters);
        tickChord(level, fighters);
        echoBells(level, fighters);
        if (choir.windingUp() || choir.unvoiced() || chordTell > 0) return;
        if (--hymnIn <= 0 && !beams.any()) {
            hymnIn = HYMN_EVERY;
            if (choir.phase() >= 2) duet(level, fighters);
            else hymn(level, fighters);
        }
        if (facetTell == 0 && --facetIn <= 0) {
            facetIn = choir.phase() >= 2 ? FACET_EVERY_P2 : HYMN_EVERY;
            facets(level, fighters);
        }
        if (choir.phase() >= 2 && --soloIn <= 0) {
            soloIn = SOLO_EVERY;
            Player p = fighters.stream().min(Comparator.comparingLong(f -> lastSolo.getOrDefault(f.getUUID(), 0L)))
                    .orElse(null);
            if (p != null) solo(level, p);
        }
    }

    // ---- the bronze rhyme: echo bells (#3199) ----

    /** Phase 2 only: one echo bell every {@link #BELL_EVERY} ticks, up to the cap for this many fighters, each to a
     * mirror no beam is on and no bell is bound for. */
    private void echoBells(ServerLevel level, List<Player> fighters) {
        if (choir.phase() != 2 || fighters.isEmpty() || --bellIn > 0) return;
        bellIn = BELL_EVERY;
        List<EchoBellEntity> out = EchoBellEntity.near(level, choir.position(), PrismChoirEntity.FIGHT + 8.0);
        if (out.size() >= bellCap(fighters.size())) return;
        List<BlockPos> free = belfry.mirrors().stream().filter(m -> !beams.onMirror(m)
                && out.stream().noneMatch(b -> m.equals(b.mirror()))).toList();
        if (free.isEmpty()) return;
        BlockPos mirror = free.get(random.nextInt(free.size()));
        Vec3 dome = choir.position().add((random.nextDouble() - 0.5) * 6.0, 7.0, (random.nextDouble() - 0.5) * 6.0);
        EchoBellEntity.fall(level, dome, mirror);
    }

    /** The plan's cap: 1 for one player, 3 for four, 5 for eight. */
    static int bellCap(int fighters) {
        return fighters >= 7 ? 5 : fighters >= 3 ? 3 : 1;
    }

    // ---- the beams ----

    /** A free bell that isn't silenced, nearest the bearing to {@code at}. */
    private int bellToward(Vec3 at) {
        int want = Math.round(ChoirMirrorBlock.bearingOf(at.subtract(choir.position())) / 2.0F) & 7;
        for (int d = 0; d < 8; d++) {
            for (int s : new int[]{want + d, want - d}) {
                int b = s & 7;
                if (!silenced(b) && !beams.singing(b)) return b;
            }
        }
        return -1;
    }

    private void hymn(ServerLevel level, List<Player> fighters) {
        BlockPos mirror = pickMirror(belfry.inner(), fighters, firstHymn);
        if (mirror == null) return;
        int bell = bellToward(belfry.pane(mirror));
        if (bell < 0) return;
        firstHymn = false;
        belfry.knock(level, mirror, 1 + random.nextInt(2));
        ChoirBeams.Beam beam = new ChoirBeams.Beam(ChoirBeams.Kind.HYMN, bell, PrismBelfry.TINTS[bell], mirror, null, HYMN,
                HYMN_TELL, HOLD, 0, belfry.pane(mirror));
        beam.camped = camped(mirror, fighters);
        beams.start(beam);
    }

    /** Phase 2: two bells at once, one at an inner mirror and one at the rim mirror across the floor. */
    private void duet(ServerLevel level, List<Player> fighters) {
        BlockPos a = pickMirror(belfry.inner(), fighters, false);
        BlockPos b = a == null ? null : belfry.rimAcross(a);
        if (a == null || b == null || PrismBelfry.fogged(level, b)) { // a fogged rim pane returns nothing: one hymn
            hymn(level, fighters);
            return;
        }
        int group = beams.newGroup();
        int started = 0;
        for (BlockPos m : new BlockPos[]{a, b}) {
            int bell = bellToward(belfry.pane(m));
            if (bell < 0) continue;
            belfry.knock(level, m, 2);
            ChoirBeams.Beam half = new ChoirBeams.Beam(ChoirBeams.Kind.HYMN, bell, PrismBelfry.TINTS[bell], m, null, HYMN,
                    DUET_TELL, HOLD, group, belfry.pane(m));
            half.camped = camped(m, fighters);
            beams.start(half);
            started++;
        }
        if (started > 0) duets.put(group, new int[]{0, started});
    }

    /** A Solo: a thread from the bell facing {@code p}, then a beam that follows them 2° a tick. */
    void solo(ServerLevel level, Player p) {
        int bell = bellToward(p.position());
        if (bell < 0) return;
        lastSolo.put(p.getUUID(), level.getGameTime());
        float share = firstSolo ? SOLO_FIRST : SOLO;
        firstSolo = false;
        beams.start(new ChoirBeams.Beam(ChoirBeams.Kind.SOLO, bell, PrismBelfry.TINTS[bell], null, p, share, SOLO_TELL,
                SOLO_HOLD, 0, p.position()));
    }

    /** A mirror no beam is on, which a hymn may sing at: the one farthest from everyone for the first hymn (its path
     * runs into the wall before it costs anyone), else any. */
    private @Nullable BlockPos pickMirror(List<BlockPos> from, List<Player> fighters, boolean safest) {
        List<BlockPos> free = from.stream().filter(m -> !beams.onMirror(m)
                && !(choir.level() instanceof ServerLevel sl && PrismBelfry.fogged(sl, m))).toList();
        if (free.isEmpty()) return null;
        if (singsFar() && !fighters.isEmpty()) { // Hollow has learned: the mirror nobody is near
            return free.get(farthest(free.stream().map(Vec3::atCenterOf).toList(),
                    fighters.stream().map(Player::position).toList()));
        }
        if (!safest || fighters.isEmpty()) return free.get(random.nextInt(free.size()));
        return free.stream().max(Comparator.comparingDouble(m -> fighters.stream()
                .mapToDouble(f -> f.distanceToSqr(Vec3.atCenterOf(m))).min().orElse(0.0))).orElse(null);
    }

    // ---- Hollow: it sings to the mirror nobody is near (#3454) ----

    /** Whether a player waits within {@link #CAMP} blocks of {@code mirror} now (a tell is beginning there). */
    private boolean camped(BlockPos mirror, List<Player> fighters) {
        Vec3 at = Vec3.atCenterOf(mirror);
        return fighters.stream().anyMatch(p -> flat(p.position(), at) <= CAMP * CAMP);
    }

    private static double flat(Vec3 a, Vec3 b) {
        double dx = a.x - b.x, dz = a.z - b.z;
        return dx * dx + dz * dz;
    }

    /** Whether it has learned to sing far: a Hollow world, and {@link #CAMPED_RETURNS} camped hymns returned. */
    boolean singsFar() {
        return learned(campedReturns) && choir.level().getServer() != null
                && com.cybersicilian.exile_frontier.boss.Resonance.hollow(choir.level().getServer());
    }

    static boolean learned(int campedReturns) {
        return campedReturns >= CAMPED_RETURNS;
    }

    /** For tests and the Octave: the camped returns so far. */
    int campedReturns() {
        return campedReturns;
    }

    /**
     * The index in {@code mirrors} of the one farthest from its nearest player (flat distance). Ties go clockwise:
     * the list is in bearing order, so the first of equals is kept.
     */
    static int farthest(List<Vec3> mirrors, List<Vec3> players) {
        int best = 0;
        double bestGap = -1.0;
        for (int i = 0; i < mirrors.size(); i++) {
            Vec3 m = mirrors.get(i);
            double gap = players.stream().mapToDouble(p -> flat(p, m)).min().orElse(Double.MAX_VALUE);
            if (gap > bestGap + 1.0E-6) {
                bestGap = gap;
                best = i;
            }
        }
        return best;
    }

    /**
     * Hollow's Octave scramble: how many steps off home each of {@code mirrors} is knocked, 3 for the third farthest
     * from any player, 2 for the middle third and 1 for the nearest, so the long turns are the long walks.
     */
    static int[] octaveSteps(List<Vec3> mirrors, List<Vec3> players) {
        Integer[] order = new Integer[mirrors.size()];
        double[] gap = new double[mirrors.size()];
        for (int i = 0; i < order.length; i++) {
            order[i] = i;
            Vec3 m = mirrors.get(i);
            gap[i] = players.stream().mapToDouble(p -> flat(p, m)).min().orElse(Double.MAX_VALUE);
        }
        java.util.Arrays.sort(order, (a, b) -> gap[a] != gap[b] ? Double.compare(gap[b], gap[a]) : Integer.compare(a, b));
        int[] steps = new int[order.length];
        for (int rank = 0; rank < order.length; rank++) {
            steps[order[rank]] = rank * 3 < order.length ? 3 : rank * 3 < order.length * 2 ? 2 : 1;
        }
        return steps;
    }

    /** A hymn, Duet half or Solo ended: returned, it cracks its bell (a second crack silences it) and unvoices. */
    private void ended(ServerLevel level, ChoirBeams.Beam beam) {
        if (beam.returned && beam.camped) campedReturns++;
        if (beam.group != 0) {
            int[] d = duets.get(beam.group);
            if (d == null) return;
            if (beam.returned) {
                d[0]++;
                crack(beam.bell);
            }
            if (--d[1] > 0) return;
            duets.remove(beam.group);
            if (d[0] > 0) unvoice(d[0] >= 2 ? DUET_BOTH : DUET_ONE);
            return;
        }
        if (!beam.returned || beam.bell < 0) return;
        crack(beam.bell);
        unvoice(UNVOICED);
    }

    private void crack(int bell) {
        cracks[bell]++;
        choir.crack(bell, cracks[bell] >= 2);
    }

    private void unvoice(int ticks) {
        unvoicedLeft = ticks;
        choir.unvoice(true);
    }

    // ---- the Rising Chord ----

    private void tickChord(ServerLevel level, List<Player> fighters) {
        if (unvoicedLeft > 0 && --unvoicedLeft == 0) {
            chordTell = CHORD_TELL;
            choir.unvoice(false); // the bells snap upright together: the Rising Chord's tell
            BossSound.play(level, choir.position(), PrismChoirRig.S_CHORD, 4.0F, 0.7F);
            return;
        }
        if (chordTell <= 0 || --chordTell > 0) return;
        Vec3 c = belfry.centre();
        for (int i = 0; i < 32; i++) {
            double a = i * Math.PI / 16.0;
            level.sendParticles(PrismChoirRig.fx(PrismChoirRig.P_RING), c.x + Math.cos(a) * CHORD_RADIUS, c.y + 0.2,
                    c.z + Math.sin(a) * CHORD_RADIUS, 1, 0, 0, 0, 0);
        }
        for (Player p : fighters) {
            Vec3 off = new Vec3(p.getX() - c.x, 0.0, p.getZ() - c.z);
            if (off.length() > CHORD_RADIUS) continue;
            if (beams.strike(level, p, CHORD, "prism_choir_chord", 20)) {
                Vec3 push = off.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : off.normalize();
                p.push(push.x * 1.2, 0.35, push.z * 1.2); // about 3 blocks out
                p.hurtMarked = true;
            }
        }
        BossImpact.shake(level, c, 16.0, 0.3F, 8);
    }

    // ---- the Facet Fall ----

    private void facets(ServerLevel level, List<Player> fighters) {
        marks.clear();
        for (Player p : fighters) {
            for (int i = 0; i < FACET_MARKS; i++) {
                marks.add(new Vec3(Math.floor(p.getX() + random.nextInt(7) - 3), belfry.mirrorY(),
                        Math.floor(p.getZ() + random.nextInt(7) - 3)));
            }
        }
        if (marks.isEmpty()) return;
        facetTell = FACET_TELL;
        BossSound.play(level, choir.position(), PrismChoirRig.S_HYMN, 2.0F, 1.9F);
    }

    private void tickFacets(ServerLevel level, List<Player> fighters) {
        if (facetTell <= 0) return;
        if (facetTell % 3 == 0) {
            for (Vec3 m : marks) { // a 2×2 column of light from the dome onto each mark
                level.sendParticles(PrismChoirRig.fx(PrismChoirRig.P_MOTE), m.x + 1.0, m.y + 0.1, m.z + 1.0, 4,
                        0.5, 0.0, 0.5, 0.0);
                level.sendParticles(PrismChoirRig.fx(PrismChoirRig.P_GLINT), m.x + 1.0, m.y + 6.0, m.z + 1.0, 2,
                        0.4, 3.0, 0.4, 0.0);
            }
        }
        if (--facetTell > 0) return;
        for (Vec3 m : marks) {
            for (Player p : fighters) {
                if (p.getX() >= m.x && p.getX() < m.x + 2.0 && p.getZ() >= m.z && p.getZ() < m.z + 2.0
                        && p.getY() < m.y + 3.0) {
                    beams.strike(level, p, FACET, "prism_choir_facet", ChoirBeams.GRACE);
                }
            }
            level.sendParticles(PrismChoirRig.fx(PrismChoirRig.P_SHARD), m.x + 1.0, m.y + 0.5, m.z + 1.0, 12, 0.5, 0.3,
                    0.5, 0.1);
            belfry.shard(level, BlockPos.containing(m.x + random.nextInt(2), m.y, m.z + random.nextInt(2)));
        }
        marks.clear();
    }

    // ---- fliers: the Skyward Solo and the Dome Focus ----

    private void fliers(ServerLevel level, List<Player> fighters) {
        int floor = belfry.mirrorY();
        for (Player p : fighters) {
            double up = p.getY() - floor;
            int t = up > FLY_UP ? high.merge(p.getUUID(), 1, Integer::sum) : 0;
            if (t == 0) high.remove(p.getUUID());
            if (t == FLY_TICKS && !beams.any()) solo(level, p);
            if (up > FOCUS_UP && t >= FOCUS_TICKS && focused == null) {
                focused = p;
                focusTell = FOCUS_TELL;
            }
        }
        if (focused == null) return;
        if (!focused.isAlive() || focused.isSpectator()) {
            focused = null;
            return;
        }
        if (focusTell % 4 == 0) {
            level.sendParticles(PrismChoirRig.fx(PrismChoirRig.P_SPARK), focused.getX(), focused.getY() + 1.0,
                    focused.getZ(), 6, 0.3, 0.5, 0.3, 0.0);
            BossSound.play(level, focused.position(), PrismChoirRig.S_HYMN, 1.5F, 1.0F + (FOCUS_TELL - focusTell) / 40.0F);
        }
        if (--focusTell > 0) return;
        if (focused.getY() - floor > FOCUS_UP) { // still up there: the column of light
            beams.strike(level, focused, FOCUS, "prism_choir_focus", ChoirBeams.GRACE);
            focused.push(0.0, -1.2, 0.0);
            focused.hurtMarked = true;
            level.sendParticles(PrismChoirRig.fx(PrismChoirRig.P_MOTE), focused.getX(), focused.getY() + 3.0,
                    focused.getZ(), 40, 0.4, 3.0, 0.4, 0.05);
        }
        high.remove(focused.getUUID());
        focused = null;
    }

    void save(CompoundTag tag) {
        tag.putIntArray("Cracks", cracks);
        tag.putBoolean("FirstHymn", firstHymn);
        tag.putBoolean("FirstSolo", firstSolo);
        tag.putInt("CampedReturns", campedReturns);
        octave.save(tag);
    }

    void load(CompoundTag tag) {
        int[] c = tag.getIntArray("Cracks");
        System.arraycopy(c, 0, cracks, 0, Math.min(c.length, cracks.length));
        firstHymn = !tag.contains("FirstHymn") || tag.getBoolean("FirstHymn");
        firstSolo = !tag.contains("FirstSolo") || tag.getBoolean("FirstSolo");
        campedReturns = tag.getInt("CampedReturns");
        octave.load(tag);
    }
}
