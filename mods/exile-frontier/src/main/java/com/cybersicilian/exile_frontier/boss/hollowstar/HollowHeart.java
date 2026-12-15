package com.cybersicilian.exile_frontier.boss.hollowstar;

import com.cybersicilian.exile_frontier.boss.FightBlocks;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.boss.hollowstar.HollowStarRig.Force;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Phase 3, the Opened Star (docs/bosses/20-hollow-star.md, "Phase 3" and "The memorable moment", #3102): the petals
 * the faces became, laid as blocks in a cross (the centre square, the front petal toward the Landing, the sides and
 * the back); the Opening's slam on anyone left under the front face; the Quartering (the heart turns to a petal in
 * key order and that force casts all at once), the Twin Lance, the Heart Pulse after each spill, and the Unmaking Edge
 * that eats the side and back petals a row at a time from the tip. The front petal, the way home, never crumbles.
 *
 * <p>The petals are Nullium, their seams lit ({@code HollowRegistry}). The Quartering goes round the petals in the
 * order the keys were taken, and the heart turns to where that force's face came to rest; its seams blaze through the
 * gaze. In Dissonant's Starless two petals cast, the second 40 ticks after the first. At its death the petals crumble
 * from their edges inward ({@link #crumble}).
 */
final class HollowHeart {
    static final int HALF = 12, PETAL = 24, QUARTER = 300, QUARTER_LAST = 200, TWIN = 240, EDGE = 300, EDGE_FLASH = 40,
            EDGE_ROWS = 16, PULSE_REACH = 8;
    static final float SLAM = 0.50F, PULSE = 0.10F;
    static final int GAZE = 40, SECOND_PETAL = 40;

    private final HollowStarEntity star;
    private final FightBlocks.Laid petals = new FightBlocks.Laid((level, pos, early) -> {
        BlockState s = level.getBlockState(pos);
        // Nullium; and the blackstone that stood in for it in saves from before the block (#3102).
        if (s.is(HollowRegistry.NULLIUM.get()) || s.is(HollowRegistry.NULLIUM_SEAM.get())
                || s.is(Blocks.POLISHED_BLACKSTONE) || s.is(Blocks.GILDED_BLACKSTONE)) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
    });
    private int quarterIn = 120, twinIn = TWIN, edgeIn = EDGE, edgeFlash, rows, gaze, secondIn, blaze, blazeAt;

    HollowHeart(HollowStarEntity star) {
        this.star = star;
    }

    /** A point on the cross: {@code fwd} blocks toward the Landing and {@code side} across, from the Star's centre. */
    private BlockPos at(int fwd, int side, int y) {
        Vec3 f = star.toLanding(), s = new Vec3(-f.z, 0, f.x), c = star.centre();
        return BlockPos.containing(c.x + f.x * fwd + s.x * side, y, c.z + f.z * fwd + s.z * side);
    }

    /** The Opening's slam at its tick 140: 50% and a knockdown to anyone under the front face's footprint. */
    void slam(ServerLevel level, List<Player> players) {
        for (Player p : players) {
            Vec3 off = p.position().subtract(star.centre());
            Vec3 f = star.toLanding();
            double fwd = off.x * f.x + off.z * f.z, side = off.x * -f.z + off.z * f.x;
            if (fwd >= HALF && fwd <= HALF + PETAL && Math.abs(side) <= HALF) {
                star.strikes().knock(level, p, SLAM, "slam", star.awakeFace(), 6.0);
            }
        }
    }

    /** At the Opening's tick 160 the faces are the floor: the cross is laid (two blocks deep, seams every six). */
    void lay(ServerLevel level) {
        int y0 = star.fieldY() + 2;
        int[][] squares = {{0, 0}, {PETAL, 0}, {-PETAL, 0}, {0, PETAL}, {0, -PETAL}};
        for (int[] sq : squares) {
            for (int f = -HALF; f < HALF; f++) {
                for (int s = -HALF; s < HALF; s++) {
                    boolean seam = Math.floorMod(f, 6) == 0 || Math.floorMod(s, 6) == 0;
                    for (int y = y0; y <= y0 + 1; y++) {
                        BlockPos p = at(sq[0] + f, sq[1] + s, y);
                        if (level.getBlockState(p).canBeReplaced()) {
                            petals.place(level, p, (seam && y == y0 + 1 ? HollowRegistry.NULLIUM_SEAM : HollowRegistry.NULLIUM)
                                    .get().defaultBlockState(), Long.MAX_VALUE);
                        }
                    }
                }
            }
        }
    }

    void tick(ServerLevel level, List<Player> players) {
        petals.tick(level);
        if (star.open() < 2 || players.isEmpty()) return;
        edge(level);
        if (blaze > 0 && blaze-- % 4 == 0) blaze(level, blazeAt);
        if (star.windingUp()) return;
        if (--twinIn <= 0) {
            twinIn = TWIN;
            for (Player p : star.hoard().hunted(level, players, star.heart(), 2)) {
                star.casts().start(new HollowForces.Lance(star, star.heart(), p));
            }
        }
        if (secondIn > 0 && --secondIn == 0) quarter(level, players); // Starless: the next petal, 40 ticks on
        if (--quarterIn <= 0) {
            quarterIn = star.hoard().lastOut() ? QUARTER_LAST : QUARTER;
            quarter(level, players);
            if (star.phase() >= 4 && Resonance.dissonant(level.getServer())) secondIn = SECOND_PETAL;
        }
    }

    /**
     * The Quartering: the heart turns to the next petal in key order and that force casts all at once. The petal is
     * where that force's face fell: as many quarters round from the front as its seat was from the awake one.
     */
    private void quarter(ServerLevel level, List<Player> players) {
        Force f = star.forceAt(gaze);
        int petal = Math.floorMod(gaze - star.facing(), 4);
        level.broadcastEntityEvent(star, (byte) (HollowStarRig.GAZE_EVENT + petal));
        gaze = (gaze + 1) % 4;
        blaze = GAZE;
        blazeAt = petal;
        Vec3 heart = star.heart();
        HollowCasts casts = star.casts();
        BossSound.play(level, heart, HollowStarRig.S_TURN, 5.0F, 1.2F);
        switch (f) {
            case MOTION -> {
                casts.start(new HollowForces.Inhale(star, heart));
                for (int side : new int[]{-4, 4}) {
                    Vec3 s = new Vec3(-star.toLanding().z, 0, star.toLanding().x).scale(side);
                    casts.start(new HollowForces.Flywheel(star, heart.add(s), star.ring().add(s)));
                }
            }
            case HEAT -> casts.start(new HollowForces.Glassfall(star, heart));
            case CURRENT -> {
                casts.start(new HollowForces.ArcChain(star, heart));
                casts.start(casts.second(level, Force.CURRENT, heart, players));
            }
            case LIGHT -> {
                casts.start(new HollowForces.Glare(star, heart));
                // Lens Burn on two players, starting only after the dazzle ends.
                for (Player p : HollowForces.farthest(players, heart, 2)) casts.start(new Delayed(star, heart, p, 100));
            }
        }
    }

    /** A Lens Burn that waits {@code wait} ticks before its own tell (the Quartering of Light, after the Glare). */
    private static final class Delayed extends HollowForces.Cast {
        private final Player target;
        private HollowForces.LensBurn burn;

        Delayed(HollowStarEntity star, Vec3 origin, Player target, int wait) {
            super(star, origin, wait, 0);
            this.target = target;
        }

        @Override
        boolean tick(ServerLevel level, List<Player> players) {
            if (burn != null) return burn.tick(level, players);
            if (++age >= tell) burn = new HollowForces.LensBurn(star, origin, target);
            return false;
        }

        @Override
        void told(ServerLevel level, List<Player> players, int t) {
        }

        @Override
        void fired(ServerLevel level, List<Player> players, int t) {
        }
    }

    /** The gazed petal's seams blaze: sparks along its seam lines (every sixth row and column). */
    private void blaze(ServerLevel level, int petal) {
        int y = star.fieldY() + 4;
        // Petal 0 lies toward the Landing; each next one a quarter round, the way the seats go.
        int[][] middles = {{PETAL, 0}, {0, PETAL}, {-PETAL, 0}, {0, -PETAL}};
        int[] mid = middles[petal];
        for (int k = -HALF; k < HALF; k += 2) {
            for (int line = -HALF; line < HALF; line += 6) {
                BlockPos a = at(mid[0] + k, mid[1] + line, y), b = at(mid[0] + line, mid[1] + k, y);
                level.sendParticles(HollowStarRig.fx(HollowStarRig.P_SPARK), a.getX() + 0.5, y + 0.2, a.getZ() + 0.5, 1, 0, 0, 0, 0);
                level.sendParticles(HollowStarRig.fx(HollowStarRig.P_SPARK), b.getX() + 0.5, y + 0.2, b.getZ() + 0.5, 1, 0, 0, 0, 0);
            }
        }
    }

    /** Its death: the petals crumble to Nullium dust from their edges inward, {@code share} of the way to the heart. */
    void crumble(ServerLevel level, double share) {
        Vec3 c = star.centre();
        double keep = (1.0 - share) * (HALF + PETAL);
        for (BlockPos p : List.copyOf(petals.positions())) {
            if (Math.max(Math.abs(p.getX() + 0.5 - c.x), Math.abs(p.getZ() + 0.5 - c.z)) < keep) continue;
            petals.undo(level, p);
            if (Math.floorMod(p.getX() * 7 + p.getZ() * 13, 9) == 0) {
                level.sendParticles(HollowStarRig.fx(HollowStarRig.P_SHARD), p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 1, 0.3, 0.2, 0.3, 0.02);
            }
        }
    }

    /** The Heart Pulse, after every spill: anyone within 8 of the heart is pushed out 6, for 10%. */
    void pulse(ServerLevel level, List<Player> players) {
        Vec3 h = star.heart();
        BossSound.play(level, h, HollowStarRig.S_HEART_PULSE, 5.0F, 1.0F);
        for (Player p : players) {
            if (p.position().distanceTo(h) <= PULSE_REACH) star.strikes().knock(level, p, PULSE, "pulse", h, 6.0);
        }
    }

    /** The Unmaking Edge: each tip row of the side and back petals flashes 40 ticks, then crumbles. */
    private void edge(ServerLevel level) {
        if (rows >= EDGE_ROWS) return;
        if (edgeFlash > 0) {
            if (--edgeFlash % 4 == 0) for (BlockPos p : edgeRow()) {
                level.sendParticles(HollowStarRig.fx(HollowStarRig.P_SPARK), p.getX() + 0.5, p.getY() + 1.1, p.getZ() + 0.5, 1, 0, 0, 0, 0);
            }
            if (edgeFlash == 0) {
                for (BlockPos p : edgeRow()) petals.undo(level, p);
                rows++;
            }
            return;
        }
        if (--edgeIn <= 0) {
            edgeIn = EDGE;
            edgeFlash = EDGE_FLASH;
        }
    }

    /** The tip row of the side and back petals now (both layers). */
    private List<BlockPos> edgeRow() {
        List<BlockPos> out = new ArrayList<>();
        int tip = HALF + PETAL - 1 - rows, y0 = star.fieldY() + 2;
        for (int k = -HALF; k < HALF; k++) {
            for (int y = y0; y <= y0 + 1; y++) {
                out.add(at(-tip, k, y));  // the back petal
                out.add(at(k, tip, y));   // one side
                out.add(at(k, -tip, y));  // the other
            }
        }
        return out;
    }

    /** The fight ends or reseals: the petals go. */
    void lower(ServerLevel level) {
        petals.undoAll(level);
        rows = 0;
        gaze = 0;
        secondIn = blaze = 0;
    }

    void save(net.minecraft.nbt.CompoundTag tag) {
        petals.save(tag, "Petals");
        tag.putInt("EdgeRows", rows);
        tag.putInt("Gaze", gaze);
    }

    void load(net.minecraft.nbt.CompoundTag tag) {
        petals.load(tag, "Petals");
        rows = tag.getInt("EdgeRows");
        gaze = tag.getInt("Gaze");
    }
}
