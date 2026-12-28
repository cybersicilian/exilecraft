package com.cybersicilian.exile_core.client.perf;

import com.cybersicilian.exile.rules.perf.SpriteBudget;
import com.cybersicilian.exile.rules.perf.SpriteBudget.Coverage;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.MipmapGenerator;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.atlas.SpriteResourceLoader;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceMetadata;
import net.neoforged.neoforge.client.textures.SpriteContentsConstructor;

/** Use a smaller Minecraft mip as the base level, before stitching or allocating the atlas. */
public final class CompactSprites implements SpriteResourceLoader {
    // Independent of Compact. No detail steps below the cap, including for smaller square sprites.
    private static final SpriteBudget OVERSIZE = new SpriteBudget(256, 32, 0);
    private final boolean oversize;
    private final SpriteResourceLoader source;
    private final SpriteContentsConstructor bundled;
    private final SpriteContentsConstructor fallback;
    private final SpriteContentsConstructor ichor;
    private final boolean particles;
    private final SpriteContentsConstructor fullSize;

    private CompactSprites(SpriteResourceLoader source, SpriteBudget budget, SpriteBudget overrideBudget,
            SpriteBudget stripBudget, boolean particles, boolean releaseMips) {
        this.source = source;
        this.oversize = budget == OVERSIZE;
        this.particles = particles;
        this.fullSize = releaseMips ? StaticSprite::create : SpriteContents::new;
        this.ichor = stripBudget == null ? null
                : (id, frame, image, meta) -> reduce(id, frame, image, meta, stripBudget, true, true, CompactSprites::strip);
        this.bundled = budget == null ? fullSize
                : (id, frame, image, meta) -> reduce(id, frame, image, meta, budget, overrideBudget == null, false, fullSize);
        this.fallback = overrideBudget == null ? null
                : (id, frame, image, meta) -> reduce(id, frame, image, meta, overrideBudget, false, false, SpriteContents::new);
    }

    private static SpriteContents strip(ResourceLocation id, FrameSize frame, NativeImage image, ResourceMetadata metadata) {
        if (Boolean.getBoolean("exilecraft.compact") && Boolean.getBoolean("exilecraft.experiment.ichor")
                && frame.width()==64 && frame.height()==64 && image.getWidth()==64 && image.getHeight()==4096)
            return new AuditedStrip(id, frame, image, metadata);
        return new SpriteContents(id, frame, image, metadata);
    }

    /** Only the two bundled, reduced Sift strips can reach this constructor. Restore the full
     * chain before a later upload or another ticker. Original pixels remain readable throughout. */
    public static final class AuditedStrip extends SpriteContents {
        private Runnable restore;
        private boolean uploaded;

        private AuditedStrip(ResourceLocation id, FrameSize frame, NativeImage image, ResourceMetadata metadata) {
            super(id,frame,image,metadata);
        }
        public boolean ready() { return uploaded && restore == null; }
        public void releaseAfterUpload(Runnable rebuild) {
            if (!ready()) throw new IllegalStateException("Strip already in use");
            restore = rebuild;
            var old = byMipLevel;
            byMipLevel = new NativeImage[]{getOriginalImage()};
            for (int i=1; i<old.length; i++) old[i].close();
        }
        public void restoreChain() {
            if (restore != null) {
                restore.run();
                restore = null;
            }
        }
        @Override public void uploadFirstFrame(int x, int y) {
            restoreChain();
            super.uploadFirstFrame(x,y);
            uploaded = com.mojang.blaze3d.systems.RenderSystem.isOnRenderThread();
        }
        @Override public net.minecraft.client.renderer.texture.SpriteTicker createTicker() {
            restoreChain();
            return super.createTicker();
        }
        @Override public void increaseMipLevel(int n) {
            restoreChain();
            super.increaseMipLevel(n);
        }
        @Override public void close() {
            restore = null;
            uploaded = false;
            super.close();
        }
    }

