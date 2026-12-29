package com.cybersicilian.exile_core.storage.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.storage.BookBinding;
import com.cybersicilian.exile_core.storage.Bookcases;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.IQuadTransformer;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.jetbrains.annotations.Nullable;

/** Shared book meshes, each culled by the side it belongs to. No per-frame renderer or chunk loads on mesh workers. */
public final class BookcaseModel extends BakedModelWrapper<BakedModel> {
    private static final ModelProperty<byte[]> HAND = new ModelProperty<>();
    private static final Map<Long, Map<Long, byte[]>> VISIBLE = new ConcurrentHashMap<>();
    private static final List<ModelResourceLocation> BINDINGS = IntStream.range(0, BookBinding.COUNT)
            .mapToObj(i -> ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(
                    ExileCore.MODID, "block/bookcase/binding_" + i))).toList();

    private record Placement(boolean chiseled, Direction side, int slot, int style) {}
    private static final Map<Placement, Mesh> PLACED = new ConcurrentHashMap<>();

    private BookcaseModel(BakedModel original) { super(original); }

    public static void init(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener(BookTitle::project);
        NeoForge.EVENT_BUS.addListener(BookTitle::draw);
        modBus.addListener((ModelEvent.RegisterAdditional e) -> BINDINGS.forEach(e::register));
        modBus.addListener((ModelEvent.BakingCompleted e) -> PLACED.clear());
        modBus.addListener((ModelEvent.ModifyBakingResult e) -> {
            var models = e.getModels();
            if (!models.getClass().getName().startsWith("org.embeddedt.modernfix.")) models.replaceAll(BookcaseModel::wrap);
        });
        NeoForge.EVENT_BUS.addListener((ChunkEvent.Load e) -> {
            // The server can resend a chunk in place, with no initial payload for an empty case.
            if (e.getLevel().isClientSide() && e.getChunk() instanceof net.minecraft.world.level.chunk.LevelChunk chunk) {
                VISIBLE.remove(chunk.getPos().toLong());
                var type = com.cybersicilian.exile_core.data.ExileAttachments.BOOKCASES.get();
                if (chunk.hasData(type)) chunk.removeData(type);
            }
        });
        NeoForge.EVENT_BUS.addListener((ChunkEvent.Unload e) -> {
            if (e.getLevel().isClientSide()) VISIBLE.remove(e.getChunk().getPos().toLong());
        });
        NeoForge.EVENT_BUS.addListener((LevelEvent.Unload e) -> {
            if (e.getLevel().isClientSide()) {
                VISIBLE.clear();
                BookTitle.clear();
            }
        });
    }

    /** Also called as each model bakes under ModernFix. Keep the original multipart model for the native positions. */
    public static BakedModel wrap(ModelResourceLocation key, BakedModel model) {
        if (model == null || model instanceof BookcaseModel) return model;
        if (key.id().equals(ResourceLocation.withDefaultNamespace("chiseled_bookshelf")) && key.variant().contains("facing=")) {
            return new BookcaseModel(model);
        }
        if (!key.variant().isEmpty()) return model;
        String path = key.id().getPath();
        return path.equals("bookshelf") || path.endsWith("_bookshelf") ? new BookcaseModel(model) : model;
    }

    public static void replace(ChunkPos chunk, Map<Long, byte[]> bindings) {
        // Each sync decodes fresh arrays. Published arrays are never changed on a mesh worker.
        Map<Long, byte[]> old = bindings.isEmpty() ? VISIBLE.remove(chunk.toLong()) : VISIBLE.put(chunk.toLong(), Map.copyOf(bindings));
        if (old != null) old.forEach((pos, previous) -> {
            if (!Arrays.equals(previous, bindings.get(pos))) redraw(pos);
        });
        for (long pos : bindings.keySet()) if (old == null || !old.containsKey(pos)) redraw(pos);
    }

    private static void redraw(long pos) {
        int x = BlockPos.getX(pos), y = BlockPos.getY(pos), z = BlockPos.getZ(pos);
        Minecraft.getInstance().levelRenderer.setBlocksDirty(x, y, z, x, y, z);
    }

    @Override public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        ModelData base = super.getModelData(level, pos, state, data);
        var chunk = VISIBLE.get(ChunkPos.asLong(pos));
        byte[] hand = chunk == null ? null : chunk.get(pos.asLong());
        byte[] nativeBooks = data.get(Bookcases.NATIVE_BINDINGS);
        if (hand == null && nativeBooks == null) return base;
        var builder = base.derive();
        if (hand != null) builder.with(HAND, hand);
        if (nativeBooks != null) builder.with(Bookcases.NATIVE_BINDINGS, nativeBooks);
        return builder.build();
    }

    @Override public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand,
            ModelData data, @Nullable RenderType renderType) {
        var base = super.getQuads(state, side, rand, data, renderType);
        if (state == null || side == null || !side.getAxis().isHorizontal()) return base;
        boolean chiseled = state.is(Blocks.CHISELED_BOOKSHELF);
        if (chiseled && state.getValue(HorizontalDirectionalBlock.FACING) != side) return base;
        byte[] hand = data.get(HAND), nativeBooks = data.get(Bookcases.NATIVE_BINDINGS);
        if (hand == null && nativeBooks == null) return base;
        int start = chiseled ? 0 : Bookcases.PER_FACE * side.get2DDataValue();
        int count = chiseled ? 2 * Bookcases.CHISELED_COLUMNS : Bookcases.PER_FACE;
        List<BakedQuad> result = null;
        for (int i = 0; i < count; i++) {
            boolean nativeSlot = chiseled && Bookcases.nativeSlot(i);
            byte[] source = nativeSlot ? nativeBooks : hand;
            int index = nativeSlot ? i / 3 : start + i;
            if (source == null || index >= source.length) continue;
            int style = source[index];
            if (style <= 0 || style > BookBinding.COUNT) continue;
            if (result == null) result = new ArrayList<>(base);
            result.addAll(PLACED.computeIfAbsent(new Placement(chiseled, side, i, style), BookcaseModel::place).quads);
        }
        return result == null ? base : result;
    }

    private record Mesh(List<BakedQuad> quads, @Nullable Vec3 top) {}

    /** Read exactly the binding used by the mesh, including native chiseled slots. */
    @Nullable static Vec3 spineTop(BlockPos pos, Direction side, int index, boolean chiseled) {
        byte[] source;
        int slot;
        if (chiseled && Bookcases.nativeSlot(index)) {
            var entity = Minecraft.getInstance().level.getBlockEntity(pos);
            source = entity == null ? null : entity.getModelData().get(Bookcases.NATIVE_BINDINGS);
            slot = index / 3;
        } else {
            var chunk = VISIBLE.get(ChunkPos.asLong(pos));
            source = chunk == null ? null : chunk.get(pos.asLong());
            slot = index;
        }
        if (source == null || slot >= source.length || source[slot] <= 0 || source[slot] > BookBinding.COUNT) return null;
        var key = new Placement(chiseled, side, chiseled ? index : index % Bookcases.PER_FACE, source[slot]);
        return PLACED.computeIfAbsent(key, BookcaseModel::place).top;
    }

    /** The mesh stands at the centre of the bottom board. Translate only, including its page edges and foil. */
    private static Mesh place(Placement p) {
        int columns = p.chiseled ? Bookcases.CHISELED_COLUMNS : Bookcases.PLAIN_COLUMNS;
        float across = ((columns - 1) * .5f - p.slot % columns) * (p.chiseled ? 1.5f : 1.25f) / 16;
        float up = p.slot < columns ? 7.5f / 16 : 0;
        Direction left = p.side.getClockWise();
        var model = Minecraft.getInstance().getModelManager().getModel(BINDINGS.get(p.style - 1));
        var faces = model.getQuads(null, p.side, RandomSource.create(0L), ModelData.EMPTY, null);
        var quads = faces.stream().map(q -> shift(q, across * left.getStepX(), up, across * left.getStepZ())).toList();
        // The highest outward-facing quad is the spine. Anchor the label to its upper edge.
        Vec3 top = null;
        for (var quad : quads) {
            if (quad.getDirection() != p.side) continue;
            int[] v = quad.getVertices();
            double x = 0, y = 0, z = 0;
            for (int i = IQuadTransformer.POSITION; i < v.length; i += IQuadTransformer.STRIDE) {
                x += Float.intBitsToFloat(v[i]);
                y = Math.max(y, Float.intBitsToFloat(v[i + 1]));
                z += Float.intBitsToFloat(v[i + 2]);
            }
            if (top == null || y > top.y) top = new Vec3(x / 4, y, z / 4);
        }
        return new Mesh(quads, top);
    }

    private static BakedQuad shift(BakedQuad quad, float dx, float dy, float dz) {
        int[] vertices = quad.getVertices().clone();
        for (int i = IQuadTransformer.POSITION; i < vertices.length; i += IQuadTransformer.STRIDE) {
            vertices[i] = Float.floatToRawIntBits(Float.intBitsToFloat(vertices[i]) + dx);
            vertices[i+1] = Float.floatToRawIntBits(Float.intBitsToFloat(vertices[i+1]) + dy);
            vertices[i+2] = Float.floatToRawIntBits(Float.intBitsToFloat(vertices[i+2]) + dz);
        }
        return new BakedQuad(vertices, quad.getTintIndex(), quad.getDirection(), quad.getSprite(),
                quad.isShade(), quad.hasAmbientOcclusion());
    }
}
