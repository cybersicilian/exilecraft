package com.cybersicilian.exile_frontier.boss.wyrm;

import com.cybersicilian.exile_frontier.boss.FightBlocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Crucible's working parts (docs/bosses/17-crucible-wyrm.md § Summon and arena, § Phase 2; #3145), kept by the Wyrm
 * about its basin's centre and laid when the fight begins, so they stand in the built basin and on any floor it is
 * called onto. Everything it lays goes when the fight ends ({@link FightBlocks.Laid}).
 * <ul>
 *   <li><b>Forge decks</b>: four 9 × 9 decks at radius {@link #DECK_R}, west, north-west, north-east and east of the
 *   centre, a block above the glass, each round a cold forge (3 × 3, cover). Its lap passes a block and a half off
 *   their inner edges.</li>
 *   <li><b>Bells and sinking</b>: in phase two the north-west deck's anchor bell starts {@link #NW_AT} ticks in and the
 *   east deck's {@link #E_AT} ticks in; from phase three the other two ring together. A bell rings {@link #BELL} ticks
 *   (its chains snapping at 100 and 200), then the glass takes the deck from its edges in, one ring every
 *   {@link #RING_EVERY} ticks. The Wyrm never breaches at, coils on or dives beside a deck whose bell is ringing.</li>
 *   <li><b>Shell rafts</b>: from phase two each shattered bead throws its shell down beside the body as a 3 × 3 raft
 *   of set glass that holds {@link #RAFT_TICKS} ticks. At phase three every raft drifts ashore and stands up on the
 *   Strand as a slab, cover from the Kiln Breath.</li>
 *   <li><b>The Strand</b>: the south crescent from radius {@link #STRAND_FROM} out, never sunk.</li>
 *   <li><b>Footing</b> ({@link #footing}): where the catch sets a shrugged rider down: the nearest standing deck whose
 *   bell is not ringing, raft, or stretch of the Strand. Never the glass.</li>
 * </ul>
 * Bearings run clockwise from north, as the plan's table has them.
 */
final class WyrmBasin {
    static final double DECK_R = 20.0, STRAND_FROM = 24.0, STRAND_AT = 27.0, STRAND_HALF = Math.toRadians(60.0);
    static final int DECKS = 4, HALF = 4, BELL = 200, RING_EVERY = 60, RINGS = HALF + 1, RAFT_TICKS = 900, NW_AT = 600,
            E_AT = 1800;
    static final int WEST = 0, NORTH_WEST = 1, NORTH_EAST = 2, EAST = 3;
    private static final double[] BEARINGS = {270.0, 315.0, 45.0, 90.0};
    private static final long FOR_THE_FIGHT = Long.MAX_VALUE;

    /** A raft of set glass: its middle, and the game time it goes. */
    private record Raft(BlockPos at, long until) {}

    private final FightBlocks.Laid laid = new FightBlocks.Laid((level, pos, early) -> {
        BlockState now = level.getBlockState(pos);
        if (now.is(Blocks.SMOOTH_BASALT) || now.is(Blocks.POLISHED_BASALT) || now.is(Blocks.BROWN_STAINED_GLASS)) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        }
    });
    private final List<Raft> rafts = new ArrayList<>();
    /** Each deck's bell: ticks rung (-1, silent); and how many rings of it the glass has taken. */
    private final int[] bell = {-1, -1, -1, -1}, awash = new int[DECKS];
    private boolean raised;
    private int boiling;

    // ---- geometry ----

    /** The unit vector at {@code degrees} clockwise from north. */
    static Vec3 along(double degrees) {
        double b = Math.toRadians(degrees);
        return new Vec3(Math.sin(b), 0.0, -Math.cos(b));
    }

    /** Deck {@code i}'s middle, on its top. */
    static Vec3 deck(Vec3 centre, int i) {
        return centre.add(along(BEARINGS[i]).scale(DECK_R)).add(0.0, 1.0, 0.0);
    }

    /** Whether {@code at} is on deck {@code i}'s plan, and how many cells in from its edge (-1 off it; 4 its middle). */
    static int ringOf(Vec3 centre, int i, Vec3 at) {
        Vec3 d = deck(centre, i);
        int cheb = Math.max(Math.abs(Mth.floor(at.x) - Mth.floor(d.x)), Math.abs(Mth.floor(at.z) - Mth.floor(d.z)));
        return cheb > HALF ? -1 : HALF - cheb;
    }

    /** Whether {@code at} is on the Strand: the south crescent, from {@link #STRAND_FROM} out. */
    static boolean onStrand(Vec3 centre, Vec3 at) {
        double dx = at.x - centre.x, dz = at.z - centre.z;
        return Math.sqrt(dx * dx + dz * dz) >= STRAND_FROM && Math.abs(Math.atan2(dx, dz)) <= STRAND_HALF;
    }

    /** The spot on the Strand nearest {@code at}'s bearing. */
    static Vec3 strand(Vec3 centre, Vec3 at) {
        double off = Mth.clamp(Math.atan2(at.x - centre.x, at.z - centre.z), -STRAND_HALF * 0.8, STRAND_HALF * 0.8);
        return centre.add(Math.sin(off) * STRAND_AT, 0.0, Math.cos(off) * STRAND_AT);
    }

    // ---- state ----

    boolean raised() {
        return raised;
    }

    /** Standing and quiet: fit to breach at, coil on, dive beside and be caught onto. */
    boolean sound(int deck) {
        return raised && bell[deck] < 0 && awash[deck] == 0;
    }

    boolean ringing(int deck) {
        return bell[deck] >= 0 && awash[deck] < RINGS;
    }

    boolean sunk(int deck) {
        return awash[deck] >= RINGS;
    }

    /** Whether {@code at} is within {@code reach} of a deck whose bell is ringing (or that is going under). */
    boolean nearRinging(Vec3 centre, Vec3 at, double reach) {
        for (int i = 0; i < DECKS; i++) {
            if (ringing(i) && horizontal(deck(centre, i), at) <= reach) return true;
        }
        return false;
    }

    /** The sound deck nearest {@code at}, or -1. */
    int nearestDeck(Vec3 centre, Vec3 at) {
        int best = -1;
        double bestD = Double.MAX_VALUE;
        for (int i = 0; i < DECKS; i++) {
            double d = horizontal(deck(centre, i), at);
            if (sound(i) && d < bestD) {
                bestD = d;
                best = i;
            }
        }
        return best;
    }

    /**
     * Where the catch sets down someone thrown from {@code from}: the nearest sound deck, raft or stretch of the
     * Strand. Never the glass, never a deck whose bell is ringing.
     */
    Vec3 footing(Vec3 centre, Vec3 from, long now) {
        Vec3 best = strand(centre, from);
        double bestD = horizontal(best, from);
        for (int i = 0; i < DECKS; i++) {
            if (!sound(i)) continue;
            Vec3 mid = deck(centre, i), off = from.subtract(mid).multiply(1.0, 0.0, 1.0);
            // not the middle, where its forge stands: three cells out of it, on the side they came from
            Vec3 d = mid.add((off.lengthSqr() < 1.0E-4 ? new Vec3(1.0, 0.0, 0.0) : off.normalize()).scale(3.0));
            if (horizontal(d, from) < bestD) {
                bestD = horizontal(d, from);
                best = d;
            }
        }
        for (Raft raft : rafts) {
            if (raft.until() - now < 100) continue; // about to go
            Vec3 r = Vec3.atBottomCenterOf(raft.at().above());
            if (horizontal(r, from) < bestD) {
                bestD = horizontal(r, from);
                best = r;
            }
        }
        return best;
    }

    /** Whether there is footing within {@code reach} of {@code at}: the dive tell starts only alongside some. */
    boolean alongside(Vec3 centre, Vec3 at, double reach, long now) {
        return horizontal(footing(centre, at, now), at) <= reach;
    }

    private static double horizontal(Vec3 a, Vec3 b) {
        return Math.hypot(a.x - b.x, a.z - b.z);
    }

    // ---- laying ----

    /** The fight begins: the four decks stand up out of the glass, each round its forge. */
    void raise(ServerLevel level, Vec3 centre) {
        if (raised) return;
        raised = true;
        for (int i = 0; i < DECKS; i++) {
            BlockPos mid = BlockPos.containing(deck(centre, i)).below();
            for (int dx = -HALF; dx <= HALF; dx++) {
                for (int dz = -HALF; dz <= HALF; dz++) {
                    put(level, mid.offset(dx, 0, dz), Blocks.SMOOTH_BASALT.defaultBlockState(), FOR_THE_FIGHT);
                    if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) {
                        put(level, mid.offset(dx, 1, dz), Blocks.POLISHED_BASALT.defaultBlockState(), FOR_THE_FIGHT);
                    }
                }
            }
        }
    }

    private void put(ServerLevel level, BlockPos pos, BlockState state, long until) {
        if (level.isLoaded(pos) && level.getBlockState(pos).canBeReplaced()) laid.place(level, pos, state, until);
    }

    /** A bead's shell thrown down at {@code at}: a 3 × 3 raft of set glass on the glass, for {@link #RAFT_TICKS}. */
    void raft(ServerLevel level, Vec3 centre, Vec3 at) {
        BlockPos mid = BlockPos.containing(at.x, centre.y, at.z);
        long until = level.getGameTime() + RAFT_TICKS;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) put(level, mid.offset(dx, 0, dz), Blocks.BROWN_STAINED_GLASS.defaultBlockState(), until);
        }
        rafts.add(new Raft(mid, until));
        WyrmRig.sound(level, at, WyrmRig.S_SET, 2.0F, 1.0F);
    }

    /** Phase three: every raft drifts ashore and stands up on the Strand, a slab three wide and two high. */
    void beachRafts(ServerLevel level, Vec3 centre) {
        int n = rafts.size();
        for (int i = 0; i < n; i++) {
            Raft raft = rafts.get(i);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) laid.undo(level, raft.at().offset(dx, 0, dz));
            }
            double off = n == 1 ? 0.0 : -STRAND_HALF * 0.7 + STRAND_HALF * 1.4 * i / (n - 1);
            Vec3 at = centre.add(Math.sin(off) * (STRAND_AT + 1.0), 0.0, Math.cos(off) * (STRAND_AT + 1.0));
            Vec3 across = new Vec3(Math.cos(off), 0.0, -Math.sin(off)); // side on to the sea
            for (int w = -1; w <= 1; w++) {
                for (int up = 0; up < 2; up++) {
                    put(level, BlockPos.containing(at.add(across.scale(w))).above(up),
                            Blocks.BROWN_STAINED_GLASS.defaultBlockState(), FOR_THE_FIGHT);
                }
            }
            WyrmRig.sound(level, at, WyrmRig.S_SET, 2.0F, 0.8F);
        }
        rafts.clear();
    }

    // ---- bells ----

    /** Deck {@code i}'s anchor bell begins to ring. */
    void ring(int deck) {
        if (raised && bell[deck] < 0 && awash[deck] == 0) bell[deck] = 0;
    }

    /** One server tick: laid blocks whose time has come, the phase's bells, and the glass taking what they rang for. */
    void tick(ServerLevel level, Vec3 centre, int phase) {
        laid.tick(level);
        long now = level.getGameTime();
        rafts.removeIf(r -> r.until() <= now);
        if (!raised) return;
        if (phase == 2) {
            boiling++;
            if (boiling == NW_AT) ring(NORTH_WEST);
            if (boiling == E_AT) ring(EAST);
        } else if (phase >= 3) {
            for (int i = 0; i < DECKS; i++) ring(i);
        }
        for (int i = 0; i < DECKS; i++) {
            if (!ringing(i)) continue;
            Vec3 at = deck(centre, i);
            int rung = ++bell[i];
            if (rung <= BELL) {
                if (rung % 20 == 1) WyrmRig.sound(level, at, WyrmRig.S_FORGE_BELL, 4.0F, 1.0F);
                if (rung == BELL / 2 || rung == BELL) WyrmRig.sound(level, at, WyrmRig.S_CHAIN_SNAP, 4.0F, 1.0F);
                continue;
            }
            if (rung % 10 == 0) creep(level, centre, i);
            if ((rung - BELL) % RING_EVERY == 0) take(level, centre, i);
        }
    }

    /** The glass shows on the ring it will take next. */
    private void creep(ServerLevel level, Vec3 centre, int deck) {
        Vec3 at = deck(centre, deck);
        double r = HALF - awash[deck] + 0.5;
        for (int k = 0; k < 16; k++) {
            double a = Math.PI * 2.0 * k / 16;
            level.sendParticles(WyrmRig.fx(WyrmRig.P_EMBER), at.x + Math.cos(a) * r, at.y + 0.1, at.z + Math.sin(a) * r,
                    1, 0.2, 0.0, 0.2, 0.0);
        }
    }

    /** The glass takes deck {@code i}'s outermost ring left, and its forge with the last. */
    private void take(ServerLevel level, Vec3 centre, int deck) {
        int ring = HALF - awash[deck]; // the ring's distance from the middle, in cells
        BlockPos mid = BlockPos.containing(deck(centre, deck)).below();
        for (int dx = -ring; dx <= ring; dx++) {
            for (int dz = -ring; dz <= ring; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
                laid.undo(level, mid.offset(dx, 0, dz));
                laid.undo(level, mid.offset(dx, 1, dz));
            }
        }
        awash[deck]++;
        Vec3 at = deck(centre, deck);
        level.sendParticles(WyrmRig.fx(WyrmRig.P_SPLASH), at.x, at.y, at.z, 30, ring + 0.5, 0.2, ring + 0.5, 0.1);
    }

    /** Everything it laid goes: the fight is over. */
    void clear(ServerLevel level) {
        laid.undoAll(level);
        rafts.clear();
        raised = false;
        boiling = 0;
        for (int i = 0; i < DECKS; i++) {
            bell[i] = -1;
            awash[i] = 0;
        }
    }

    void save(CompoundTag tag) {
        laid.save(tag, "Basin");
        tag.putBoolean("BasinRaised", raised);
        tag.putInt("BasinBoiling", boiling);
        tag.putIntArray("BasinBells", bell);
        tag.putIntArray("BasinAwash", awash);
        long[] at = new long[rafts.size()], until = new long[rafts.size()];
        for (int i = 0; i < at.length; i++) {
            at[i] = rafts.get(i).at().asLong();
            until[i] = rafts.get(i).until();
        }
        tag.putLongArray("BasinRafts", at);
        tag.putLongArray("BasinRaftsUntil", until);
    }

    void load(CompoundTag tag) {
        laid.load(tag, "Basin");
        raised = tag.getBoolean("BasinRaised");
        boiling = tag.getInt("BasinBoiling");
        copy(tag.getIntArray("BasinBells"), bell);
        copy(tag.getIntArray("BasinAwash"), awash);
        rafts.clear();
        long[] at = tag.getLongArray("BasinRafts"), until = tag.getLongArray("BasinRaftsUntil");
        for (int i = 0; i < Math.min(at.length, until.length); i++) rafts.add(new Raft(BlockPos.of(at[i]), until[i]));
    }

    private static void copy(int[] from, int[] to) {
        if (from.length == to.length) System.arraycopy(from, 0, to, 0, to.length);
    }

    /** For tests: a basin as if raised, with deck {@code ringing} (or none, -1) under its bell. */
    static WyrmBasin standing(@Nullable Integer ringing) {
        WyrmBasin basin = new WyrmBasin();
        basin.raised = true;
        if (ringing != null && ringing >= 0) basin.bell[ringing] = 0;
        return basin;
    }
}
