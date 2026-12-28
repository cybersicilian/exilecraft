package com.cybersicilian.exile_tinkers.forge.client;

import com.cybersicilian.exile.rules.forging.Profile;
import com.cybersicilian.exile.rules.knapping.PixelMask;
import com.cybersicilian.exile_core.artefact.HeirloomData;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.forge.Carved;
import com.cybersicilian.exile_tinkers.forge.Forge;
import com.cybersicilian.exile_tinkers.forge.Forged;
import com.cybersicilian.exile_tinkers.artefact.HeirloomPlans;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import org.jetbrains.annotations.Nullable;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.part.IMaterialItem;

/**
 * Whittled and carved parts show their pixels (Ian, 2026-11-29: "it should match the pixels"): a part with
 * {@link Forge#CARVED} is drawn without the pixels cut or torn from it and with its splintered ones darker, and a tool
 * with {@link Forge#PART_MARKS} shows each carved part's the same way on that part's layer.
 *
 * <p>Every Tinkers part and tool item model is wrapped; the wrapper's overrides resolve Tinkers' own model first and,
 * only for a marked stack, rebuild the marked layers with {@link PixelQuads}, cached per resolved model and marks. A
 * part's marks are in its sprite's pixels; on a tool they are carried over to the part's layer there by fitting the
 * piece's bounding box to that layer's.
 *
 * <p>A part drawn out to a profile on the anvil (#2912, {@link Forged#profile}) shows that shape: its layer is redrawn
 * to the profile's own sprite ({@code item/tool/parts/profile/<blade|plate>_<profile>}), which gives the outline and
 * the shading, while each pixel keeps the material's texture, carried over by fitting the two outlines' bounding
 * boxes. The anvil's marks are in the profile's pixels, so they land on it one for one.
 */
