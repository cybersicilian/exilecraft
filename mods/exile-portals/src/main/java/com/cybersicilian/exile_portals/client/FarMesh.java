package com.cybersicilian.exile_portals.client;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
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
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * The far box as one static mesh per section, built with vanilla's block renderer. Only blocks on the visible side of
 * the far plane are meshed (the far box is culled to the view through the window). Remeshing is per section: a block
 * change dirties its section and the neighbours it touches, and {@link #update} rebuilds a few each frame. Meshes are
 * built inside the level renderer's frame, so a shader pack that swaps the vertex format sees the build.
 */
final class FarMesh implements AutoCloseable {
    /** A section's vertex buffers, positions relative to its own corner. */
    static final class Section implements AutoCloseable {
        final Map<RenderType, VertexBuffer> layers = new LinkedHashMap<>();
        final int ox, oy, oz;

        Section(int ox, int oy, int oz) {
            this.ox = ox;
            this.oy = oy;
            this.oz = oz;
        }

        @Override
        public void close() {
            layers.values().forEach(VertexBuffer::close);
            layers.clear();
        }
    }

    private final FarBox box;
    private final Vec3 farCenter, view;
    private final Section[] built;
    private final boolean[] dirty;
    private int dirtyCount;
    private boolean shown;

    FarMesh(FarBox box, Vec3 farCenter, Vec3 view) {
        this.box = box;
        this.farCenter = farCenter;
        this.view = view;
        int n = box.open.plan().sectionCount();
        built = new Section[n];
        dirty = new boolean[n];
        markAll();
    }

    void markAll() {
        for (int i = 0; i < dirty.length; i++) dirty[i] = true;
        dirtyCount = dirty.length;
    }

    /** A block at {@code pos} changed: its section and any section next to it. */
    void markBlock(BlockPos pos) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    int i = box.index((pos.getX() + dx) >> 4, (pos.getY() + dy) >> 4, (pos.getZ() + dz) >> 4);
                    if (i >= 0 && !dirty[i]) {
                        dirty[i] = true;
                        dirtyCount++;
                    }
                }
            }
        }
    }

    /**
     * The light of section ({@code sx}, {@code sy}, {@code sz}) changed: it and the six sections it touches, whose
     * border faces and smooth lighting read its light.
     */
    void markSection(int sx, int sy, int sz) {
        int[][] around = {{0, 0, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
        for (int[] d : around) {
            int i = box.index(sx + d[0], sy + d[1], sz + d[2]);
            if (i >= 0 && !dirty[i]) {
                dirty[i] = true;
                dirtyCount++;
            }
        }
    }

    boolean ready() {
        return dirtyCount == 0;
    }

    /**
     * Whether the whole box has been meshed at least once. From then on the window stays drawn while changed sections
     * are rebuilt a few a frame (each keeps its old mesh until its new one is up), so a far torch or a relit section
     * does not blink the window out.
     */
    boolean shown() {
        return shown;
    }

    Iterable<Section> sections() {
        return java.util.Arrays.stream(built).filter(java.util.Objects::nonNull).toList();
    }

    /** Rebuilds dirty sections until {@code budgetNanos} have passed (at least one if any is dirty). */
    void update(long budgetNanos) {
        if (dirtyCount == 0 || !box.complete()) return;
        long end = System.nanoTime() + budgetNanos;
        for (int i = 0; i < dirty.length && dirtyCount > 0; i++) {
            if (!dirty[i]) continue;
            if (built[i] != null) built[i].close();
            built[i] = build(i);
            dirty[i] = false;
            dirtyCount--;
            if (dirtyCount == 0) shown = true;
            if (System.nanoTime() > end) return;
        }
    }

    private Section build(int index) {
        var plan = box.open.plan();
        int sx = plan.sx(), sz = plan.sz();
        int x = index % sx, z = (index / sx) % sz, y = index / (sx * sz);
        Section out = new Section((plan.minSx() + x) << 4, (plan.minSy() + y) << 4, (plan.minSz() + z) << 4);
        BlockRenderDispatcher dispatcher = Minecraft.getInstance().getBlockRenderer();
        Map<RenderType, ByteBufferBuilder> memory = new LinkedHashMap<>();
        Map<RenderType, BufferBuilder> builders = new LinkedHashMap<>();
        RandomSource random = RandomSource.create();
        PoseStack pose = new PoseStack();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        ModelBlockRenderer.enableCaching();
        for (int ly = 0; ly < 16; ly++) {
            for (int lz = 0; lz < 16; lz++) {
                for (int lx = 0; lx < 16; lx++) {
                    pos.set(out.ox + lx, out.oy + ly, out.oz + lz);
                    BlockState state = box.getBlockState(pos);
                    if (state.isAir() || !visibleSide(pos)) continue;
                    if (state.getRenderShape() == RenderShape.MODEL) {
                        BakedModel model = dispatcher.getBlockModel(state);
                        ModelData data = model.getModelData(box, pos, state, ModelData.EMPTY);
                        random.setSeed(state.getSeed(pos));
                        for (RenderType rt : model.getRenderTypes(state, random, data)) {
                            pose.pushPose();
                            pose.translate(lx, ly, lz);
                            dispatcher.renderBatched(state, pos, box, pose, builder(rt, memory, builders), true, random, data, rt);
                            pose.popPose();
                        }
                    }
                    FluidState fluid = state.getFluidState();
                    if (!fluid.isEmpty()) {
                        // Fluids come out section-relative already: no shift needed.
                        RenderType rt = ItemBlockRenderTypes.getRenderLayer(fluid);
                        dispatcher.renderLiquid(pos.immutable(), box, builder(rt, memory, builders), state, fluid);
                    }
                }
            }
        }
        ModelBlockRenderer.clearCache();
        for (Map.Entry<RenderType, BufferBuilder> e : builders.entrySet()) {
            MeshData mesh = e.getValue().build();
            if (mesh == null) continue;
            VertexBuffer vb = new VertexBuffer(VertexBuffer.Usage.STATIC);
            vb.bind();
            vb.upload(mesh);
            VertexBuffer.unbind();
            out.layers.put(e.getKey(), vb);
        }
        memory.values().forEach(ByteBufferBuilder::close);
        return out;
    }

    private static BufferBuilder builder(RenderType rt, Map<RenderType, ByteBufferBuilder> memory, Map<RenderType, BufferBuilder> builders) {
        return builders.computeIfAbsent(rt, k -> {
            ByteBufferBuilder m = new ByteBufferBuilder(1 << 16);
            memory.put(k, m);
            return new BufferBuilder(m, VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK);
        });
    }

    /** Whether the block's centre is on the side of the far plane that the window shows. */
    private boolean visibleSide(BlockPos p) {
        return (p.getX() + 0.5 - farCenter.x) * view.x + (p.getY() + 0.5 - farCenter.y) * view.y
                + (p.getZ() + 0.5 - farCenter.z) * view.z > 0;
    }

    @Override
    public void close() {
        for (Section s : built) {
            if (s != null) s.close();
        }
    }
}
