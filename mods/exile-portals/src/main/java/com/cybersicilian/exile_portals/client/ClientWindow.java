package com.cybersicilian.exile_portals.client;

import com.cybersicilian.exile_portals.net.Payloads;
import com.cybersicilian.exile_portals.window.Window;

/** A window the server has opened for this player: its far box, and the mesh drawn from it. */
final class ClientWindow implements AutoCloseable {
    final Window window;
    final FarBox box;
    final FarMesh mesh;

    ClientWindow(Payloads.Open open) {
        this.window = open.window();
        this.box = new FarBox(open);
        this.mesh = new FarMesh(box, window.farCenter(), window.farView());
    }

    boolean drawable() {
        return box.complete() && mesh.ready();
    }

    @Override
    public void close() {
        mesh.close();
    }
}
