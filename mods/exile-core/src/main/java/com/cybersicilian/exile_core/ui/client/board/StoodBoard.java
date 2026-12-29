package com.cybersicilian.exile_core.ui.client.board;

import com.cybersicilian.exile.rules.text.Search;
import com.cybersicilian.exile_core.ui.board.BoardSide;
import java.util.List;
import java.util.stream.IntStream;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Matrix4f;

/**
 * A board standing in the world, yours ({@link WorldBoards}) or someone else's ({@link BoardMirrors}): where it stands
 * and which way it faces, and where its reader is on it (rows scrolled, the thing pointed at, the search on its plate
 * and the things that search keeps, the slip held up beside it). It rises on the far side of its block from its reader,
 * or hangs on the near side when something stands on the block; its slip stands to the reader's right, or the left
 * when a wall is there.
 */
final class StoodBoard {
    static final float TILT = 8, RISE = 0.1f;
    static final long POP_MS = 140;

    final WorldBoard board;
    final ClientLevel level;
    final BlockState on;
    /** From its reader's side of the block to the far one. */
    final Direction facing;
    final Vec3 foot;
    final float yaw;
    final boolean legs, slipLeft;
    long born = Util.getMillis(), folded = -1;
    int scroll, entry = -1;
    /** Whether its owner aims at it, and at its plate. */
    boolean aimed, plate;
    String typed = "";
    boolean writing;
    /** The things the search keeps, by index; null while it keeps them all. */
    @Nullable List<Integer> kept;
    @Nullable BoardSide side;

    StoodBoard(WorldBoard board, ClientLevel level, Direction facing) {
        this.board = board;
        this.level = level;
        this.facing = facing;
        BlockPos pos = board.pos(), above = pos.above();
        this.on = level.getBlockState(pos);
        Vec3 mid = Vec3.atBottomCenterOf(pos);
        VoxelShape shape = on.getShape(level, pos);
        double top = shape.isEmpty() ? 1 : shape.max(Direction.Axis.Y);
        boolean room = open(above);
        this.legs = room && board.legs();
        Vec3 way = Vec3.atLowerCornerOf(facing.getNormal());
        this.foot = room ? mid.add(way.scale(board.behind())).add(0, top + (legs ? RISE : 0), 0)
                : mid.add(way.scale(-0.56)).add(0, 0.02, 0);
        this.yaw = -facing.getOpposite().toYRot();
        float r = yaw * Mth.DEG_TO_RAD;
        Vec3 right = new Vec3(Mth.cos(r), 0, -Mth.sin(r)), middle = foot.add(0, 0.5, 0);
        this.slipLeft = !open(BlockPos.containing(middle.add(right.scale(0.95))))
                && open(BlockPos.containing(middle.add(right.scale(-0.95))));
    }

    /** The way a board on {@code pos} faces a reader whose eye is at {@code eye}. */
    static Direction facing(BlockPos pos, Vec3 eye) {
        Vec3 mid = Vec3.atBottomCenterOf(pos);
        return Direction.getNearest(mid.x - eye.x, 0, mid.z - eye.z);
    }

    private boolean open(BlockPos at) { return level.getBlockState(at).getCollisionShape(level, at).isEmpty(); }

    /** The recipe slip takes precedence. Only the local reader gets a personal panel and its hit area. */
    boolean showsPanel() {
        return board instanceof WorldBoard.ReaderPanel && side == null && this == WorldBoards.up();
    }

    float panelX() { return (slipLeft ? -1 : 1) * (WorldBoard.SIDE + 2); }

    boolean folding() { return folded >= 0; }

    Vec3 middle() { return foot.add(0, 0.5, 0); }

    /** From the board's own space (its foot, y up, z toward the reader) to the world around {@code from}. */
    Matrix4f place(Vec3 from) {
        return new Matrix4f().translate((float) (foot.x - from.x), (float) (foot.y - from.y), (float) (foot.z - from.z))
                .rotateY(yaw * Mth.DEG_TO_RAD).rotateX(-TILT * Mth.DEG_TO_RAD);
    }

    /** How many things show: those the search keeps. */
    int count() { return kept == null ? board.size() : kept.size(); }

    /** The thing in shown place {@code i}. */
    int at(int i) { return kept == null ? i : kept.get(i); }

    /** Writes {@code words} on the plate and keeps only the things they find. */
    void search(String words) {
        typed = words;
        refilter();
    }

    /** Keeps the things the search finds, after the search or what hangs on the board changed. */
    void refilter() {
        Search search = Search.of(typed);
        kept = search.empty() ? null
                : IntStream.range(0, board.size()).filter(i -> search.finds(board.words(i))).boxed().toList();
        scroll = WorldBoard.GRID.scrolled(scroll, 0, count());
        if (entry >= board.size()) entry = -1;
    }

    /** Whether the board's own head is drawn: nothing pointed at, and no search written, being written or about to be. */
    boolean headShown() { return entry < 0 && !plate && !writing && typed.isEmpty(); }
}
