package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.bestiary.client.PlateInk;
import com.cybersicilian.exile_core.house.RoomCutaway;
import com.cybersicilian.exile_core.ledger.LedgerView;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * A room in pencil, cut away: its own blocks as they stood when it was last scanned, seen from above a corner, with
 * the walls on the near sides, the ceiling and any storey but the one the plan shows left out. A click turns it a quarter.
 */
final class RoomSketch {
    private static final float TILT = 30, MAX_BLOCK = 30;
    private static final int LEAST = 50;
    /** Blocks that couldn't be drawn, left out from then on. */
    private static final Set<BlockState> UNDRAWN = new HashSet<>();

    /** Quarter turns from the south-east corner; kept while the game runs. */
    private static int turn;

    private RoomSketch() {}

    static void clearFailures() { UNDRAWN.clear(); }

    /** Draws the room inside the box; false when there is no sketch of it or no room for one. */
    static boolean draw(LedgerCtx c, LedgerView.Home h, int index, int x, int y, int w, int height) {
        RoomCutaway cut = h.rooms().get(index).room().cutaway();
        if (cut.cells().length == 0 || height < LEAST) return false;
        HomeLevels levels = HomeLevels.of(h);
        View v = View.of(cut, levels, HomePlan.shown(levels, index), x, y, w, height);
        if (v == null) return false;
        PlateInk.draw(c.g(), x, y, w, height, (g, at) -> {
            at.scissor(g, x, y, w, height);
            v.draw(g, at);
            g.disableScissor();
        });
        c.hot().add(x, y, w, height, () -> turn = (turn + 1) % 4, List.of(tr("sketch_turn")));
        return true;
    }

    /** One way of looking at it: how far it is turned, what is in sight, and where the world's corner falls on the page. */
    private record View(RoomCutaway cut, float angle, int low, int high, float perBlock, float ox, float oy) {
        static View of(RoomCutaway cut, HomeLevels levels, int storey, int x, int y, int w, int h) {
            int[] mains = levels.storeys.mains();
            int high = storey < levels.top() ? Math.floorDiv(mains[storey + 1], 2) - 1 : Integer.MAX_VALUE;
            int low = Integer.MIN_VALUE;
            if (storey > 0) for (HomeLevels.Cell f : levels.sheet(storey).floors().values()) {
                int under = Math.floorDiv(f.height(), 2) - 1;
                low = low == Integer.MIN_VALUE ? under : Math.min(low, under);
            }
            View v = new View(cut, -45 + 90 * turn, low, high, 1, 0, 0);
            double a = Math.toRadians(v.angle), t = Math.toRadians(TILT);
            double sin = Math.sin(a), cos = Math.cos(a), tiltSin = Math.sin(t), tiltCos = Math.cos(t);
            int corner = RoomCutaway.corner(sin < 0 ? 1 : -1, cos > 0 ? 1 : -1);
            float x0 = Float.MAX_VALUE, y0 = Float.MAX_VALUE, x1 = -Float.MAX_VALUE, y1 = -Float.MAX_VALUE;
            for (int i = 0; i < cut.cells().length; i++) {
                if (!v.seen(i, corner)) continue;
                int bx = v.bx(i), by = v.by(i), bz = v.bz(i);
                for (int k = 0; k < 8; k++) {
                    int dx = bx + (k & 1), dy = by + (k >> 1 & 1), dz = bz + (k >> 2);
                    double near = dz * cos - dx * sin;
                    float px = (float) (dx * cos + dz * sin);
                    float py = (float) -(dy * tiltCos - near * tiltSin);
                    x0 = Math.min(x0, px);
                    x1 = Math.max(x1, px);
                    y0 = Math.min(y0, py);
                    y1 = Math.max(y1, py);
                }
            }
            if (x1 <= x0 || y1 <= y0) return null;
            float s = Math.min(MAX_BLOCK, Math.min((w - 4) / (x1 - x0), (h - 4) / (y1 - y0)));
            return new View(cut, v.angle, low, high, s, x + w / 2f - s * (x0 + x1) / 2, y + h / 2f - s * (y0 + y1) / 2);
        }

        private int bx(int i) { return cut.cells()[i] >> 16 & 0xFF; }

        private int by(int i) { return cut.cells()[i] >> 8 & 0xFF; }

        private int bz(int i) { return cut.cells()[i] & 0xFF; }

        private boolean seen(int i, int corner) {
            int y = cut.y() + by(i);
            return y >= low && y < high && (cut.hidden()[i] & corner) == 0;
        }

        void draw(GuiGraphics g, PlateInk.Page at) {
            PoseStack pose = g.pose();
            pose.pushPose();
            pose.translate(at.x(ox), at.y(oy), 1000);
            float s = perBlock * at.k();
            pose.scale(s, -s, s);
            pose.mulPose(Axis.XP.rotationDegrees(TILT));
            pose.mulPose(Axis.YP.rotationDegrees(angle));
            Lighting.setupFor3DItems();
            double a = Math.toRadians(angle);
            int corner = RoomCutaway.corner(Math.sin(a) < 0 ? 1 : -1, Math.cos(a) > 0 ? 1 : -1);
            for (int i = 0; i < cut.cells().length; i++) {
                if (!seen(i, corner)) continue;
                pose.pushPose();
                pose.translate(bx(i), by(i), bz(i));
                block(cut.palette().get(Math.min(cut.cells()[i] >>> 24, cut.palette().size() - 1)), pose, g.bufferSource());
                pose.popPose();
            }
            g.flush();
            pose.popPose();
        }
    }

    static void block(BlockState s, PoseStack pose, MultiBufferSource to) {
        if (UNDRAWN.contains(s) || s.hasProperty(BedBlock.PART) && s.getValue(BedBlock.PART) == BedPart.FOOT) return;
        if (s.getRenderShape() == RenderShape.ENTITYBLOCK_ANIMATED && s.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            // a chest or a bed is drawn as its item is, facing south
            Direction way = s.getValue(BlockStateProperties.HORIZONTAL_FACING);
            pose.translate(0.5f, 0, 0.5f);
            pose.mulPose(Axis.YP.rotationDegrees(-way.toYRot()));
            pose.translate(-0.5f, 0, -0.5f);
        }
        try {
            Minecraft.getInstance().getBlockRenderer().renderSingleBlock(s, pose, to, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        } catch (RuntimeException undrawable) {
            UNDRAWN.add(s);
            ExileCore.LOGGER.debug("Room sketch: {} cannot be drawn: {}", s, undrawable.getMessage());
        }
    }
}