    public static SpriteResourceLoader wrap(SpriteResourceLoader source, PerfProfiles profiles, boolean compact) {
        if (Boolean.getBoolean("exilecraft.fullAtlas")) return source;
        boolean releaseMips = !Boolean.getBoolean("exilecraft.keepSpriteMips")
                && Boolean.parseBoolean(System.getProperty("exilecraft.optimize.spriteMips", "true"));
        String textures = System.getProperty("exilecraft.optimize.textures");
        boolean reduce = textures == null ? compact : Boolean.parseBoolean(textures);
        // Preserve an explicit Standard pack budget in Auto. Off always keeps the original dimensions.
        SpriteBudget budget = reduce ? profiles.compactBundled() : textures == null ? profiles.standardBundled() : null;
        if (!compact && textures == null && budget == null && Boolean.getBoolean("exilecraft.optimize.largeSprites"))
            budget = OVERSIZE;
        SpriteBudget strips = effects(compact) ? profiles.spriteBudget() : null;
        if (budget == null && strips == null && !releaseMips) return source;
        return new CompactSprites(source, budget, reduce ? profiles.spriteBudget() : null, strips, false, releaseMips);
    }

    private static boolean effects(boolean compact) {
        return !Boolean.getBoolean("exilecraft.fullEffects")
                && Boolean.parseBoolean(System.getProperty("exilecraft.optimize.effects", Boolean.toString(compact)));
    }

    public static SpriteResourceLoader particles(SpriteResourceLoader source, PerfProfiles profiles, boolean compact) {
        if (Boolean.getBoolean("exilecraft.fullAtlas") || !effects(compact)) return source;
        return new CompactSprites(source, profiles.spriteBudget(), null, null, true, false);
    }

    @Override
    public SpriteContents loadSprite(ResourceLocation id, Resource resource) {
        String path = id.getPath();
        if (particles) {
            // Particle atlas IDs lack the particle/ prefix. Only touch a mod's own textures.
            boolean allowed = switch (id.getNamespace()) {
                case "neovitae", "superbwarfare", "alexscaves", "goety", "particlerain", "spawn",
                     "railways", "monsterexpansion", "legendary_monsters", "bettercombat",
                     "draconicevolution", "alexsmobs" -> true;
                default -> false;
            };
            return allowed && bundled(id, resource) ? source.loadSprite(id, resource, bundled)
                    : source.loadSprite(id, resource);
        }
        if (ichor != null && id.getNamespace().equals("the_sift")
                && (path.equals("block/ichor_still") || path.equals("block/ichor_flow")) && bundled(id, resource))
            return source.loadSprite(id, resource, ichor);
        if (fallback == null) {
            // A pack-defined Standard budget retains its original audited scope.
            // The separate opt-in cap covers every bundled static block and item namespace.
            boolean largeObjects = switch (id.getNamespace()) {
                case "celestech" -> path.startsWith("block/");
                case "superbwarfare" -> path.startsWith("item/");
                default -> false;
            };
            if (!(path.startsWith("block/") || path.startsWith("item/")) || !bundled(id, resource))
                return source.loadSprite(id, resource);
            return source.loadSprite(id, resource, largeObjects || oversize ? bundled : fullSize);
        }
        if (!path.startsWith("block/") && !path.startsWith("item/") && !path.startsWith("misc/panorama/")
                && !extraAtlasCopy(id, resource)) return source.loadSprite(id, resource);
        return source.loadSprite(id, resource, bundled(id, resource) ? bundled : fallback);
    }