@EventBusSubscriber(modid = ExileTinkers.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class MarkedModels {
    private static final int MAX_MARKED_MODELS = 256;
    private static MarkedCache currentCache = new MarkedCache();
    /** A tool item's part index to the texture paths of that part's layers (from its model file). */
    private static final Map<Item, Map<Integer, List<ResourceLocation>>> LAYERS = new HashMap<>();

    private MarkedModels() {
    }

    @SubscribeEvent
    public static void wrap(ModelEvent.ModifyBakingResult event) {
        LAYERS.clear();
        currentCache.retire();
        MarkedCache cache = new MarkedCache();
        currentCache = cache;
        int n = 0;
        for (Item item : BuiltInRegistries.ITEM) {
            if (!(item instanceof IMaterialItem) && !(item instanceof IModifiable)) {
                continue;
            }
            ModelResourceLocation key = ModelResourceLocation.inventory(BuiltInRegistries.ITEM.getKey(item));
            BakedModel model = event.getModels().get(key);
            cache.inlays.badge(key.id().toString(), model == null || model.isCustomRenderer());
            if (model != null) {
                event.getModels().put(key, new Wrapped(model, cache));
                n++;
            }
        }
        ExileTinkers.LOGGER.info("Carved marks: wrapped {} part and tool models", n);
    }

    private static @Nullable GearEtching design(ItemStack stack, String id) {
        var style = HeirloomData.style(stack);
        if (style.isEmpty()) return null;
        return new GearEtching(id, style.get(), HeirloomPlans.wear(stack));
    }

    /** The actual GUI perspective chooses the surface. No second emblem on a flat GUI replacement. */
    @SubscribeEvent
    public static void seals(RegisterItemDecorationsEvent event) {
        for (Item item : BuiltInRegistries.ITEM) {
            if (!(item instanceof IModifiable)) continue;
            String id = BuiltInRegistries.ITEM.getKey(item).toString();
            event.register(item, (graphics, font, stack, x, y) -> {
                var cache = currentCache.inlays;
                if (!cache.needsBadge(id)) return false;
                GearEtching art = design(stack, id);
                if (art == null) return false;
                int[] badge = cache.seal(art);
                for (int i = 0; i < badge.length; i++) {
                    if (badge[i] == 0) continue;
                    int left = x + i % 8, top = y + i / 8;
                    graphics.fill(left, top, left + 1, top + 1, 201, badge[i]);
                }
                return false;
            });
        }
    }

    /** A Tinkers model whose overrides add the marks. */
    private static final class Wrapped extends BakedModelWrapper<BakedModel> {
        private final ItemOverrides overrides;

        Wrapped(BakedModel original, MarkedCache cache) {
            super(original);
            this.overrides = new Marking(original, cache);
        }

        @Override
        public ItemOverrides getOverrides() {
            return overrides;
        }
    }

    private static final class Marking extends ItemOverrides {
        private final BakedModel original;
        private final MarkedCache cache;

        Marking(BakedModel original, MarkedCache cache) {
            this.original = original;
            this.cache = cache;
        }

        @Override
        public @Nullable BakedModel resolve(BakedModel model, ItemStack stack, @Nullable ClientLevel level,
                                            @Nullable LivingEntity entity, int seed) {
            BakedModel resolved = original.getOverrides().resolve(original, stack, level, entity, seed);
            if (resolved == null) {
                return null;
            }
            Carved part = stack.get(Forge.CARVED.get());
            Carved.Parts tool = stack.get(Forge.PART_MARKS.get());
            Forged forged = stack.get(Forge.FORGED.get());
            Profile profile = forged != null && stack.getItem() instanceof IMaterialItem && forged.shape().leans()
                    && profileSprite(stack.getItem(), forged.shape()) != null ? forged.shape() : null;
            if (part != null && !part.marked()) {
                part = null;
            }
            if (part != null || tool != null || profile != null) {
                resolved = cache.mark(resolved, stack.getItem(), part, part == null && profile == null ? tool : null, profile);
            }
            if (!stack.has(net.minecraft.core.component.DataComponents.CUSTOM_DATA)) return resolved;
            GearEtching art = design(stack, BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
            return art != null ? new HeirloomInlay(resolved, art, cache.inlays, false) : resolved;
        }
    }

    // A bake creates one cache shared by all its wrappers and perspective models.
    // These values delegate to their base models, so weak keys cannot release them.
    private static final class MarkedCache {
        private final Map<MarkedKey, BakedModel> models =
                new LinkedHashMap<>(16, 0.75F, true) {
                    @Override
                    protected boolean removeEldestEntry(Map.Entry<MarkedKey, BakedModel> eldest) {
                        return size() > MAX_MARKED_MODELS;
                    }
                };
        private final HeirloomInlay.Cache inlays = new HeirloomInlay.Cache();
        private boolean retired;

        synchronized void retire() {
            retired = true;
            models.clear();
        }

        synchronized BakedModel mark(BakedModel model, Item item, @Nullable Carved part, @Nullable Carved.Parts tool,
                                     @Nullable Profile profile) {
            MarkedKey key = new MarkedKey(model, item, part, tool, profile);
            return retired ? rebuild(key) : models.computeIfAbsent(key, this::rebuild);
        }

        private BakedModel rebuild(MarkedKey key) {
            return new Rebuilt(key.model(), quads(key.model(), key.item(), key.part(), key.tool(), key.profile()),
                    view -> mark(view, key.item(), key.part(), key.tool(), key.profile()));
        }
    }

    /** Model and item select the geometry and layers. Identical mark data can share the result. */
    private record MarkedKey(BakedModel model, Item item, @Nullable Carved part, @Nullable Carved.Parts tool,
                             @Nullable Profile profile) {
        @Override
        public boolean equals(Object other) {
            return other instanceof MarkedKey key && model == key.model && item == key.item && profile == key.profile
                    && Objects.equals(part, key.part) && Objects.equals(tool, key.tool);
        }

        @Override
        public int hashCode() {
            int hash = 31 * System.identityHashCode(model) + System.identityHashCode(item);
            hash = 31 * hash + Objects.hashCode(part);
            hash = 31 * hash + Objects.hashCode(profile);
            return 31 * hash + Objects.hashCode(tool);
        }
    }

    private static List<BakedQuad> quads(BakedModel resolved, Item item, @Nullable Carved part,
                                         @Nullable Carved.Parts tool, @Nullable Profile profile) {
        List<BakedQuad> quads = resolved.getQuads(null, null, RandomSource.create(42));
        TextureAtlasSprite outline = profile == null ? null : profileSprite(item, profile);
        if (outline != null) {
            // a shaped part: every layer redrawn to the profile's outline, the anvil's marks on it one for one
            List<TextureAtlasSprite> seen = new ArrayList<>();
            for (BakedQuad q : quads) {
                if (!seen.contains(q.getSprite())) {
                    seen.add(q.getSprite());
                }
            }
            for (TextureAtlasSprite layer : seen) {
                quads = PixelQuads.reshape(quads, layer, shaped(layer, outline, part));
            }
            return List.copyOf(quads);
        }
        Map<TextureAtlasSprite, Carved> layers = new LinkedHashMap<>();
        for (BakedQuad q : quads) {
            if (part != null) {
                layers.putIfAbsent(q.getSprite(), part);
            } else if (tool != null) {
                Integer index = partIndex(item, q.getSprite());
                Carved c = index == null ? null : tool.byIndex().get(index);
                if (c != null && c.marked()) {
                    layers.putIfAbsent(q.getSprite(), c);
                }
            }
        }
        for (Map.Entry<TextureAtlasSprite, Carved> e : layers.entrySet()) {
            quads = PixelQuads.rebuild(quads, e.getKey(), onto(e.getKey(), e.getValue()));
        }
        return List.copyOf(quads);
    }

    /** The carved piece's marks carried onto a layer's pixels, by fitting the piece's bounding box to the layer's. */
    private static PixelQuads.Marks onto(TextureAtlasSprite sprite, Carved c) {
        int w = sprite.contents().width();
        int h = sprite.contents().height();
        int[] lb = {w, h, -1, -1};
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (!sprite.contents().isTransparent(0, x, y)) {
                    lb = new int[]{Math.min(lb[0], x), Math.min(lb[1], y), Math.max(lb[2], x), Math.max(lb[3], y)};
                }
            }
        }
        int[] pb = {PixelMask.SIZE, PixelMask.SIZE, -1, -1};
        for (int y = 0; y < PixelMask.SIZE; y++) {
            for (int x = 0; x < PixelMask.SIZE; x++) {
                if (c.piece().has(x, y)) {
                    pb = new int[]{Math.min(pb[0], x), Math.min(pb[1], y), Math.max(pb[2], x), Math.max(pb[3], y)};
                }
            }
        }
        Set<Long> drop = new HashSet<>();
        Set<Long> shade = new HashSet<>();
        if (lb[2] < 0 || pb[2] < 0) {
            return new PixelQuads.Marks(drop, shade);
        }
        for (int y = lb[1]; y <= lb[3]; y++) {
            for (int x = lb[0]; x <= lb[2]; x++) {
                int px = fit(x, lb[0], lb[2], pb[0], pb[2]);
                int py = fit(y, lb[1], lb[3], pb[1], pb[3]);
                if (c.missing().has(px, py)) {
                    drop.add(PixelQuads.Marks.key(x, y));
                } else if (c.rough().has(px, py)) {
                    shade.add(PixelQuads.Marks.key(x, y));
                }
            }
        }
        return new PixelQuads.Marks(drop, shade);
    }

    /** The profile's own sprite for a part: the blade set for a blade, the plate set for a plate; null with none. */
    @Nullable
    private static TextureAtlasSprite profileSprite(Item item, Profile profile) {
        String path = BuiltInRegistries.ITEM.getKey(item).getPath();
        String set = path.contains("blade") ? "blade" : path.contains("plate") ? "plate" : null;
        if (set == null) {
            return null;
        }
        TextureAtlasSprite sprite = Minecraft.getInstance().getModelManager().getAtlas(InventoryMenu.BLOCK_ATLAS)
                .getSprite(ExileTinkers.id("item/tool/parts/profile/" + set + "_" + profile.id()));
        return sprite.contents().name().equals(MissingTextureAtlasSprite.getLocation()) ? null : sprite;
    }

    /**
     * {@code layer} redrawn to {@code outline}: a cell is kept where the outline is drawn (and the anvil left metal),
     * shaded by the outline's own light and dark (and darker where the metal was thinned), and textured from the
     * layer's pixel at the same place in its bounding box, or the nearest drawn one.
     */
    private static PixelQuads.Shape shaped(TextureAtlasSprite layer, TextureAtlasSprite outline, @Nullable Carved marks) {
        int n = outline.contents().width();
        int w = layer.contents().width();
        int h = layer.contents().height();
        int[] ob = bounds(outline);
        int[] lb = bounds(layer);
        boolean[] kept = new boolean[n * n];
        float[] shade = new float[n * n];
        int[] srcX = new int[n * n];
        int[] srcY = new int[n * n];
        if (ob[2] < 0 || lb[2] < 0 || outline.contents().height() != n) {
            return new PixelQuads.Shape(n, kept, shade, srcX, srcY);
        }
        int brightest = 1;
        for (int y = ob[1]; y <= ob[3]; y++) {
            for (int x = ob[0]; x <= ob[2]; x++) {
                if (!outline.contents().isTransparent(0, x, y)) {
                    brightest = Math.max(brightest, light(outline, x, y));
                }
            }
        }
        boolean oneForOne = marks != null && n == PixelMask.SIZE;
        for (int y = ob[1]; y <= ob[3]; y++) {
            for (int x = ob[0]; x <= ob[2]; x++) {
                if (outline.contents().isTransparent(0, x, y) || (oneForOne && marks.missing().has(x, y))) {
                    continue;
                }
                int i = y * n + x;
                kept[i] = true;
                float k = Math.max(0.55F, light(outline, x, y) / (float) brightest);
                shade[i] = oneForOne && marks.rough().has(x, y) ? k * 0.6F : k;
                int[] src = drawn(layer, fit(x, ob[0], ob[2], lb[0], lb[2]), fit(y, ob[1], ob[3], lb[1], lb[3]), w, h);
                srcX[i] = src[0];
                srcY[i] = src[1];
            }
        }
        return new PixelQuads.Shape(n, kept, shade, srcX, srcY);
    }

    /** A sprite's drawn pixels' bounding box: {x0, y0, x1, y1}; x1 below 0 when it draws nothing. */
    private static int[] bounds(TextureAtlasSprite sprite) {
        int w = sprite.contents().width();
        int h = sprite.contents().height();
        int[] b = {w, h, -1, -1};
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (!sprite.contents().isTransparent(0, x, y)) {
                    b = new int[]{Math.min(b[0], x), Math.min(b[1], y), Math.max(b[2], x), Math.max(b[3], y)};
                }
            }
        }
        return b;
    }

    /** (x, y) when the sprite draws there, else its nearest drawn pixel. */
    private static int[] drawn(TextureAtlasSprite sprite, int x, int y, int w, int h) {
        if (x >= 0 && y >= 0 && x < w && y < h && !sprite.contents().isTransparent(0, x, y)) {
            return new int[]{x, y};
        }
        int[] best = {Math.max(0, Math.min(w - 1, x)), Math.max(0, Math.min(h - 1, y))};
        int near = Integer.MAX_VALUE;
        for (int py = 0; py < h; py++) {
            for (int px = 0; px < w; px++) {
                int d = (px - x) * (px - x) + (py - y) * (py - y);
                if (d < near && !sprite.contents().isTransparent(0, px, py)) {
                    near = d;
                    best = new int[]{px, py};
                }
            }
        }
        return best;
    }

    /** How light the sprite's pixel is, 0 to 255: the profile sprites are drawn grey, so any channel order serves. */
    private static int light(TextureAtlasSprite sprite, int x, int y) {
        int c = sprite.getPixelRGBA(0, x, y);
        return ((c & 0xFF) + ((c >> 8) & 0xFF) + ((c >> 16) & 0xFF)) / 3;
    }

    private static int fit(int v, int from0, int from1, int to0, int to1) {
        if (from1 == from0) {
            return to0;
        }
        return to0 + Math.round((v - from0) * (to1 - to0) / (float) (from1 - from0));
    }

    /** Which part of the tool a layer's sprite draws: its texture path is the part's, or that plus a material. */
    @Nullable
    private static Integer partIndex(Item item, TextureAtlasSprite sprite) {
        ResourceLocation name = sprite.contents().name();
        for (Map.Entry<Integer, List<ResourceLocation>> e : layers(item).entrySet()) {
            for (ResourceLocation tex : e.getValue()) {
                if (tex.getNamespace().equals(name.getNamespace()) && (name.getPath().equals(tex.getPath())
                        || name.getPath().startsWith(tex.getPath() + "_"))) {
                    return e.getKey();
                }
            }
        }
        return null;
    }

    private static Map<Integer, List<ResourceLocation>> layers(Item item) {
        return LAYERS.computeIfAbsent(item, MarkedModels::readLayers);
    }

    /** Reads a Tinkers tool model's {@code parts} and {@code textures} (a part's small and large layers). */
    private static Map<Integer, List<ResourceLocation>> readLayers(Item item) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        ResourceLocation file = id.withPath(p -> "models/item/" + p + ".json");
        Map<Integer, List<ResourceLocation>> out = new HashMap<>();
        try (Reader reader = Minecraft.getInstance().getResourceManager().openAsReader(file)) {
            JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
            if (!json.has("parts") || !json.has("textures")) {
                return out;
            }
            JsonObject textures = json.getAsJsonObject("textures");
            for (JsonElement e : json.getAsJsonArray("parts")) {
                JsonObject p = e.getAsJsonObject();
                String name = p.get("name").getAsString();
                int index = p.has("index") ? p.get("index").getAsInt() : 0;
                for (String key : new String[]{name, "large_" + name}) {
                    if (textures.has(key)) {
                        ResourceLocation tex = ResourceLocation.tryParse(textures.get(key).getAsString());
                        if (tex != null) {
                            out.computeIfAbsent(index, i -> new ArrayList<>()).add(tex);
                        }
                    }
                }
            }
        } catch (Exception e) {
            ExileTinkers.LOGGER.debug("Carved marks: no part layers for {}: {}", id, e.toString());
        }
        return out;
    }

    /**
     * The resolved model with its quads rebuilt; one render pass, itself. {@link BakedModelWrapper} hands back the
     * wrapped model from {@link #applyTransform}, which would drop the marks, so the transformed view is marked here.
     */
    private static final class Rebuilt extends BakedModelWrapper<BakedModel> {
        private final List<BakedQuad> quads;
        private final Function<BakedModel, BakedModel> mark;

        Rebuilt(BakedModel resolved, List<BakedQuad> quads, Function<BakedModel, BakedModel> mark) {
            super(resolved);
            this.quads = quads;
            this.mark = mark;
        }

        @Override
        public BakedModel applyTransform(ItemDisplayContext context, PoseStack pose, boolean leftHand) {
            BakedModel view = originalModel.applyTransform(context, pose, leftHand);
            return view == originalModel ? this : mark.apply(view);
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand) {
            return side == null ? quads : List.of();
        }

        @Override
        public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) {
            return List.of(this);
        }

        @Override
        public ItemOverrides getOverrides() {
            return ItemOverrides.EMPTY;
        }
    }
}
