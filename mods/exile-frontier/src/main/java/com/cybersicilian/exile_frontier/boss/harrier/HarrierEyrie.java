package com.cybersicilian.exile_frontier.boss.harrier;

import com.cybersicilian.exile_frontier.boss.BossWreck;
import com.cybersicilian.exile_frontier.boss.FightBlocks;
import com.cybersicilian.exile_frontier.boss.harrier.SignalLampBlock.Signal;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Eyrie (docs/bosses/15-iron-harrier.md § Summon and arena, #3001): the Harrier's launch shaft under the Tusk
 * Steppe, built by {@code tools/structures/harrier_eyrie.py} as the jigsaw structure
 * {@code exile_frontier:harrier_eyrie}. This class mirrors its plan (change both together) and, once found from its
 * falconer's post ({@link #at}), is what the fight asks about its ground.
 *
 * <p>Plan frame: blocks from the post at the deck's middle, +x east toward the launch mast, +z south, heights over the
 * deck. The post faces east, so its facing is the Eyrie's turn.
 *
 * <ul>
 *   <li><b>The stall line</b> is shown in the order's signal lamps ({@link #signal}): in the shaft the row at the line
 *   burns red and the others are dark; in open sky the mast's beacon does. While the Harrier gets its air back the lit
 *   lamps blink amber.</li>
 *   <li><b>The iris</b> is {@link FightBlocks}: the third ram takes its iron away ({@link #open}), the four ladder
 *   hatches bang open and the safety nets drop across the shaft under the third gallery. All of it is given back when
 *   the fight ends ({@link #restore}).</li>
 *   <li><b>The nets</b> catch any fall into the shaft ({@link #catchFalls}): no fall damage, and the player is set on
 *   the third gallery.</li>
 *   <li><b>The mast</b>: where the Mast Rake lands, and where it roosts once the iris is broken.</li>
 * </ul>
 */
final class HarrierEyrie {
    /** The plan's figures, as {@code harrier_eyrie.py} has them. */
    static final int R = 20, DEEP = 56, LAMPS = 16, MAST_X = 26, MAST_HIGH = 24, NEST = 20;
    static final int[] GALLERIES = {12, 24, 36}, ROWS = {30, 24, 18, 12};
    static final double IRIS_R = 17.5;
    /** The rim circle's radius round the mouth: phase two's ground. */
    static final double RIM = 40.0;
    /** The nets' layer over the deck (under the third gallery) and how far in from the wall they reach. */
    static final int NET = 33;
    static final double NET_R = R - 3.5;
    /** The beacon's height over the deck: the open-sky stall line before any wing is torn. */
    static final double BEACON = DEEP + 1 + MAST_HIGH;
    /** How near the mast's ladder counts as on the mast, and half the height of the band a Mast Rake cuts. */
    static final double MAST_REACH = 3.5, BAND = 3.0;

    private final BlockPos post;
    private final Direction east, south;
    private @Nullable FightBlocks iris, nets;
    /** What the lamps last showed, so they are only set when it changes. */
    private int shown = -1;

    private HarrierEyrie(BlockPos post, Direction east) {
        this.post = post.immutable();
        this.east = east;
        this.south = east.getClockWise();
    }

    /** The Eyrie whose falconer's post stands at {@code post}, or null when that block is no post. */
    static @Nullable HarrierEyrie at(Level level, BlockPos post) {
        BlockState state = level.getBlockState(post);
        if (!state.is(HarrierRegistry.FALCONERS_POST.get())) return null;
        return new HarrierEyrie(post, state.getValue(FalconersPostBlock.FACING));
    }

    // ---- its frame ----

    /** A plan cell ({@code up} over the deck's first air layer), turned and placed. */
    BlockPos cell(int x, int up, int z) {
        return post.relative(east, x).above(up).relative(south, z);
    }

    /** The deck's middle, where the post stands. */
    Vec3 deck() {
        return Vec3.atBottomCenterOf(post);
    }

    private static double flat(Vec3 a, Vec3 b) {
        return Math.sqrt(Mth.square(a.x - b.x) + Mth.square(a.z - b.z));
    }

    /** Whether {@code at} is in the fight: in the shaft, or from phase two inside the rim circle over its mouth. */
    boolean inFight(Vec3 at, int phase) {
        Vec3 c = deck();
        double d = flat(at, c), up = at.y - c.y;
        if (d <= R + 1.5 && up >= -2.0 && up <= DEEP + 1.0) return true;
        return phase >= 2 && d <= RIM && up >= DEEP - 2.0;
    }

    /** The fight's whole ground as a box, for finding who is in it ({@link #inFight} then says who counts). */
    AABB bounds() {
        Vec3 c = deck();
        return new AABB(c.x - RIM, c.y - 2.0, c.z - RIM, c.x + RIM, c.y + BEACON + 24.0, c.z + RIM);
    }

    /** The foot of the mast's caged ladder, on the rim. */
    Vec3 mastFoot() {
        return Vec3.atBottomCenterOf(cell(MAST_X - 1, DEEP + 1, 0));
    }

    /** Where it roosts once the iris is broken: over the beacon. */
    Vec3 mastRoost() {
        return Vec3.atBottomCenterOf(cell(MAST_X, DEEP + 1 + MAST_HIGH + 3, 0));
    }

    /** Whether {@code at} is on the mast: within {@link #MAST_REACH} of its ladder, above the rim. */
    boolean onMast(Vec3 at) {
        Vec3 foot = mastFoot();
        return flat(at, foot) <= MAST_REACH && at.y >= foot.y + 1.0;
    }

    /** Whether height {@code y} lies in the band a Mast Rake cuts about {@code mid}. */
    static boolean inBand(double y, double mid) {
        return Math.abs(y - mid) <= BAND;
    }

    /** The lamp row lit at a stall line {@code above} the deck, or -1 when no row stands there (open sky). */
    static int rowAt(double above) {
        for (int i = 0; i < ROWS.length; i++) if (Math.abs(ROWS[i] - above) < 0.5) return i;
        return -1;
    }

    /** Lamp {@code k} of row {@code row}, in the wall. */
    BlockPos lamp(int row, int k) {
        double a = Math.toRadians(11.25 + 360.0 / LAMPS * k);
        return cell((int) Math.round(R * Math.cos(a)), ROWS[row], (int) Math.round(R * Math.sin(a)));
    }

    BlockPos beacon() {
        return cell(MAST_X, DEEP + 1 + MAST_HIGH, 0);
    }

    // ---- the lamps ----

    /**
     * Shows the stall line: {@code above} the deck, red, or amber while it gets its air back ({@code blinkOff} on the
     * dark half of the blink). In the shaft the row at the line is lit; once the iris is open the beacon is.
     */
    void signal(ServerLevel level, double above, boolean amber, boolean blinkOff) {
        Signal lit = blinkOff ? Signal.DARK : amber ? Signal.AMBER : Signal.RED;
        int row = opened() ? -1 : rowAt(above);
        int key = (row + 1) * 8 + lit.ordinal() + (opened() ? 64 : 0);
        if (key == shown) return;
        shown = key;
        for (int r = 0; r < ROWS.length; r++) {
            Signal s = r == row ? lit : Signal.DARK;
            for (int k = 0; k < LAMPS; k++) set(level, lamp(r, k), s);
        }
        set(level, beacon(), opened() ? lit : Signal.DARK);
    }

    private static void set(ServerLevel level, BlockPos pos, Signal signal) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof SignalLampBlock && state.getValue(SignalLampBlock.SIGNAL) != signal) {
            level.setBlock(pos, state.setValue(SignalLampBlock.SIGNAL, signal), Block.UPDATE_CLIENTS);
        }
    }

    // ---- the iris, the hatches and the nets ----

    boolean opened() {
        return iris != null;
    }

    private BoundingBox irisBox() {
        return BoundingBox.fromCorners(cell(-R, DEEP, -R), cell(R, DEEP, R));
    }

    private BoundingBox netBox() {
        return BoundingBox.fromCorners(cell(-R, NET, -R), cell(R, NET, R));
    }

    private List<BlockPos> hatches() {
        return List.of(cell(R - 1, DEEP, 0), cell(-(R - 1), DEEP, 0), cell(0, DEEP, R - 1), cell(0, DEEP, -(R - 1)));
    }

    /**
     * The third ram: the iris's petals tear open (its iron is taken away), the ladders' hatches to the rim bang open,
     * and the safety nets drop across the shaft under the third gallery.
     */
    void open(ServerLevel level) {
        if (iris != null) return;
        iris = new FightBlocks(irisBox());
        iris.take(level);
        nets = new FightBlocks(netBox());
        nets.take(level);
        BlockState net = HarrierRegistry.SAFETY_NET.get().defaultBlockState(), air = Blocks.AIR.defaultBlockState();
        for (int x = -R; x <= R; x++) {
            for (int z = -R; z <= R; z++) {
                double d = Math.hypot(x, z);
                BlockPos top = cell(x, DEEP, z);
                if (d <= IRIS_R && level.getBlockState(top).is(Blocks.IRON_BLOCK)) level.setBlock(top, air, Block.UPDATE_CLIENTS);
                BlockPos mesh = cell(x, NET, z);
                if (d <= NET_R && level.getBlockState(mesh).isAir()) level.setBlock(mesh, net, Block.UPDATE_CLIENTS);
            }
        }
        hatch(level, true);
        shown = -1;
    }

    private void hatch(ServerLevel level, boolean open) {
        for (BlockPos p : hatches()) {
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof TrapDoorBlock && s.getValue(TrapDoorBlock.OPEN) != open) {
                level.setBlock(p, s.setValue(TrapDoorBlock.OPEN, open), Block.UPDATE_CLIENTS);
            }
        }
    }

    /** The fight is over (a kill, a discard): the iris is whole, the nets are gone, the hatches shut, the lamps dark. */
    void restore(ServerLevel level) {
        if (nets != null) nets.restore(level);
        if (iris != null) iris.restore(level);
        nets = null;
        iris = null;
        hatch(level, false);
        shown = -1;
        for (int r = 0; r < ROWS.length; r++) {
            for (int k = 0; k < LAMPS; k++) set(level, lamp(r, k), Signal.DARK);
        }
        set(level, beacon(), Signal.DARK);
    }

    /**
     * From phase two the nets catch any fall into the shaft: whoever falls to the nets' layer inside them takes no fall
     * damage and is set on the third gallery, on their own side of the shaft.
     */
    void catchFalls(ServerLevel level, List<Player> players) {
        if (nets == null) return;
        Vec3 c = deck();
        double netY = c.y + NET;
        for (Player p : players) {
            Vec3 at = p.position();
            if (at.y < netY - 0.5 || at.y > netY + 1.5 || p.getDeltaMovement().y > -0.1 || flat(at, c) > NET_R + 0.5) continue;
            Vec3 out = new Vec3(at.x - c.x, 0.0, at.z - c.z);
            Vec3 way = out.lengthSqr() < 1.0E-4 ? new Vec3(east.getStepX(), 0.0, east.getStepZ()) : out.normalize();
            Vec3 ledge = c.add(way.scale(R - 1.8)).add(0.0, GALLERIES[2], 0.0);
            p.resetFallDistance();
            p.teleportTo(ledge.x, ledge.y + 0.1, ledge.z);
            p.setDeltaMovement(Vec3.ZERO);
            p.hurtMarked = true;
            level.sendParticles(HarrierRig.fx(HarrierRig.P_THREAD), at.x, at.y, at.z, 12, 0.5, 0.2, 0.5, 0.02);
        }
    }

    /** Where a tumble from over {@code at} lands: on the nets' frame over the open mouth, else on the ground there. */
    Vec3 crashFloor(Vec3 at, Vec3 ground) {
        Vec3 c = deck();
        if (nets != null && flat(at, c) <= NET_R && at.y > c.y + NET) return new Vec3(at.x, c.y + NET + 1.0, at.z);
        return ground;
    }

    /** Its blows break placed blocks within 2 of where they land, which drop as items; the Eyrie's own stand. */
    void breakPlaced(ServerLevel level, Vec3 at) {
        BlockPos c = BlockPos.containing(at);
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-2, 0, -2), c.offset(2, 3, 2))) {
            BlockState s = level.getBlockState(p);
            if (s.isAir() || s.is(BossWreck.BUILT) || s.getDestroySpeed(level, p) < 0.0F || !inFight(Vec3.atCenterOf(p), 2)) continue;
            if (s.is(Blocks.LADDER) || s.is(Blocks.IRON_BARS) || s.is(Blocks.IRON_TRAPDOOR) || s.is(Blocks.IRON_BLOCK)
                    || s.is(Blocks.MAGMA_BLOCK) || s.getBlock() instanceof SignalLampBlock || s.is(HarrierRegistry.SAFETY_NET.get())) {
                continue; // the fall safety, the vents and the lamps are never touched
            }
            if (p.getY() <= post.getY() + DEEP && flat(Vec3.atCenterOf(p), deck()) > R - 0.5) continue; // the wall and what is behind it
            if (p.getY() > post.getY() + DEEP && natural(s)) continue; // the steppe is not a placed block
            level.destroyBlock(p, true);
        }
    }

    private static boolean natural(BlockState s) {
        return s.is(net.minecraft.tags.BlockTags.DIRT) || s.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD)
                || s.is(net.minecraft.tags.BlockTags.SAND) || s.is(net.minecraft.tags.BlockTags.SNOW)
                || s.is(net.minecraft.tags.BlockTags.LEAVES) || s.is(net.minecraft.tags.BlockTags.LOGS)
                || s.canBeReplaced();
    }

    // ---- saved with the Harrier ----

    void save(CompoundTag tag) {
        CompoundTag t = new CompoundTag();
        t.putLong("Post", post.asLong());
        t.putInt("East", east.get2DDataValue());
        if (iris != null) t.put("Iris", iris.save());
        if (nets != null) t.put("Nets", nets.save());
        tag.put("Eyrie", t);
    }

    static @Nullable HarrierEyrie load(CompoundTag tag, Level level) {
        if (!tag.contains("Eyrie")) return null;
        CompoundTag t = tag.getCompound("Eyrie");
        HarrierEyrie eyrie = new HarrierEyrie(BlockPos.of(t.getLong("Post")), Direction.from2DDataValue(t.getInt("East")));
        var blocks = level.holderLookup(Registries.BLOCK);
        if (t.contains("Iris")) {
            eyrie.iris = new FightBlocks(eyrie.irisBox());
            eyrie.iris.load(t.getCompound("Iris"), blocks);
        }
        if (t.contains("Nets")) {
            eyrie.nets = new FightBlocks(eyrie.netBox());
            eyrie.nets.load(t.getCompound("Nets"), blocks);
        }
        return eyrie;
    }

    /** Every lamp cell of every row (for the GameTests). */
    List<BlockPos> lamps() {
        List<BlockPos> out = new ArrayList<>();
        for (int r = 0; r < ROWS.length; r++) for (int k = 0; k < LAMPS; k++) out.add(lamp(r, k));
        return out;
    }
}
