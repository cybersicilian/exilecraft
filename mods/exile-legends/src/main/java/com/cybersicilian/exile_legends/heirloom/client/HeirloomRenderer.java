package com.cybersicilian.exile_legends.heirloom.client;

import com.cybersicilian.exile.rules.artifact.ArtRecipe;
import com.cybersicilian.exile.rules.artifact.ArtSprite;
import com.cybersicilian.exile.rules.artifact.HeirloomStyle;
import com.cybersicilian.exile_core.artefact.HeirloomData;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.heirloom.HeirloomItem;
import com.cybersicilian.exile_legends.heirloom.HeirloomSprite;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import com.cybersicilian.exile_core.client.perf.GeneratedTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Renders {@code exile_legends:heirloom} from its {@code exile_artifact_art} parts recipe (#3286, part of #1425):
 * loads each 16x16 part PNG under {@code assets/exile_legends/textures/artifact/}, stacks them through
 * {@link ArtSprite#compose}, caches one {@link DynamicTexture} per recipe, and draws the result extruded like a
 * vanilla item (front and back quads plus edge quads for every exposed opaque pixel). When the stack carries no recipe
 * or the library lacks its parts, falls back to the form's plain icon (or {@code exile_legends:textures/item/heirloom.png}).
 */
public final class HeirloomRenderer extends BlockEntityWithoutLevelRenderer {
    private static final int MAX_CACHED = 256;
    private static final float STEP = 1.0F / ArtSprite.SIZE;
    /** Vanilla item extrusion thickness: 1/16 block, centred on z = 0.5. */
    private static final float Z0 = 7.5F / 16.0F;
    private static final float Z1 = 8.5F / 16.0F;
    private static final ResourceLocation PLAIN_ICON =
            ResourceLocation.fromNamespaceAndPath(ExileLegends.MOD_ID, "textures/item/heirloom.png");

    private record Look(List<String> parts, Optional<HeirloomStyle> style) {}
    private record Entry(ResourceLocation texture, boolean dynamic, List<HeirloomSprite.Edge> edges) {}

    private static final Map<String, Optional<int[]>> PART_PIXELS = new HashMap<>();
    private static final Map<ResourceLocation, Optional<List<HeirloomSprite.Edge>>> FALLBACK_EDGES = new HashMap<>();
    private static final Map<Look, Entry> CACHE = new LinkedHashMap<>(32, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Look, Entry> eldest) {
            if (size() <= MAX_CACHED) return false;
            if (eldest.getValue().dynamic()) {
                Minecraft.getInstance().getTextureManager().release(eldest.getValue().texture());
            }
            return true;
        }
    };
    private static int nextId;

    HeirloomRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    /** Releases every cached dynamic texture and part buffer on resource reload. */
    static void clearCache() {
        TextureManager textures = Minecraft.getInstance().getTextureManager();
        for (Entry e : CACHE.values()) {
            if (e.dynamic()) textures.release(e.texture());
        }
        CACHE.clear();
        PART_PIXELS.clear();
        FALLBACK_EDGES.clear();
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack pose, MultiBufferSource buffers,
                             int light, int overlay) {
        List<String> parts = HeirloomItem.artParts(stack);
        Entry entry = resolve(new Look(parts, HeirloomData.style(stack)));
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(entry.texture()));
        PoseStack.Pose p = pose.last();

        // Front face (+Z)
        quad(vc, p, 0, 0, Z1, 1, 0, Z1, 1, 1, Z1, 0, 1, Z1, 0, 1, 1, 0, 0, 0, 1, light, overlay);
        // Back face (-Z)
        quad(vc, p, 0, 1, Z0, 1, 1, Z0, 1, 0, Z0, 0, 0, Z0, 0, 0, 1, 1, 0, 0, -1, light, overlay);

        // Extruded edges per exposed opaque pixel (skip in flat GUI if desired, or keep for crisp 3D parity).
        if (ctx != ItemDisplayContext.GUI) {
            for (HeirloomSprite.Edge e : entry.edges()) {
                float x0 = e.x() * STEP;
                float x1 = (e.x() + 1) * STEP;
                float yTop = 1.0F - e.y() * STEP;
                float yBot = 1.0F - (e.y() + 1) * STEP;
                float u0 = x0;
                float u1 = x1;
                float v0 = e.y() * STEP;
                float v1 = (e.y() + 1) * STEP;
                switch (e.side()) {
                    case LEFT -> quad(vc, p, x0, yBot, Z0, x0, yBot, Z1, x0, yTop, Z1, x0, yTop, Z0,
                            u0, v1, u1, v0, -1, 0, 0, light, overlay);
                    case RIGHT -> quad(vc, p, x1, yBot, Z1, x1, yBot, Z0, x1, yTop, Z0, x1, yTop, Z1,
                            u0, v1, u1, v0, 1, 0, 0, light, overlay);
                    case TOP -> quad(vc, p, x0, yTop, Z1, x1, yTop, Z1, x1, yTop, Z0, x0, yTop, Z0,
                            u0, v0, u1, v1, 0, 1, 0, light, overlay);
                    case BOTTOM -> quad(vc, p, x0, yBot, Z0, x1, yBot, Z0, x1, yBot, Z1, x0, yBot, Z1,
                            u0, v0, u1, v1, 0, -1, 0, light, overlay);
                }
            }
        }
    }

    private static Entry resolve(Look look) {
        Entry cached = CACHE.get(look);
        if (cached != null) return cached;
        Entry built = build(look);
        CACHE.put(look, built);
        return built;
    }

    private static Entry build(Look look) {
        List<String> parts = look.parts();
        Optional<ArtRecipe> recipe = HeirloomSprite.recipeOf(parts);
        if (recipe.isPresent()) {
            ArtSprite.Sprite sprite = ArtSprite.compose(recipe.get(), HeirloomRenderer::loadPart);
            int[] argb = sprite.argb();
            if (sprite.whole() && HeirloomSprite.hasOpaque(argb)) {
                look.style().ifPresent(style -> style.decorate(argb, ArtSprite.SIZE));
                NativeImage img = new NativeImage(ArtSprite.SIZE, ArtSprite.SIZE, true);
                for (int y = 0; y < ArtSprite.SIZE; y++) {
                    for (int x = 0; x < ArtSprite.SIZE; x++) {
                        img.setPixelRGBA(x, y, HeirloomSprite.argbToAbgr(argb[y * ArtSprite.SIZE + x]));
                    }
                }
                ResourceLocation id = ResourceLocation.fromNamespaceAndPath(ExileLegends.MOD_ID,
                        "dynamic/heirloom_" + (nextId++));
                Minecraft.getInstance().getTextureManager().register(id, GeneratedTexture.create(img));
                return new Entry(id, true, HeirloomSprite.edges(argb));
            }
        }
        ResourceLocation fallback = fallbackIcon(HeirloomSprite.formOf(parts).orElse(""));
        List<HeirloomSprite.Edge> edges = FALLBACK_EDGES.computeIfAbsent(fallback, HeirloomRenderer::readTextureEdges)
                .orElse(List.of());
        return new Entry(fallback, false, edges);
    }

    private static Optional<int[]> loadPart(String partId) {
        return PART_PIXELS.computeIfAbsent(partId, id -> {
            ResourceLocation loc = ResourceLocation.fromNamespaceAndPath(ExileLegends.MOD_ID,
                    "textures/artifact/" + id + ".png");
            return readPixels(loc);
        });
    }

    private static Optional<List<HeirloomSprite.Edge>> readTextureEdges(ResourceLocation loc) {
        return readPixels(loc).map(HeirloomSprite::edges);
    }

    private static Optional<int[]> readPixels(ResourceLocation loc) {
        Optional<Resource> res = Minecraft.getInstance().getResourceManager().getResource(loc);
        if (res.isEmpty()) return Optional.empty();
        try (InputStream in = res.get().open(); NativeImage img = NativeImage.read(in)) {
            if (img.getWidth() != ArtSprite.SIZE || img.getHeight() != ArtSprite.SIZE) {
                ExileLegends.LOG.warn("Heirloom sprite {} is {}x{}, expected {}x{}", loc, img.getWidth(), img.getHeight(),
                        ArtSprite.SIZE, ArtSprite.SIZE);
                return Optional.empty();
            }
            int[] argb = new int[ArtSprite.SIZE * ArtSprite.SIZE];
            for (int y = 0; y < ArtSprite.SIZE; y++) {
                for (int x = 0; x < ArtSprite.SIZE; x++) {
                    argb[y * ArtSprite.SIZE + x] = HeirloomSprite.abgrToArgb(img.getPixelRGBA(x, y));
                }
            }
            return Optional.of(argb);
        } catch (IOException ex) {
            ExileLegends.LOG.warn("Could not read heirloom sprite {}", loc, ex);
            return Optional.empty();
        }
    }

    /** Plain fallback icon per heirloom form when the parts library lacks PNGs for its recipe. */
    private static ResourceLocation fallbackIcon(String form) {
        return switch (form) {
            case "crown" -> ResourceLocation.withDefaultNamespace("textures/item/golden_helmet.png");
            case "ring" -> ResourceLocation.fromNamespaceAndPath("exile_tinkers", "textures/item/ring.png");
            case "chalice" -> ResourceLocation.withDefaultNamespace("textures/item/flower_pot.png");
            case "banner" -> ResourceLocation.withDefaultNamespace("textures/item/globe_banner_pattern.png");
            case "amulet" -> ResourceLocation.withDefaultNamespace("textures/item/heart_of_the_sea.png");
            case "idol" -> ResourceLocation.withDefaultNamespace("textures/item/totem_of_undying.png");
            case "book" -> ResourceLocation.withDefaultNamespace("textures/item/written_book.png");
            case "instrument" -> ResourceLocation.withDefaultNamespace("textures/item/goat_horn.png");
            default -> PLAIN_ICON;
        };
    }

    private static void quad(VertexConsumer vc, PoseStack.Pose p,
                             float x0, float y0, float z0,
                             float x1, float y1, float z1,
                             float x2, float y2, float z2,
                             float x3, float y3, float z3,
                             float u0, float v0, float u1, float v1,
                             float nx, float ny, float nz,
                             int light, int overlay) {
        vc.addVertex(p, x0, y0, z0).setColor(255, 255, 255, 255).setUv(u0, v0).setOverlay(overlay).setLight(light).setNormal(p, nx, ny, nz);
        vc.addVertex(p, x1, y1, z1).setColor(255, 255, 255, 255).setUv(u1, v0).setOverlay(overlay).setLight(light).setNormal(p, nx, ny, nz);
        vc.addVertex(p, x2, y2, z2).setColor(255, 255, 255, 255).setUv(u1, v1).setOverlay(overlay).setLight(light).setNormal(p, nx, ny, nz);
        vc.addVertex(p, x3, y3, z3).setColor(255, 255, 255, 255).setUv(u0, v1).setOverlay(overlay).setLight(light).setNormal(p, nx, ny, nz);
    }
}