    // Other mods add entire legacy directories to the block atlas, including UI and overlay sheets.
    // Only reduce known object textures from the supplying mod. Never change a separate render texture.
    private static boolean extraAtlasCopy(ResourceLocation id, Resource resource) {
        String path = id.getPath();
        boolean allowed = switch (id.getNamespace()) {
            case "apotheosis" -> path.equals("blocks/basic_gem_case") || path.equals("blocks/ender_gem_case")
                    || path.equals("blocks/gem_case") || path.equals("blocks/gem_cutting_table");
            case "weather2" -> path.equals("blocks/wind_vane") || path.equals("blocks/te/wind_vane")
                    || path.equals("blocks/wind_turbine") || path.equals("blocks/te/wind_turbine");
            case "celestisynth" -> path.equals("misc/keres_carnage_0") || path.equals("misc/keres_carnage_2");
            case "immersiveengineering" -> path.equals("misc/wiring");
            default -> false;
        };
        return allowed && bundled(id, resource);
    }

    private static boolean bundled(ResourceLocation id, Resource resource) {
        if (resource.source() == null) return false;
        String pack = resource.sourcePackId();
        return pack.startsWith("mod/") && pack.length() == 4 + id.getNamespace().length() && pack.endsWith(id.getNamespace());
    }

    /** A mod supplying its own constructor can depend on the original pixel grid. */
    @Override
    public SpriteContents loadSprite(ResourceLocation id, Resource resource, SpriteContentsConstructor constructor) {
        return source.loadSprite(id, resource, constructor);
    }

    private static SpriteContents reduce(ResourceLocation id, FrameSize frame, NativeImage image,
            ResourceMetadata metadata, SpriteBudget budget, boolean strictCoverage, boolean strip,
            SpriteContentsConstructor factory) {
        // The Sift 2.0.6 ships two 64-frame vertical strips. Power-of-two frame edges
        // keep every mip sample inside its frame. Reject unknown layouts and fixed-size metadata.
        int w = image.getWidth(), h = image.getHeight();
        int steps = budget.reductions(w, strip ? w : h, frame.width(), frame.height());
        if (steps == 0 || image.format() != NativeImage.Format.RGBA)
            return factory.create(id, frame, image, metadata);
        var animation = metadata.getSection(AnimationMetadataSection.SERIALIZER).orElse(null);
        if (strip ? animation == null || w != 256 || h != 16384 : animation != null)
            return factory.create(id, frame, image, metadata);

        NativeImage current = image;
        try {
            var base = new Coverage[h / frame.height()];
            for (int j = 0; j < base.length; j++) base[j] = coverage(image, j, frame.height());
            for (int i = 0; i < steps; i++) {
                int width = current.getWidth() / 2, height = current.getHeight() / 2;
                var nextFrame = strip ? animation.calculateFrameSize(width, height) : new FrameSize(width, height);
                if (nextFrame.width() != width || nextFrame.height() * base.length != height) break;
                boolean strict = strictCoverage || Math.max(current.getWidth(), current.getHeight()) <= budget.maxEdge();
                NativeImage next = MipmapGenerator.generateMipLevels(new NativeImage[]{current}, 1)[1];
                try {
                    boolean safe = true;
                    for (int j = 0; j < base.length && safe; j++)
                        safe = coverage(next, j, nextFrame.height()).preserves(base[j], strict);
                    if (!safe) break;
                    current.close();
                    current = next;
                    frame = nextFrame;
                } finally {
                    if (current != next) next.close();
                }
            }
            return factory.create(id, frame, current, metadata);
        } catch (RuntimeException | Error failure) {
            current.close();
            throw failure;
        }
    }

    static Coverage coverage(NativeImage image, int frame, int h) {
        int w = image.getWidth(), top = frame * h;
        int visible = 0, cutout = 0, solid = 0;
        for (int y = top; y < top + h; y++) {
            for (int x = 0; x < w; x++) {
                int alpha = image.getPixelRGBA(x, y) >>> 24;
                // Each alpha is unsigned 0..255. Count thresholds without data-dependent branches.
                visible += (alpha + 255) >>> 8;
                cutout += (alpha + 230) >>> 8;
                solid += alpha >>> 7;
            }
        }
        return new Coverage(w * h, visible, cutout, solid);
    }
}
