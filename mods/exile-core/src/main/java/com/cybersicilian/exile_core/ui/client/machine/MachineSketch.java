package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.dusk.DuskArt.opaque;

import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;

/**
 * The engraving on a formed machine's face. Project the same *rotated* blocks the client already has
 * for unforming. A layer in the distant corner is stamped first, so the nearer faces obscure it.
 * Keep only a 32-pixel ink mask once the screen opens, even on a gantry with thousands of blocks.
 */
final class MachineSketch {
    static final int SIZE = 32, SPACE = SIZE + 5;
    private final int[][] ink = new int[9][SIZE];
    private final int[] palette;
    private final BlockPos origin;
    private final float scale, left, top;

    @Nullable
    static MachineSketch of(@Nullable Minecraft mc, MachinePanel panel) {
        if (mc == null || mc.level == null || !mc.level.isLoaded(panel.at())
                || !(mc.level.getBlockEntity(panel.at()) instanceof FormedMasterBlockEntity be)
                || be.originals().size() < 2) return null;
        return new MachineSketch(panel, be.originals().keySet());
    }

    MachineSketch(MachinePanel panel, Collection<BlockPos> offsets) {
        origin = panel.at();
        var metal = MachinePlate.material(panel.era());
        palette = new int[]{0, opaque(Dusk.SLOT_EDGE), opaque(metal.rim()), opaque(metal.face()),
                opaque(metal.accent()), opaque(Dusk.SLOT), DuskArt.argb(metal.rim(), 180),
                DuskArt.argb(metal.face(), 180), DuskArt.argb(metal.accent(), 180)};
        var blocks = new ArrayList<>(offsets);
        blocks.sort(Comparator.comparingInt(p -> p.getX() + p.getY() + p.getZ()));
        float minX = 0, maxX = 0, minY = 0, maxY = 0;
        // Include projecting attachments in the view without turning empty sockets into extra blocks.
        var bounds = new ArrayList<>(blocks);
        for (var port : panel.ports()) bounds.add(port.at().subtract(origin));
        for (var p : bounds) {
            minX = Math.min(minX, across(p));
            maxX = Math.max(maxX, across(p));
            minY = Math.min(minY, down(p));
            maxY = Math.max(maxY, down(p));
        }
        scale = (SIZE - 5) / (Math.max(maxX - minX, maxY - minY) + 2);
        left = SIZE / 2f - (minX + maxX) * scale / 2;
        top = SIZE / 2f - (minY + maxY) * scale / 2;
        byte[] stamp = new byte[SIZE * SIZE];
        for (var p : blocks) {
            boolean alternate = ((p.getX() + p.getY() + p.getZ()) & 1) != 0;
            cube(stamp, left + across(p) * scale, top + down(p) * scale, alternate);
        }
        for (int y = 0; y < SIZE; y++) for (int x = 0; x < SIZE; x++) {
            int shade = stamp[y * SIZE + x];
            if (shade != 0) ink[shade][y] |= 1 << x;
        }
    }

    // Looking down from the southeast. East runs down-right and south runs down-left.
    private static int across(BlockPos p) { return p.getX() - p.getZ(); }
    private static float down(BlockPos p) { return (p.getX() + p.getZ()) * 0.5f - p.getY(); }

    private void cube(byte[] image, float cx, float cy, boolean alternate) {
        if (scale < 1) {
            image[(int) cy * SIZE + (int) cx] = 3;
            return;
        }
        for (int x = (int) (cx - scale); x < cx + scale; x++) {
            float du = Math.abs(x + 0.5f - cx);
            if (du >= scale) continue;
            float height = scale - du * 0.5f;
            for (int y = (int) (cy - height); y < cy + height; y++) {
                float dv = y + 0.5f - cy;
                if (Math.abs(dv) >= height) continue;
                int shade = dv < -du * 0.5f ? 4 : x + 0.5f < cx ? 3 : 2;
                if (scale >= 3 && (height - Math.abs(dv) < 0.75f || scale - du < 0.6f)) shade = 5;
                if (scale >= 3 && Math.abs(dv + du * 0.5f) < 0.48f) shade = 1;
                // A one-pixel joint swallows small cells. Shade alternate courses at that scale instead.
                if (scale >= 1.6f && scale < 3 && alternate) shade += 4;
                image[y * SIZE + x] = (byte) shade;
            }
        }
    }

    void draw(GuiGraphics g, int x, int y, @Nullable BlockPos target) {
        for (int shade = 1; shade < ink.length; shade++)
            for (int row = 0; row < SIZE; row++) if (ink[shade][row] != 0)
                DuskArt.inkRow(g, x, y + row, ink[shade][row], palette[shade]);
        var d = target == null ? BlockPos.ZERO : target.subtract(origin);
        int u = (int) (left + across(d) * scale), v = (int) (top + down(d) * scale);
        // A remote crew station or a long-distance link need not be on this frame.
        if (u < 2 || u >= SIZE - 2 || v < 2 || v >= SIZE - 2) return;
        int px = x + u, py = y + v;
        DuskArt.diamond(g, px, py, 2, opaque(Dusk.EDGE));
        DuskArt.diamond(g, px, py, 1, opaque(target == null ? Dusk.GILT_HI : Dusk.TEXT));
        if (target != null) {
            int point = opaque(Dusk.GILT_HI);
            g.fill(px - 4, py, px - 2, py + 1, point);
            g.fill(px + 3, py, px + 5, py + 1, point);
            g.fill(px, py - 4, px + 1, py - 2, point);
            g.fill(px, py + 3, px + 1, py + 5, point);
        }
    }
}
