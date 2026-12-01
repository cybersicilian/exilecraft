package com.cybersicilian.exile_portals_spike.client;

import com.cybersicilian.exile_portals_spike.ExilePortalsSpike;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * Meshes a far box with vanilla's block renderer into one static vertex buffer per chunk layer. Positions are
 * relative to the box's minimum corner ({@link #originX} ...). Fluids come out section-relative and are shifted.
 */
public final class FarMesh implements AutoCloseable {
    public final Map<RenderType, VertexBuffer> layers = new LinkedHashMap<>();
    public final int originX, originY, originZ;
    public int quads;
    public long buildNanos, bytes;
    /** The vertex format the buffers came out in: Iris swaps BLOCK for its extended terrain format while it renders. */
    public String format = "?";

    FarMesh(FarBox box) {
        long t0 = System.nanoTime();
        originX = box.open.minSx() << 4;
        originY = box.open.minSy() << 4;
        originZ = box.open.minSz() << 4;
        BlockRenderDispatcher dispatcher = Minecraft.getInstance().getBlockRenderer();
        Map<RenderType, ByteBufferBuilder> memory = new LinkedHashMap<>();
        Map<RenderType, BufferBuilder> builders = new LinkedHashMap<>();
        for (RenderType rt : RenderType.chunkBufferLayers()) {
            ByteBufferBuilder m = new ByteBufferBuilder(rt.bufferSize());
            memory.put(rt, m);
            builders.put(rt, new BufferBuilder(m, VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK));
        }
        RandomSource random = RandomSource.create();
        PoseStack pose = new PoseStack();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        ModelBlockRenderer.enableCaching();
        int sx = box.open.sx() << 4, sy = box.open.sy() << 4, sz = box.open.sz() << 4;
        for (int y = 0; y < sy; y++) {
            for (int z = 0; z < sz; z++) {
                for (int x = 0; x < sx; x++) {
                    pos.set(originX + x, originY + y, originZ + z);
                    BlockState state = box.getBlockState(pos);
                    if (state.isAir()) continue;
                    if (state.getRenderShape() == RenderShape.MODEL) {
                        BakedModel model = dispatcher.getBlockModel(state);
                        ModelData data = model.getModelData(box, pos, state, ModelData.EMPTY);
                        random.setSeed(state.getSeed(pos));
                        for (RenderType rt : model.getRenderTypes(state, random, data)) {
                            pose.pushPose();
                            pose.translate(x, y, z);
                            dispatcher.renderBatched(state, pos, box, pose, builders.get(rt), true, random, data, rt);
                            pose.popPose();
                        }
                    }
                    FluidState fluid = state.getFluidState();
                    if (!fluid.isEmpty()) {
                        RenderType rt = ItemBlockRenderTypes.getRenderLayer(fluid);
                        dispatcher.renderLiquid(pos.immutable(), box, new Shifted(builders.get(rt),
                                (pos.getX() & ~15) - originX, (pos.getY() & ~15) - originY, (pos.getZ() & ~15) - originZ), state, fluid);
                    }
                }
            }
        }
        ModelBlockRenderer.clearCache();
        for (Map.Entry<RenderType, BufferBuilder> e : builders.entrySet()) {
            MeshData mesh = e.getValue().build();
            if (mesh != null) {
                quads += mesh.drawState().vertexCount() / 4;
                format = mesh.drawState().format() + " (" + mesh.drawState().format().getVertexSize() + " B/vertex)";
                bytes += mesh.vertexBuffer().remaining();
                VertexBuffer vb = new VertexBuffer(VertexBuffer.Usage.STATIC);
                vb.bind();
                vb.upload(mesh);
                VertexBuffer.unbind();
                layers.put(e.getKey(), vb);
            }
        }
        memory.values().forEach(ByteBufferBuilder::close);
        buildNanos = System.nanoTime() - t0;
        ExilePortalsSpike.LOG.info("portalspike: meshed far box: {} quads in {} layers, {} KB, {} ms, format {}", quads, layers.size(),
                bytes / 1024, buildNanos / 1_000_000, format);
    }

    @Override
    public void close() {
        layers.values().forEach(VertexBuffer::close);
        layers.clear();
    }

    /** Shifts vertex positions (liquids are written relative to their section). */
    private record Shifted(VertexConsumer d, float dx, float dy, float dz) implements VertexConsumer {
        @Override public VertexConsumer addVertex(float x, float y, float z) { d.addVertex(x + dx, y + dy, z + dz); return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { d.setColor(r, g, b, a); return this; }
        @Override public VertexConsumer setUv(float u, float v) { d.setUv(u, v); return this; }
        @Override public VertexConsumer setUv1(int u, int v) { d.setUv1(u, v); return this; }
        @Override public VertexConsumer setUv2(int u, int v) { d.setUv2(u, v); return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { d.setNormal(x, y, z); return this; }
    }
}
