package com.cybersicilian.exile_frontier.ziggurat;

import com.cybersicilian.exile.rules.ziggurat.GlyphPanel;
import com.cybersicilian.exile.rules.ziggurat.ParkourCourse;
import com.cybersicilian.exile.rules.ziggurat.ZigguratPlan;
import com.cybersicilian.exile.rules.ziggurat.ZigguratRun;
import com.cybersicilian.exile.rules.ziggurat.ZigguratTrials;
import com.cybersicilian.exile.rules.ziggurat.ZigguratTrials.Trial;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A floor's trials in the world (docs/ziggurat.md § Trials, {@link ZigguratTrials}): building the glyph panel and the
 * parkour course into a floor's room when the ziggurat is raised, and judging them while the floor is in play. Combat
 * is done when the floor's monsters and wards are gone; parkour when a party member stands on the plate (then the
 * sinking sand sets to stone); the glyphs when every one of them burns.
 */
final class TrialRooms {
    /** Where a layout writes a block, relative to the centre column and the plinth top. */
    interface Cells {
        void put(int dx, int dy, int dz, BlockState state);
    }

    private TrialRooms() {
    }

    static List<Trial> trials(Ziggurat zg, int floor) {
        return ZigguratTrials.of(zg.seed, floor);
    }

    // ---------------------------------------------------------------- building (at raise time, from the seed)

    /** A glyph's cell in the floor's north wall: row 0 the top, columns centred on the wall. */
    static int[] glyphCell(int floor, int row, int col) {
        int n = GlyphPanel.size(floor);
        return new int[] {col - n / 2, ZigguratPlan.floorY(floor) + n - row, -(ZigguratPlan.interiorHalf(floor) + 1)};
    }

    /** The floor kept clear in front of the panel, three deep, so the glyphs can always be reached. */
    static Set<Long> panelFront(int floor) {
        Set<Long> out = new HashSet<>();
        int n = GlyphPanel.size(floor), h = ZigguratPlan.interiorHalf(floor);
        for (int col = 0; col < n; col++) {
            for (int dz = -h; dz <= -h + 2; dz++) {
                out.add(BlockPos.asLong(col - n / 2, 0, dz));
            }
        }
        return out;
    }

    /** The floor's panel, scrambled from its seed, set into the north wall. */
    static void panel(long seed, int floor, Cells out) {
        GlyphPanel p = GlyphPanel.scrambled(seed, floor);
        BlockState tile = ZigguratRegistry.GLYPH_TILE.get().defaultBlockState();
        for (int row = 0; row < p.size(); row++) {
            for (int col = 0; col < p.size(); col++) {
                int[] c = glyphCell(floor, row, col);
                out.put(c[0], c[1], c[2], tile.setValue(TrialBlocks.GlyphTile.LIT, p.lit(row, col)));
            }
        }
    }

    /** The parkour floor: sinking sand everywhere but the kept islands, and the stones to the plate. */
    static void course(long seed, int floor, Set<Long> kept, Cells out) {
        int h = ZigguratPlan.interiorHalf(floor), y = ZigguratPlan.floorY(floor);
        boolean[][] ground = new boolean[2 * h + 1][2 * h + 1];
        for (int dx = -h; dx <= h; dx++) {
            for (int dz = -h; dz <= h; dz++) {
                ground[dx + h][dz + h] = kept.contains(BlockPos.asLong(dx, 0, dz));
                if (!ground[dx + h][dz + h]) {
                    out.put(dx, y, dz, ZigguratRegistry.SINKING_SAND.get().defaultBlockState());
                }
            }
        }
        List<ZigguratPlan.Step> below = ZigguratPlan.stair(floor - 1);
        ZigguratPlan.Step top = below.get(below.size() - 1);
        int lx = Math.clamp(top.dx(), -h, h) + h, lz = Math.clamp(top.dz(), -h, h) + h;
        List<ParkourCourse.Stone> stones = ParkourCourse.plan(ground, lx, lz, seed, floor);
        for (ParkourCourse.Stone s : stones) {
            for (int k = 0; k <= s.height(); k++) {
                out.put(s.x() - h, y + k, s.z() - h, ZigguratShell.CUT);
            }
        }
        if (!stones.isEmpty()) {
            ParkourCourse.Stone goal = stones.get(stones.size() - 1);
            out.put(goal.x() - h, y + 1 + goal.height(), goal.z() - h, ZigguratRegistry.TRIAL_PLATE.get().defaultBlockState());
        }
    }

    // ---------------------------------------------------------------- judging (while the floor is in play)

