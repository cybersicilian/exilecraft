package com.cybersicilian.exile_portals_spike.client;

import com.cybersicilian.exile_portals_spike.ExilePortalsSpike;
import com.cybersicilian.exile_portals_spike.net.SpikePayloads;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;

/**
 * The one window's far box and mesh, kept across level changes (a crossing keeps drawing it on the far side).
 * Meshing happens on the render thread when the last section arrives and again after deltas.
 */
public final class FarBoxes {
    static FarBox box;
    static FarMesh mesh;
    static boolean dirty;
    static long deltaArrived;
    /** For the driver: the last delta's arrival to its mesh being drawn, in ms. */
    public static double lastDeltaMs = -1;
    public static long sectionBytes;

    private FarBoxes() {}

    /** Rebuilds the mesh on the next frame (inside world rendering, so a shader pack sees the build). */
    public static void remesh() { dirty = true; }

    public static void open(SpikePayloads.Open p) {
        if (mesh != null) mesh.close();
        mesh = null;
        box = new FarBox(p);
        sectionBytes = 0;
        ExilePortalsSpike.LOG.info("portalspike: window {} opens onto {} ({} sections)", p.id(), p.farDim().location(), p.sectionCount());
    }

    public static void section(SpikePayloads.Section s) {
        if (box == null || box.open.id() != s.id()) return;
        box.accept(s);
        sectionBytes += s.states().length + s.sky().length + s.block().length;
        if (box.complete()) dirty = true;
    }

    public static void delta(SpikePayloads.Delta d) {
        if (box == null || box.open.id() != d.id()) return;
        for (int i = 0; i < d.positions().length; i++) box.set(BlockPos.of(d.positions()[i]), Block.stateById(d.states()[i]));
        dirty = true;
        deltaArrived = System.nanoTime();
    }

    /** The mesh to draw this frame, rebuilt first if the box changed. */
    static FarMesh mesh() {
        if (dirty && box != null && box.complete()) {
            dirty = false;
            if (mesh != null) mesh.close();
            mesh = new FarMesh(box);
            if (deltaArrived != 0) {
                lastDeltaMs = (System.nanoTime() - deltaArrived) / 1e6;
                deltaArrived = 0;
            }
        }
        return mesh;
    }

    public static FarMesh currentMesh() { return mesh; }

    public static FarBox currentBox() { return box; }
}
