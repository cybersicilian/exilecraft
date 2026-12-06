package com.cybersicilian.exile_core.alchemy.client;

import com.cybersicilian.exile.rules.alchemy.Vec3;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.alchemy.CauldronView;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * The brew's depth (#1219), shown only while it matters: a glass tube standing at the sheet's left (Ian, 2026-12-03, the
 * drawn scheme), filled to its middle, which is the surface. The brew is an ember bead at its depth, what's in your hand
 * would take it to the hollow bead, and the effect it is steering for is a brass band round the tube at its own depth.
 * Line the bead up with the band. Higher is higher in the pot; no numbers.
 */
final class SchemeDepth {
    private static final ResourceLocation TUBE = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "textures/alchemy/scheme/tube.png");
    /** The tube sprite (tools/gui/alchemy_scheme/fit.py): its size and the glass between its cap and its round foot. */
    private static final int W = 20, H = 56, TOP = 7, BOTTOM = H - 5, SURFACE = (TOP + BOTTOM) / 2;
    private static final int BRASS_LIT = 0xFFE8CC80, BRASS_DARK = 0xFF3E2C10;

    private SchemeDepth() {}

    /** @param target the depth of the effect being steered for, or NaN; @param ghost where the hand would take it, or null */
    static void draw(GuiGraphics g, CauldronView v, int x0, int y0, int size, float target, Vec3 ghost) {
        float depth = v.depth(), eps = 0.05f * depth, mz = v.markerZ();
        boolean moved = ghost != null && Math.abs(ghost.z() - mz) > eps;
        if (Math.abs(mz) <= eps && !(Math.abs(target) > eps) && !moved) return;   // all at the surface: nothing to line up
        int tx = x0 - W - 2, ty = y0 + (size - H) / 2, cx = tx + W / 2;
        float zk = (BOTTOM - TOP - 6) / 2f / depth;
        g.blit(TUBE, tx, ty, 0f, 0f, W, H, W, H);
        g.drawManaged(() -> {
            if (!Float.isNaN(target)) {   // the band: brass round the glass, standing a pixel past each wall
                int by = y(ty, target, zk);
                g.fill(tx - 2, by - 1, tx + W + 2, by + 2, BRASS_DARK);
                g.fill(tx - 1, by, tx + W + 1, by + 1, BRASS_LIT);
            }
            if (moved) {   // the hollow bead: where the hand would take it
                int gy = y(ty, (float) ghost.z(), zk);
                g.fill(cx - 3, gy - 2, cx + 3, gy - 1, SchemeHand.GHOST);
                g.fill(cx - 3, gy + 1, cx + 3, gy + 2, SchemeHand.GHOST);
                g.fill(cx - 3, gy - 1, cx - 2, gy + 1, SchemeHand.GHOST);
                g.fill(cx + 2, gy - 1, cx + 3, gy + 1, SchemeHand.GHOST);
            }
            int by = y(ty, mz, zk);   // the brew: an ember bead
            g.fill(cx - 3, by - 2, cx + 3, by + 2, SchemeChart.EMBER_DARK);
            g.fill(cx - 2, by - 1, cx + 2, by + 1, SchemeChart.EMBER);
            g.fill(cx - 2, by - 1, cx - 1, by, SchemeChart.GLINT);
        });
    }

    private static int y(int ty, float z, float zk) {
        return Mth.clamp(Math.round(ty + SURFACE - z * zk), ty + TOP + 3, ty + BOTTOM - 3);
    }
}