    /** Marks off what the floor's party has done this pass; true once every trial of the floor is done. */
    static boolean progress(ServerLevel level, Ziggurat zg, int floor, long time) {
        List<Trial> trials = trials(zg, floor);
        if (trials.contains(Trial.COMBAT) && !done(zg, Trial.COMBAT)) {
            zg.wards.removeIf(w -> !ZigguratWards.standing(level, w));
            if (zg.wards.isEmpty() && ZigguratMonsters.alive(level, zg, floor) == 0) {
                pass(level, zg, Trial.COMBAT, zg.egress(floor));
            } else if (time % 40 == 0) {
                ZigguratWards.pulse(level, zg, time);
            }
        }
        if (trials.contains(Trial.PARKOUR) && !done(zg, Trial.PARKOUR)) {
            for (ServerPlayer p : level.players()) {
                if (zg.party.contains(p.getUUID()) && zg.roomFloor(p.blockPosition()) == floor
                        && level.getBlockState(p.blockPosition()).is(ZigguratRegistry.TRIAL_PLATE.get())) {
                    settle(level, zg, floor);
                    pass(level, zg, Trial.PARKOUR, p.blockPosition());
                    break;
                }
            }
        }
        return ZigguratTrials.allDone(trials, zg.trialsDone);
    }

    private static boolean done(Ziggurat zg, Trial t) {
        return (zg.trialsDone & ZigguratTrials.bit(t)) != 0;
    }

    private static void pass(ServerLevel level, Ziggurat zg, Trial t, BlockPos at) {
        zg.trialsDone |= ZigguratTrials.bit(t);
        level.playSound(null, at, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 2.0F, 1.6F);
        level.sendParticles(ZigguratRegistry.GLINT.get(), at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, 30, 0.6, 0.6, 0.6, 0.05);
        ZigguratData.get(level.getServer()).changed();
    }

    /** The floor's sinking sand sets into stone: the parkour is over and the room can be walked. */
    static void settle(ServerLevel level, Ziggurat zg, int floor) {
        int h = ZigguratPlan.interiorHalf(floor);
        BlockState stone = Blocks.SMOOTH_SANDSTONE.defaultBlockState();
        for (int dx = -h; dx <= h; dx++) {
            for (int dz = -h; dz <= h; dz++) {
                BlockPos p = zg.at(dx, ZigguratPlan.floorY(floor), dz);
                if (level.getBlockState(p).is(ZigguratRegistry.SINKING_SAND.get())) {
                    level.setBlock(p, stone, Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    /** A party member pressed a glyph: it and its neighbours flip, if the floor's puzzle is live. */
    static void press(ServerLevel level, ServerPlayer player, BlockPos pos) {
        ZigguratData data = ZigguratData.get(level.getServer());
        Ziggurat zg = data.at(pos).orElse(null);
        int dy = zg == null ? 0 : pos.getY() - zg.baseY;
        int floor = Math.max(1, (dy - 1) / ZigguratPlan.FLOOR_HEIGHT + 1);
        if (zg == null || floor > ZigguratPlan.FLOORS || zg.run.state() != ZigguratRun.State.RUNNING
                || zg.run.reached() != floor || zg.run.cleared() >= floor || done(zg, Trial.GLYPHS)
                || !trials(zg, floor).contains(Trial.GLYPHS) || !zg.party.contains(player.getUUID())) {
            level.playSound(null, pos, SoundEvents.STONE_HIT, SoundSource.BLOCKS, 1.0F, 0.5F);
            return;
        }
        int n = GlyphPanel.size(floor);
        int col = pos.getX() - zg.x + n / 2, row = ZigguratPlan.floorY(floor) + n - dy;
        for (int[] o : new int[][] {{0, 0}, {-1, 0}, {1, 0}, {0, -1}, {0, 1}}) {
            int r = row + o[0], c = col + o[1];
            if (r >= 0 && r < n && c >= 0 && c < n) {
                BlockPos p = glyph(zg, floor, r, c);
                BlockState s = level.getBlockState(p);
                if (s.is(ZigguratRegistry.GLYPH_TILE.get())) {
                    level.setBlockAndUpdate(p, s.cycle(TrialBlocks.GlyphTile.LIT));
                }
            }
        }
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.5F, 0.8F + level.random.nextFloat() * 0.4F);
        if (solved(level, zg, floor)) {
            pass(level, zg, Trial.GLYPHS, pos);
        }
    }

    static BlockPos glyph(Ziggurat zg, int floor, int row, int col) {
        int[] c = glyphCell(floor, row, col);
        return zg.at(c[0], c[1], c[2]);
    }

    /** Every glyph on the floor's panel burns. */
    static boolean solved(ServerLevel level, Ziggurat zg, int floor) {
        int n = GlyphPanel.size(floor);
        for (int row = 0; row < n; row++) {
            for (int col = 0; col < n; col++) {
                BlockState s = level.getBlockState(glyph(zg, floor, row, col));
                if (!s.is(ZigguratRegistry.GLYPH_TILE.get()) || !s.getValue(TrialBlocks.GlyphTile.LIT)) {
                    return false;
                }
            }
        }
        return true;
    }
}
