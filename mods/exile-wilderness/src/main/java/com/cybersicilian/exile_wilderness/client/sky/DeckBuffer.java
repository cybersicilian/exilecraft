package com.cybersicilian.exile_wilderness.client.sky;

import com.mojang.blaze3d.systems.RenderSystem;
import com.cybersicilian.exile_wilderness.client.gpu.DrawStats;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexBuffer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * One cloud mesh kept on the GPU, as vanilla keeps its clouds: built round an origin, uploaded once, then drawn every
 * frame moved by the camera's offset from that origin. {@link CloudDeck} rebuilds it only when what it shows changes
 * (at most once a tick, or every frame while lightning is lit), not on every frame. Render thread only.
 */
final class DeckBuffer {
    private final DrawStats stats = new DrawStats("cloud-deck");

    void close() {
        stats.close();
        if (buffer != null) buffer.close();
        buffer = null;
        empty = true;
    }

    private final Matrix4f view = new Matrix4f();
    private VertexBuffer buffer;
    private boolean empty = true;
    private double ox;
    private double oy;
    private double oz;

    /** Keeps {@code mesh} (null when there's nothing to draw), whose vertices are relative to (ox, oy, oz). */
    void upload(MeshData mesh, double ox, double oy, double oz) {
        this.ox = ox;
        this.oy = oy;
        this.oz = oz;
        if (mesh == null) {
            empty = true;
            return;
        }
        if (buffer == null) {
            buffer = new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
        }
        buffer.bind();
        if (DrawStats.enabled()) stats.uploaded(mesh.vertexBuffer().remaining());
        buffer.upload(mesh);
        VertexBuffer.unbind();
        empty = false;
    }

    /** Draws the kept mesh with the shader and state already set, as seen from {@code cam}. */
    void draw(Vec3 cam) {
        if (empty || buffer == null || RenderSystem.getShader() == null) {
            return;
        }
        view.set(RenderSystem.getModelViewMatrix())
                .translate((float) (ox - cam.x), (float) (oy - cam.y), (float) (oz - cam.z));
        buffer.bind();
        stats.begin();
        try {
            buffer.drawWithShader(view, RenderSystem.getProjectionMatrix(), RenderSystem.getShader());
        } finally {
            stats.end();
            VertexBuffer.unbind();
        }
    }
}
