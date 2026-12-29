package com.cybersicilian.exile_core.ui.client.board;

import com.cybersicilian.exile_core.ui.board.BoardSide;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Draws a {@link StoodBoard}: the board, what hangs on it, its figures and its one line of words (the name pointed at,
 * the search on its plate, or its own head), and the slip beside it for the thing pointed at. Drawn the same for its
 * owner and for everyone watching. Art: {@code tools/gui/world_boards.py}.
 */
final class BoardDrawing {
    private BoardDrawing() {}

    /** What a lit thing is read by, however dark the room; a thing out of reach is read this many levels darker. */
    private static final int READ_LIGHT = 11, SHADE = 5;
    /** The brass corners round the card pointed at, and where they are on the sheet. */
    private static final int POINT_W = 16, POINT_H = 15, POINT_U = 112, POINT_V = 0;
    /** The name plate's words keep this far in from the board's sides, clear of its tacks. */
    private static final int PLATE_IN = 13;
    private static final int EDGE = 2, LEG = 7, LEG_W = 3;
    /** The search lens on the plate, and where it is on the sheet. */
    private static final int LENS = 7, LENS_U = 100, LENS_V = 0;
    /** The slip: its size, how far from the board and from its top it hangs, the box its grid fits in, its sheet place. */
    private static final int SLIP_W = 40, SLIP_H = 56, SLIP_GAP = 2, SLIP_TOP = 8, GRID_BOX = 32, SLIP_U = 84, SLIP_V = 68;
    /** A ruled cell on the slip, and the row its results stand on. */
    private static final int CELL = 11, CELL_U = 100, CELL_V = 12, RESULTS_Y = 44;
    private static final int SLIP_INK = 0xFF2B1C12, SLIP_FIGURE = 0xFFF6EBCF;
    /** Others' boards farther than this are not drawn. */
    private static final double FAR = 48;

    static void draw(StoodBoard u, PoseStack pose, MultiBufferSource.BufferSource buffers, Vec3 cam) {
        if (u.middle().distanceToSqr(cam) > FAR * FAR) return;
        long now = Util.getMillis();
        float shown = u.folding() ? 1 - (now - u.folded) / (float) StoodBoard.POP_MS : (now - u.born) / (float) StoodBoard.POP_MS;
        shown = Mth.clamp(shown, 0, 1);
        if (shown <= 0) return;
        Vec3 face = u.middle().add(Vec3.directionFromRotation(0, -u.yaw).scale(0.2));
        int world = LevelRenderer.getLightColor(u.level, BlockPos.containing(face));
        int block = Math.max(READ_LIGHT, LightTexture.block(world)), sky = LightTexture.sky(world);
        int read = LightTexture.pack(block, sky);
        int dim = LightTexture.pack(block - SHADE, Math.max(0, sky - SHADE));   // dimmer than the rest, still made out
        pose.pushPose();
        pose.translate(u.foot.x - cam.x, u.foot.y - cam.y, u.foot.z - cam.z);
        pose.mulPose(Axis.YP.rotationDegrees(u.yaw));
        pose.mulPose(Axis.XP.rotationDegrees(-StoodBoard.TILT));
        float grown = 0.4f + 0.6f * shown * (2 - shown);
        pose.scale(grown * WorldBoard.PX, grown * WorldBoard.PX, grown * WorldBoard.PX);
        pose.translate(-WorldBoard.SIDE / 2f, 0, 0);
        BoardPainter by = new BoardPainter(pose, buffers, world);
        board(u, by, by.by(read), by.by(dim));
        pose.popPose();
    }

    /** The board, what hangs on it, then its figures and its one line of words (each its own render type, in order). */
    private static void board(StoodBoard u, BoardPainter by, BoardPainter read, BoardPainter shade) {
        WorldBoard b = u.board;
        int side = WorldBoard.SIDE;
        by.piece(0, 0, 0, side, side, 0, b.look.v);
        by.bar(0, 0, 0, side, side, EDGE);
        if (u.legs) {
            for (int x : new int[]{10, side - 10 - LEG_W}) {
                by.bar(x, side, 0, LEG_W, LEG, EDGE);
                by.piece(x, side, 0, LEG_W, LEG, 72, 0);
            }
        }
        int first = u.scroll * WorldBoard.GRID.cols(), last = Math.min(u.count(), first + WorldBoard.GRID.shown());
        for (int s = first; s < last; s++) {
            int i = u.at(s);
            float x = WorldBoard.GRID.x(s - first), y = WorldBoard.GRID.y(s - first);
            boolean at = i == u.entry;
            if (b.look.cards) {
                float g = at ? 1 : 0;   // the one pointed at is lifted off its ledge, brass corners round it
                (b.lit(i) ? read : by).piece(x + 0.5f - g, y - g * 1.5f, at ? 3 : 0.5f, 10 + 2 * g, 9 + 2 * g, 84, 0, 10, 9, b.lit(i) ? 255 : 120);
                if (at) read.piece(x - 2.5f, y - 3.5f, 3.2f, POINT_W, POINT_H, POINT_U, POINT_V, POINT_W, POINT_H, 255);
            } else if (at) {
                read.piece(x, y, 0.4f, 11, 11, 84, 12);
            }
        }
        int most = WorldBoard.GRID.maxScroll(u.count());
        if (most > 0) read.piece(side - 3, 6 + (side - 21) * u.scroll / (float) most, 0.4f, 3, 9, 84, 26);
        plate(u, read);
        if (u.showsPanel()) ((WorldBoard.ReaderPanel) b).drawPanel(read, u.panelX());
        for (int s = first; s < last; s++) {
            int i = u.at(s);
            float x = WorldBoard.GRID.x(s - first) + 5.5f, y = WorldBoard.GRID.y(s - first) + (b.look.cards ? 4.5f : 5);
            boolean at = i == u.entry;
            (b.lit(i) ? read : shade).item(b.item(i), x, y - (at ? 0.5f : 0), at ? 4.2f : 1.2f, at ? 9 : 8);
        }
        for (int s = first; s < last; s++) {
            int i = u.at(s);
            String figure = b.figure(i);
            if (figure.isEmpty()) continue;
            float x = WorldBoard.GRID.x(s - first), y = WorldBoard.GRID.y(s - first), g = i == u.entry ? 1 : 0;
            // in the card's lower right corner, inside its rim (the lifted card's corner sits a pixel out)
            (b.lit(i) ? read : shade).figure(Component.literal(figure), x + 1 + g, y + 4.6f + g / 2, g > 0 ? 5.2f : 2.2f, 9, 4, b.look.figure, b.look.rim);
        }
        if (u.entry >= 0 && u.entry < b.size() && u.side != null) slip(u, u.side, read, shade);
    }

