package com.cybersicilian.exile_core.storage.client;

import com.cybersicilian.exile_core.ExileCore;
import java.util.ArrayList;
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
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.jetbrains.annotations.Nullable;

/** Six shared meshes, each culled by the side it belongs to. No per-frame renderer or chunk loads on mesh workers. */
public final class BookcaseModel extends BakedModelWrapper<BakedModel> {
    private static final ModelProperty<Integer> MASK = new ModelProperty<>();
    private static final Map<Long, Map<Long, Integer>> VISIBLE = new ConcurrentHashMap<>();
    private static final List<ModelResourceLocation> BOOKS = IntStream.range(0, 6).mapToObj(i ->
            ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "block/bookcase/slot_" + i))).toList();

    private BookcaseModel(BakedModel original) { super(original); }

    public static void init(IEventBus modBus) {
        modBus.addListener((ModelEvent.RegisterAdditional e) -> BOOKS.forEach(e::register));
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
            if (e.getLevel().isClientSide()) VISIBLE.clear();
        });
    }

    /** Also called as each model bakes under ModernFix. Only the simple, property-free cases use these overlays. */
    public static BakedModel wrap(ModelResourceLocation key, BakedModel model) {
        if (model == null || model instanceof BookcaseModel || !key.variant().isEmpty()) return model;
        String path = key.id().getPath();
        return path.equals("bookshelf") || path.endsWith("_bookshelf") ? new BookcaseModel(model) : model;
    }

    public static void replace(ChunkPos chunk, Map<Long, Integer> masks) {
        Map<Long, Integer> old = masks.isEmpty() ? VISIBLE.remove(chunk.toLong()) : VISIBLE.put(chunk.toLong(), Map.copyOf(masks));
        if (old != null) old.forEach((pos, mask) -> {
            if (!mask.equals(masks.get(pos))) redraw(pos);
        });
        for (long pos : masks.keySet()) if (old == null || !old.containsKey(pos)) redraw(pos);
    }

    private static void redraw(long pos) {
        int x = BlockPos.getX(pos), y = BlockPos.getY(pos), z = BlockPos.getZ(pos);
        Minecraft.getInstance().levelRenderer.setBlocksDirty(x, y, z, x, y, z);
    }

    @Override public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        ModelData base = super.getModelData(level, pos, state, data);
        var chunk = VISIBLE.get(ChunkPos.asLong(pos));
        Integer mask = chunk == null ? null : chunk.get(pos.asLong());
        return mask == null ? base : base.derive().with(MASK, mask).build();
    }

    @Override public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand,
            ModelData data, @Nullable RenderType renderType) {
        var base = super.getQuads(state, side, rand, data, renderType);
        Integer mask = data.get(MASK);
        if (mask == null || side == null || !side.getAxis().isHorizontal()) return base;
        int row = (mask >>> (6 * side.get2DDataValue())) & 63;
        if (row == 0) return base;
        var out = new ArrayList<>(base);
        var models = Minecraft.getInstance().getModelManager();
        for (; row != 0; row &= row - 1) {
            BakedModel book = models.getModel(BOOKS.get(Integer.numberOfTrailingZeros(row)));
            out.addAll(book.getQuads(state, side, rand, ModelData.EMPTY, renderType));
        }
        return out;
    }
}
