package io.github.stainlessstasis.manifold.port.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.function.Consumer;

/**
 * 1.21.1 port (FORK.md): NeoForge 26.1's {@code SubmitCustomGeometryEvent}, built from 1.21.1's
 * {@link RenderLevelStageEvent} after translucent blocks. Handlers keep upstream's signature; subscribe to the stage
 * event and pass the handler to {@link #dispatch}.
 */
public final class SubmitCustomGeometryEvent {
    private final PoseStack poseStack;
    private final GeometryCollector collector;

    private SubmitCustomGeometryEvent(PoseStack poseStack, GeometryCollector collector) {
        this.poseStack = poseStack;
        this.collector = collector;
    }

    public PoseStack getPoseStack() { return poseStack; }
    public GeometryCollector getSubmitNodeCollector() { return collector; }

    public static void dispatch(RenderLevelStageEvent event, Consumer<SubmitCustomGeometryEvent> handler) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        handler.accept(new SubmitCustomGeometryEvent(event.getPoseStack(), new GeometryCollector(buffers)));
        buffers.endBatch();
    }
}
