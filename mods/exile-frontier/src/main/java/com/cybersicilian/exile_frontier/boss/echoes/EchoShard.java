package com.cybersicilian.exile_frontier.boss.echoes;

import com.cybersicilian.exile_frontier.boss.FightBlocks;
import com.cybersicilian.exile_frontier.boss.echoes.EchoesRig.Echo;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * An Echo's shard of the Hollow Star's shell (docs/bosses/21-echoes.md § The three shards; #3111): the ground its fight
 * is on, and how that ground changes at each phase.
 * <ul>
 *   <li><b>The Remembered Fall</b>: a disc of radius 26 with ten low ridges. At the Fall Remembered it cracks along six
 *   fissures into a centre disc (radius 5) and six wedges; the fissures turn round the well once in 1200 ticks, and
 *   once in 600 after the Last Night. A slammed wedge tilts for {@link #TILT} ticks: whoever stands on it slides to its
 *   rim.</li>
 *   <li><b>The Broken Chord</b>: a 44 × 44 slab. After Hold the Chord it splits along a cross into four islands with
 *   3-block gaps; from the Cracked Heart the islands turn round the well once in 2400 ticks. A Hum Break widens one gap
 *   to 6 for {@link #HUM_OPEN} ticks, told {@link #HUM_TELL} ahead.</li>
 *   <li><b>The First Voice</b>: a disc of radius 26 with eight sounding boards (3 wide, 7 tall) at radius 20, facing
 *   in, which stop a Sung Line. The four on the diagonals fall at the Hall of Voices, the last four at the Bare
 *   Hall.</li>
 * </ul>
 * The shard is one block thick and made of shard stone ({@link EchoRegistry#SHARD_STONE}), which cannot be mined. It is
 * laid where the Echo rises, over air and over an older shard's stone only, so ground that is already there stays as it
 * is. Its shape is a rule of place, phase and turn ({@link #fallSolid}, {@link #chordSolid}); every {@link #SYNC}
 * ticks the stone is brought to the rule, so a turning shard moves its gaps and does not carry who stands on it. When
 * the Echo is set in the sky the shard is made whole and stays; when the Echo is discarded it goes.
 */
final class EchoShard {
    static final int REACH = 28, SPAN = REACH * 2 + 1, SYNC = 4;
    static final double FALL_R = 26.0, DISC_R = 5.0, FISSURE = 2.5, CHORD_HALF = 22.0, GAP = 3.0, HUM_GAP = 6.0,
            VOICE_R = 26.0, FALL_TURN = 360.0 / 1200.0, CHORD_TURN = 360.0 / 2400.0, SLIDE = 0.12;
    static final int BOARDS = 8, BOARD_R = 20, BOARD_H = 7, HUM_TELL = 40, HUM_OPEN = 160, TILT = 100, RIDGES = 10;

    // ---- the shapes, as rules (x and z from the well) ----

    /** Whether the Fall's shard is stone at {@code x z}: the whole disc, or from stage 2 its centre and six wedges. */
    static boolean fallSolid(double x, double z, int stage, double turn) {
        return fallPiece(x, z, stage, turn) >= 0;
    }

    /**
     * The piece of the Fall's shard at {@code x z}: 0 the centre disc (the whole disc before the break), 1 to 6 a wedge
     * (wedge k lies between fissures k - 1 and k, each 60 degrees on from the last, the first at {@code turn}), or -1
     * for a fissure, the ring gap round the centre, or off the shard.
     */
    static int fallPiece(double x, double z, int stage, double turn) {
        double r = Math.hypot(x, z);
        if (r > FALL_R + 0.5) return -1;
        if (stage < 2 || r <= DISC_R) return 0;
        if (r < DISC_R + FISSURE) return -1;
        double a = Mth.positiveModulo(Math.toDegrees(Math.atan2(z, x)) - turn, 360.0);
        double off = a % 60.0; // degrees past the fissure behind
        double near = Math.min(off, 60.0 - off);
        if (r * Math.sin(Math.toRadians(near)) < FISSURE / 2.0) return -1;
        return 1 + (int) (a / 60.0);
    }

    /**
     * Whether the Chord's slab is stone at {@code x z}: the whole square, or from stage 2 its four islands. {@code open}
     * holds a bit for each arm of the cross a Hum Break has widened (bit 0 the arm along +x at no turn, then +z, -x, -z).
     */
    static boolean chordSolid(double x, double z, int stage, double turn, int open) {
        double c = Math.cos(Math.toRadians(-turn)), s = Math.sin(Math.toRadians(-turn));
        double u = x * c - z * s, v = x * s + z * c;
        if (Math.abs(u) > CHORD_HALF + 0.5 || Math.abs(v) > CHORD_HALF + 0.5) return false;
        if (stage < 2) return true;
        if (Math.abs(v) < half(open, u >= 0.0 ? 0 : 2)) return false;
        return Math.abs(u) >= half(open, v >= 0.0 ? 1 : 3);
    }

    private static double half(int open, int arm) {
        return ((open >> arm) & 1) != 0 ? HUM_GAP / 2.0 : GAP / 2.0;
    }

    /** The Chord's island at {@code x z}, 0 to 3 round the well (island i lies between arm i and arm i + 1). */
    static int chordIsland(double x, double z, double turn) {
        double a = Mth.positiveModulo(Math.toDegrees(Math.atan2(z, x)) - turn, 360.0);
        return (int) (a / 90.0) & 3;
    }

    /** Whether the Voice's shard is stone at {@code x z}. */
    static boolean voiceSolid(double x, double z) {
        return Math.hypot(x, z) <= VOICE_R + 0.5;
    }

    /**
     * How far along a line from {@code fx fz} toward the unit bearing {@code dx dz} a sounding board stops it, or
     * {@code len} if none of the standing {@code boards} (a bit each, board i at i × 45 degrees) is in its way.
     */
    static double boardStop(double fx, double fz, double dx, double dz, double len, int boards) {
        double best = len;
        for (int i = 0; i < BOARDS; i++) {
            if (((boards >> i) & 1) == 0) continue;
            double a = Math.toRadians(i * 45.0);
            double cx = Math.cos(a) * BOARD_R, cz = Math.sin(a) * BOARD_R, tx = -Math.sin(a), tz = Math.cos(a);
            double ax = cx - tx * 1.5, az = cz - tz * 1.5, ex = tx * 3.0, ez = tz * 3.0; // the board, end to end
            double denom = dx * ez - dz * ex;
            if (Math.abs(denom) < 1.0E-6) continue;
            double along = ((ax - fx) * ez - (az - fz) * ex) / denom, across = ((ax - fx) * dz - (az - fz) * dx) / denom;
            if (along >= 0.0 && along < best && across >= 0.0 && across <= 1.0) best = along;
        }
        return best;
    }

    // ---- the stone ----

    private final EchoEntity echo;
    private final FightBlocks.Laid laid = new FightBlocks.Laid((level, pos, early) -> {
        if (level.getBlockState(pos).is(EchoRegistry.SHARD_STONE.get())) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
    });
    private final BitSet solid = new BitSet(SPAN * SPAN);
    private @Nullable BlockPos floor;
    private int stage = 1, boards, tiltPiece = -1, tiltLeft;
    private final int[] hum = new int[4];
    private double turn;
    private boolean fresh = true, dirty;

    EchoShard(EchoEntity echo) {
        this.echo = echo;
    }

    boolean raised() {
        return floor != null;
    }

    int stage() {
        return stage;
    }

    double turn() {
        return turn;
    }

    /** The standing boards, a bit each. */
    int boards() {
        return boards;
    }

    /** The well: the middle of the shard's top. */
    Vec3 well() {
        return floor == null ? echo.position() : new Vec3(floor.getX() + 0.5, floor.getY() + 1.0, floor.getZ() + 0.5);
    }

    /** The shard rises under the Echo, whose feet are at {@code at}. */
    void raise(ServerLevel level, Vec3 at) {
        floor = BlockPos.containing(at.x, at.y - 0.5, at.z);
        fresh = true;
        sync(level);
        if (echo.echo() == Echo.VOICE) {
            boards = 0xFF;
            for (int i = 0; i < BOARDS; i++) board(level, i, true);
        }
        if (echo.echo() == Echo.FALL) ridges(level, true);
    }

    /** The shard's next shape: the Fall's break and faster turn, the Chord's split and turn, the Voice's boards falling. */
    void setStage(ServerLevel level, int to) {
        if (floor == null || to <= stage) return;
        stage = to;
        dirty = true;
        Vec3 well = well();
        if (echo.echo() == Echo.FALL && to == 2) ridges(level, false);
        if (echo.echo() == Echo.VOICE) {
            for (int i = 0; i < BOARDS; i++) {
                if (((boards >> i) & 1) != 0 && (to >= 3 || i % 2 == 1)) {
                    board(level, i, false);
                    boards &= ~(1 << i);
                }
            }
        }
        BossSound.play(level, well, echo.echo().sound("crack"), 4.0F, 0.5F);
        sync(level);
    }

    void tick(ServerLevel level) {
        if (floor == null) return;
        Echo kind = echo.echo();
        if (kind == Echo.FALL && stage >= 2) turn = (turn + (stage >= 3 ? FALL_TURN * 2.0 : FALL_TURN)) % 360.0;
        if (kind == Echo.CHORD && stage >= 3) turn = (turn + CHORD_TURN) % 360.0;
        for (int arm = 0; arm < 4; arm++) {
            if (hum[arm] <= 0) continue;
            if (hum[arm] > HUM_OPEN && echo.tickCount % 4 == 0) crackle(level, arm);
            hum[arm]--;
            if (hum[arm] == HUM_OPEN || hum[arm] == 0) dirty = true;
        }
        if (tiltLeft > 0) {
            tiltLeft--;
            slide(level);
            if (tiltLeft == 0) tiltPiece = -1;
        }
        boolean turning = (kind == Echo.FALL && stage >= 2) || (kind == Echo.CHORD && stage >= 3);
        if (dirty || fresh || (turning && echo.tickCount % SYNC == 0)) sync(level);
    }

    private boolean want(int dx, int dz) {
        return switch (echo.echo()) {
            case FALL -> fallSolid(dx, dz, stage, turn);
            case CHORD -> chordSolid(dx, dz, stage, turn, open());
            case VOICE -> voiceSolid(dx, dz);
        };
    }

    /** Brings the stone to the rule: lays what should stand (over air or old shard stone), takes away what should not. */
    private void sync(ServerLevel level) {
        if (floor == null) return;
        BlockState stone = EchoRegistry.SHARD_STONE.get().defaultBlockState();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -REACH; dx <= REACH; dx++) {
            for (int dz = -REACH; dz <= REACH; dz++) {
                int i = (dx + REACH) * SPAN + dz + REACH;
                pos.set(floor.getX() + dx, floor.getY(), floor.getZ() + dz);
                boolean want = want(dx, dz), have = fresh ? laid.has(pos) : solid.get(i);
                if (want == have) {
                    solid.set(i, want);
                    continue;
                }
                if (!level.isLoaded(pos)) continue;
                BlockState there = level.getBlockState(pos);
                if (want && (there.isAir() || there.is(stone.getBlock()))) {
                    if (there.isAir()) level.setBlock(pos, stone, Block.UPDATE_CLIENTS);
                    laid.lay(pos, Long.MAX_VALUE);
                } else if (!want && laid.forget(pos) && there.is(stone.getBlock())) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                solid.set(i, want);
            }
        }
        fresh = false;
        dirty = false;
    }

    private void stone(ServerLevel level, BlockPos pos, boolean up) {
        BlockState there = level.getBlockState(pos);
        Block stone = EchoRegistry.SHARD_STONE.get();
        if (up && (there.isAir() || there.is(stone))) {
            if (there.isAir()) level.setBlock(pos, stone.defaultBlockState(), Block.UPDATE_CLIENTS);
            laid.lay(pos, Long.MAX_VALUE);
        } else if (!up && laid.forget(pos) && there.is(stone)) {
            level.destroyBlock(pos, false); // it cracks and falls: the break's dust and sound, no drop
        }
    }

    /** Sounding board {@code i}: three wide, seven tall, at radius 20 on its bearing, facing in. */
    private void board(ServerLevel level, int i, boolean up) {
        double a = Math.toRadians(i * 45.0);
        for (int k = -1; k <= 1; k++) {
            int x = floor.getX() + (int) Math.round(Math.cos(a) * BOARD_R - Math.sin(a) * k);
            int z = floor.getZ() + (int) Math.round(Math.sin(a) * BOARD_R + Math.cos(a) * k);
            for (int y = 1; y <= BOARD_H; y++) stone(level, new BlockPos(x, floor.getY() + y, z), up);
        }
    }

    /** The Fall's ten low ridges, one block high and four to six long, round the disc: footing, not cover. */
    private void ridges(ServerLevel level, boolean up) {
        for (int i = 0; i < RIDGES; i++) {
            double a = Math.toRadians(i * 36.0 + 11.0), r = 10.0 + (i % 3) * 5.0;
            int len = 4 + i % 3;
            for (int k = 0; k < len; k++) {
                double along = k - len / 2.0;
                int x = floor.getX() + (int) Math.round(Math.cos(a) * r - Math.sin(a) * along);
                int z = floor.getZ() + (int) Math.round(Math.sin(a) * r + Math.cos(a) * along);
                stone(level, new BlockPos(x, floor.getY() + 1, z), up);
            }
        }
    }

    // ---- what the fights ask ----

    /** Whether there is shard under {@code at} now. */
    boolean on(Vec3 at) {
        if (floor == null) return true;
        int dx = Mth.floor(at.x) - floor.getX(), dz = Mth.floor(at.z) - floor.getZ();
        return Math.abs(dx) <= REACH && Math.abs(dz) <= REACH && want(dx, dz);
    }

    /** The Fall's piece under {@code at} ({@link #fallPiece}). */
    int piece(Vec3 at) {
        Vec3 w = well();
        return fallPiece(at.x - w.x, at.z - w.z, stage, turn);
    }

    /** The Chord's island under {@code at}, or -1 over a gap or off the slab. */
    int island(Vec3 at) {
        Vec3 w = well();
        if (!chordSolid(at.x - w.x, at.z - w.z, stage, turn, open())) return -1;
        return stage < 2 ? 0 : chordIsland(at.x - w.x, at.z - w.z, turn);
    }

    /** The middle of the Chord's island {@code i}, on its top. */
    Vec3 islandMiddle(int i) {
        double a = Math.toRadians(turn + i * 90.0 + 45.0), r = CHORD_HALF * 0.75;
        return well().add(Math.cos(a) * r, 0.0, Math.sin(a) * r);
    }

    /** The middle of the Fall's wedge {@code piece} (1 to 6) at radius {@code r}, on its top. */
    Vec3 wedgeAt(int piece, double r) {
        double a = Math.toRadians(turn + (piece - 1) * 60.0 + 30.0);
        return well().add(Math.cos(a) * r, 0.0, Math.sin(a) * r);
    }

    /** {@code at} carried round the well by {@code degrees}: a mark that rides its island. */
    Vec3 turned(Vec3 at, double degrees) {
        Vec3 w = well();
        double c = Math.cos(Math.toRadians(degrees)), s = Math.sin(Math.toRadians(degrees));
        double x = at.x - w.x, z = at.z - w.z;
        return new Vec3(w.x + x * c - z * s, at.y, w.z + x * s + z * c);
    }

    /** How far the Chord's shard turns each tick now (its marks turn with it). */
    double turning() {
        return echo.echo() == Echo.CHORD && stage >= 3 ? CHORD_TURN : 0.0;
    }

    /** One block inside the shard's edge nearest {@code at}: where the void catch sets a faller down. */
    Vec3 rim(Vec3 at) {
        if (floor == null) return echo.position();
        double best = Double.MAX_VALUE;
        int bx = 0, bz = 0;
        for (int dx = -REACH + 1; dx < REACH; dx++) {
            for (int dz = -REACH + 1; dz < REACH; dz++) {
                if (!inside(dx, dz)) continue;
                double d = Mth.square(floor.getX() + dx + 0.5 - at.x) + Mth.square(floor.getZ() + dz + 0.5 - at.z);
                if (d < best) {
                    best = d;
                    bx = dx;
                    bz = dz;
                }
            }
        }
        return new Vec3(floor.getX() + bx + 0.5, floor.getY() + 1.0, floor.getZ() + bz + 0.5);
    }

    /** A cell with stone on every side of it. */
    private boolean inside(int dx, int dz) {
        for (int ox = -1; ox <= 1; ox++) for (int oz = -1; oz <= 1; oz++) if (!want(dx + ox, dz + oz)) return false;
        return true;
    }

    // ---- the Hum Break and the tilt ----

    private int open() {
        int mask = 0;
        for (int arm = 0; arm < 4; arm++) if (hum[arm] > 0 && hum[arm] <= HUM_OPEN) mask |= 1 << arm;
        return mask;
    }

    /** Whether arm {@code arm} of the cross is told or open: no call may need its crossing. */
    boolean humming(int arm) {
        return hum[arm] > 0;
    }

    /** A Hum Break on arm {@code arm}: its edges crackle {@link #HUM_TELL} ticks, then it stands 6 wide for {@link #HUM_OPEN}. */
    void humBreak(int arm) {
        if (stage >= 2 && hum[arm] <= 0) hum[arm] = HUM_TELL + HUM_OPEN;
    }

    void crackle(ServerLevel level, int arm) {
        Vec3 w = well();
        double a = Math.toRadians(turn + arm * 90.0);
        for (double r = 2.0; r <= CHORD_HALF; r += 2.0) {
            for (int side = -1; side <= 1; side += 2) {
                double x = w.x + Math.cos(a) * r - Math.sin(a) * side * HUM_GAP / 2.0;
                double z = w.z + Math.sin(a) * r + Math.cos(a) * side * HUM_GAP / 2.0;
                level.sendParticles(EchoesRig.fx(EchoesRig.P_SPARK), x, w.y + 0.2, z, 1, 0.2, 0.1, 0.2, 0.01);
            }
        }
    }

    /** The Fall's wedge {@code piece} tilts outward for {@link #TILT} ticks. */
    void tilt(int piece) {
        tiltPiece = piece;
        tiltLeft = TILT;
    }

    int tilted() {
        return tiltPiece;
    }

    /** A tilted wedge slides whoever stands on it toward its rim, and off. */
    private void slide(ServerLevel level) {
        Vec3 w = well();
        List<Player> on = new ArrayList<>();
        for (Player p : echo.arena().fighters()) if (p.onGround() && piece(p.position()) == tiltPiece) on.add(p);
        for (Player p : on) {
            Vec3 out = new Vec3(p.getX() - w.x, 0.0, p.getZ() - w.z);
            if (out.lengthSqr() < 1.0E-4) continue;
            out = out.normalize().scale(SLIDE);
            p.push(out.x, 0.0, out.z);
            p.hurtMarked = true;
        }
        if (tiltLeft % 6 == 0) {
            Vec3 mid = wedgeAt(tiltPiece, 16.0);
            level.sendParticles(EchoesRig.fx(EchoesRig.P_SHARD), mid.x, mid.y + 0.2, mid.z, 12, 5.0, 0.1, 5.0, 0.02);
        }
    }

    // ---- its end ----

    /** Set in the sky: the shard is made whole again and stays where it is, as the Realm's ground. */
    void mend(ServerLevel level) {
        if (floor == null) return;
        stage = 1;
        turn = 0.0;
        java.util.Arrays.fill(hum, 0);
        tiltLeft = 0;
        tiltPiece = -1;
        sync(level);
    }

    /** The Echo is gone without a kill: its shard goes with it. */
    void clear(ServerLevel level) {
        laid.undoAll(level);
        solid.clear();
        floor = null;
    }

    void save(CompoundTag tag) {
        if (floor == null) return;
        tag.putLong("ShardFloor", floor.asLong());
        tag.putInt("ShardStage", stage);
        tag.putInt("ShardBoards", boards);
        tag.putDouble("ShardTurn", turn);
        tag.putIntArray("ShardHum", hum);
        laid.save(tag, "Shard");
    }

    void load(CompoundTag tag) {
        if (!tag.contains("ShardFloor")) return;
        floor = BlockPos.of(tag.getLong("ShardFloor"));
        stage = Math.max(1, tag.getInt("ShardStage"));
        boards = tag.getInt("ShardBoards");
        turn = tag.getDouble("ShardTurn");
        int[] saved = tag.getIntArray("ShardHum");
        for (int i = 0; i < Math.min(4, saved.length); i++) hum[i] = saved[i];
        laid.load(tag, "Shard");
        fresh = true;
    }
}
