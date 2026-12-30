package com.cybersicilian.exile_command.client;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Shares corner heights between neighbours and batches the whole map into the GUI colour pass. */
final class ZoneLayer {
    private final int width, height;
    private final Long2IntOpenHashMap heights = new Long2IntOpenHashMap();
    final ZoneMesh mesh;

    ZoneLayer(GuiGraphics g, int w, int h) {
        width = w;
        height = h;
        heights.defaultReturnValue(Integer.MAX_VALUE);
        mesh = new ZoneMesh(w, h, this::corner, batch(g));
    }

    static void seal(GuiGraphics g, ZoneMark mark, int cx, int cy) {
        var q = batch(g);
        mark.draw((x, y, r, b, tint) -> q.put(x, y, x, b, r, b, r, y, tint), cx, cy);
        g.flush();
    }

    private static ZoneMesh.Quads batch(GuiGraphics g) {
        var out = g.bufferSource().getBuffer(RenderType.gui());
        var m = g.pose().last().pose();
        return (ax, ay, bx, by, cx, cy, dx, dy, color) -> {
            out.addVertex(m, (float) ax, (float) ay, 0).setColor(color);
            out.addVertex(m, (float) bx, (float) by, 0).setColor(color);
            out.addVertex(m, (float) cx, (float) cy, 0).setColor(color);
            out.addVertex(m, (float) dx, (float) dy, 0).setColor(color);
        };
    }

    private int ground(int x, int z) {
        long k = (long) x << 32 | z & 0xffffffffL;
        int y = heights.get(k);
        if (y != Integer.MAX_VALUE) return y;
        var level = Minecraft.getInstance().level;
        if (level == null || !level.hasChunk(x >> 4, z >> 4)) return Integer.MAX_VALUE;
        y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        heights.put(k, y);
        return y;
    }

    private ZoneMesh.Point corner(int x, int z) {
        // A trunk or a fence in one column should not pull the line up to its tip.
        int y = Math.min(Math.min(ground(x, z), ground(x - 1, z)), Math.min(ground(x, z - 1), ground(x - 1, z - 1)));
        if (y == Integer.MAX_VALUE) return null;
        var p = TacticalView.project(new Vec3(x, y + 0.08, z), width, height);
        return p == null ? null : new ZoneMesh.Point(p[0], p[1]);
    }

    void road(BlockPos a, BlockPos b, int color) {
        mesh.preview(mesh.centre(a.getX(), a.getZ()), mesh.centre(b.getX(), b.getZ()), color);
    }

    void box(BlockPos a, BlockPos b, int color) {
        int x0 = Math.min(a.getX(), b.getX()), x1 = Math.max(a.getX(), b.getX()) + 1;
        int z0 = Math.min(a.getZ(), b.getZ()), z1 = Math.max(a.getZ(), b.getZ()) + 1;
        var nw = corner(x0, z0);
        var ne = corner(x1, z0);
        var sw = corner(x0, z1);
        var se = corner(x1, z1);
        mesh.preview(nw, ne, color);
        mesh.preview(ne, se, color);
        mesh.preview(se, sw, color);
        mesh.preview(sw, nw, color);
    }
}