    /**
     * The line along the board's head: the name of the thing pointed at; else the search, with the pen's mark while it
     * is being written, and the lens that says the plate takes one (lifted while aimed at); else the board's own head.
     */
    private static void plate(StoodBoard u, BoardPainter read) {
        WorldBoard b = u.board;
        int side = WorldBoard.SIDE;
        if (u.entry >= 0 && u.entry < b.size()) {
            read.text(b.name(u.entry), PLATE_IN, 5.5f, 0.4f, side - 2 * PLATE_IN, 7, 0.5f, b.look.ink);
            return;
        }
        boolean head = u.headShown();
        if (head) b.head(read);
        else {
            String line = u.typed + (u.writing && Util.getMillis() / 500 % 2 == 0 ? "_" : "");
            if (!line.isEmpty()) read.text(Component.literal(line), PLATE_IN, 5.5f, 0.4f, side - PLATE_IN - 20, 7, 0, b.look.ink);
        }
        if (head && !b.look.lens) return;
        float g = u.plate || u.writing ? 1 : 0;
        read.piece(side - 18 - g / 2, 5.5f - g / 2, 0.35f + g, LENS + g, LENS + g, LENS_U, LENS_V, LENS, LENS, 255);
    }

    /**
     * The slip held up beside the board: what goes in, in the recipe's own shape, each cell turning through the kinds it
     * takes, those out of reach in shade; under the arrow, what comes out. Counts are figures in the cells' corners.
     */
    private static void slip(StoodBoard u, BoardSide s, BoardPainter read, BoardPainter shade) {
        float x0 = u.slipLeft ? -SLIP_GAP - SLIP_W : WorldBoard.SIDE + SLIP_GAP, y0 = SLIP_TOP;
        read.piece(x0, y0, 0, SLIP_W, SLIP_H, SLIP_U, SLIP_V);
        int cols = s.cols(), rows = s.rows();
        float step = Math.min(CELL, GRID_BOX / (float) Math.max(cols, rows));
        float gx = x0 + 4 + (GRID_BOX - cols * step) / 2, gy = y0 + 5 + (GRID_BOX - rows * step) / 2;
        long now = Util.getMillis();
        for (int k = 0; k < s.cells().size(); k++) {
            BoardSide.Cell c = s.cells().get(k);
            if (c.gap()) continue;
            float cx = gx + k % cols * step, cy = gy + (float) (k / cols) * step;
            read.piece(cx, cy, 0.2f, step, step, CELL_U, CELL_V, CELL, CELL, 255);
            ItemStack kind = c.shown(now);
            (c.lit() ? read : shade).item(kind, cx + step / 2, cy + step / 2, 0.8f, step * 0.72f);
            count(c.lit() ? read : shade, kind, cx, cy, step);
        }
        int n = s.results().size();
        float rx = x0 + (SLIP_W - n * CELL) / 2f, ry = y0 + RESULTS_Y;
        for (int j = 0; j < n; j++) {
            ItemStack out = s.results().get(j);
            read.item(out, rx + j * CELL + CELL / 2f, ry + CELL / 2f, 0.8f, j == 0 ? 9 : 7);
            count(read, out, rx + j * CELL, ry, CELL);
        }
    }

    /** How many, in a cell's lower right corner inside its rule, when more than one. */
    private static void count(BoardPainter p, ItemStack stack, float x, float y, float step) {
        if (stack.getCount() > 1) {
            p.figure(Component.literal(String.valueOf(stack.getCount())), x + 1, y + step * 0.56f, 1.6f, step - 2, step * 0.36f, SLIP_FIGURE, SLIP_INK);
        }
    }
}
