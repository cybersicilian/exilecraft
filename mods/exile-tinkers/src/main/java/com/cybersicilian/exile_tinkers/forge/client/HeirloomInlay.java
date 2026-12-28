package com.cybersicilian.exile_tinkers.forge.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.pipeline.QuadBakingVertexConsumer;
import org.jetbrains.annotations.Nullable;

/** Fit the inherited jewel to the actual material layers, including perspective swaps and carved-out pixels. */
final class HeirloomInlay extends BakedModelWrapper<BakedModel> {
    private static final ResourceLocation WHITE = ResourceLocation.fromNamespaceAndPath("neoforge", "white");
    private final GearEtching style;
    private final Cache cache;
    private final boolean gui;

    HeirloomInlay(BakedModel model, GearEtching style, Cache cache, boolean gui) {
        super(model);
        this.style = style;
        this.cache = cache;
        this.gui = gui;
    }

    @Override
    public BakedModel applyTransform(ItemDisplayContext context, PoseStack pose, boolean leftHand) {
        BakedModel view = originalModel.applyTransform(context, pose, leftHand);
        boolean inventory = context == ItemDisplayContext.GUI;
        if (inventory) cache.badge(style.item(), view.isCustomRenderer());
        return view == originalModel && gui == inventory ? this : new HeirloomInlay(view, style, cache, inventory);
    }

    @Override
    public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) {
        List<BakedModel> passes = originalModel.getRenderPasses(stack, fabulous);
        List<BakedModel> decorated = passes.isEmpty() ? passes : cache.resolve(passes, style);
        if (gui) cache.badge(style.item(), decorated.size() == passes.size());
        return decorated;
    }

    private record Key(List<BakedModel> passes, GearEtching style) {}

    /** Owned by one model bake. Preserve all original render types and append one un-tinted layer. */
    static final class Cache {
        private final Set<String> badges = new HashSet<>();
        private final Map<GearEtching, int[]> stamps = new LinkedHashMap<>(16, 0.75F, true) {
            @Override protected boolean removeEldestEntry(Map.Entry<GearEtching, int[]> eldest) {
                return size() > 128;
            }
        };

        void badge(String id, boolean needed) {
            if (needed) badges.add(id);
            else badges.remove(id);
        }

        boolean needsBadge(String id) { return badges.contains(id); }

        int[] seal(GearEtching style) { return stamps.computeIfAbsent(style, GearEtching::badge); }

        private final Map<Key, List<BakedModel>> models = new LinkedHashMap<>(16, 0.75f, true) {
            @Override protected boolean removeEldestEntry(Map.Entry<Key, List<BakedModel>> eldest) {
                return size() > 128;
            }
        };

        synchronized List<BakedModel> resolve(List<BakedModel> passes, GearEtching style) {
            return models.computeIfAbsent(new Key(List.copyOf(passes), style), HeirloomInlay::bake);
        }
    }

    private static List<BakedModel> bake(Key key) {
        List<BakedQuad> faces = new ArrayList<>();
        int n = 16;
        for (BakedModel pass : key.passes) {
            for (BakedQuad q : pass.getQuads(null, null, RandomSource.create(42))) {
                if (q.getDirection().getAxis() != Direction.Axis.Z) continue;
                faces.add(q);
                n = Math.max(n, Math.min(32, q.getSprite().contents().width()));
            }
        }
        float[] front = new float[n * n], back = new float[n * n];
        Arrays.fill(front, Float.NEGATIVE_INFINITY);
        Arrays.fill(back, Float.POSITIVE_INFINITY);
        for (BakedQuad q : faces) sample(q, n, front, back);
        boolean[] mask = new boolean[n * n];
        for (int i = 0; i < mask.length; i++) mask[i] = Float.isFinite(front[i]) || Float.isFinite(back[i]);
        int[] ink = key.style.inlay(mask, n);
        TextureAtlasSprite white = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(WHITE);
        List<BakedQuad> cells = new ArrayList<>();
        for (int i = 0; i < ink.length; i++) {
            if (ink[i] == 0) continue;
            if (Float.isFinite(front[i])) cells.add(cell(white, n, i, front[i], 1, ink[i]));
            if (Float.isFinite(back[i])) cells.add(cell(white, n, i, back[i], -1, ink[i]));
        }
        if (cells.isEmpty()) return key.passes;
        List<BakedModel> result = new ArrayList<>(key.passes);
        result.add(new BakedModelWrapper<BakedModel>(key.passes.getFirst()) {
            @Override public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side,
                                                       RandomSource rand) {
                return side == null ? cells : List.of();
            }
        });
        return List.copyOf(result);
    }

    // Map model-space pixel centres back to actual atlas UVs. A carved face can be just one pixel wide.
    private static void sample(BakedQuad q, int n, float[] front, float[] back) {
        int[] data = q.getVertices();
        int stride = data.length / 4;
        float x0 = value(data, 0), y0 = value(data, 1);
        float ax = value(data, stride) - x0, ay = value(data, stride + 1) - y0;
        float bx = value(data, 3 * stride) - x0, by = value(data, 3 * stride + 1) - y0;
        float det = ax * by - ay * bx;
        if (Math.abs(det) < 1e-7f) return;
        TextureAtlasSprite sprite = q.getSprite();
        int w = sprite.contents().width(), h = sprite.contents().height();
        boolean outward = q.getDirection() == Direction.SOUTH;
        for (int y = 0; y < n; y++) {
            float dy = 1 - (y + .5f) / n - y0;
            for (int x = 0; x < n; x++) {
                float dx = (x + .5f) / n - x0;
                float a = (dx * by - dy * bx) / det, b = (dy * ax - dx * ay) / det;
                if (a < 0 || a > 1 || b < 0 || b > 1) continue;
                float u = (interpolate(data, stride, 4, a, b) - sprite.getU0()) / (sprite.getU1() - sprite.getU0());
                float v = (interpolate(data, stride, 5, a, b) - sprite.getV0()) / (sprite.getV1() - sprite.getV0());
                if (sprite.contents().isTransparent(0, Math.clamp((int) (u * w), 0, w - 1),
                        Math.clamp((int) (v * h), 0, h - 1))) continue;
                float z = interpolate(data, stride, 2, a, b);
                int i = y * n + x;
                if (outward) front[i] = Math.max(front[i], z);
                else back[i] = Math.min(back[i], z);
            }
        }
    }

    private static float value(int[] data, int offset) {
        return Float.intBitsToFloat(data[offset]);
    }

    private static float interpolate(int[] data, int stride, int index, float a, float b) {
        float origin = value(data, index);
        return origin + a * (value(data, stride + index) - origin) + b * (value(data, 3 * stride + index) - origin);
    }

    private static BakedQuad cell(TextureAtlasSprite white, int n, int i, float z, int normal, int ink) {
        var quad = new QuadBakingVertexConsumer();
        quad.setSprite(white);
        quad.setDirection(normal > 0 ? Direction.SOUTH : Direction.NORTH);
        quad.setTintIndex(-1);
        for (int k = 0; k < 4; k++) {
            int x = i % n + (k == 1 || k == 2 ? 1 : 0);
            int y = i / n + ((k < 2) == (normal > 0) ? 1 : 0);
            quad.addVertex((float) x / n, 1 - (float) y / n, z + normal * .0005f)
                    .setColor(ink >> 16 & 255, ink >> 8 & 255, ink & 255, 255)
                    .setUv(white.getU(.5f), white.getV(.5f)).setUv2(0, 0).setNormal(0, 0, normal);
        }
        return quad.bakeQuad();
    }
}
