package com.cybersicilian.exile_core.client.perf;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.zip.ZipFile;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.Stitcher;
import net.minecraft.client.renderer.texture.atlas.SpriteResourceLoader;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceMetadata;

/** Verify the actual 64-frame strips and stitch a fixed subset of the particle atlas. */
public final class CheckEffects {
    private static final SpriteResourceLoader SOURCE = SpriteResourceLoader.create(List.of(AnimationMetadataSection.SERIALIZER));
    private record Tile(ResourceLocation name, int width, int height) implements Stitcher.Entry {}

    private static boolean samePixels(NativeImage first, NativeImage second) {
        if (first.getWidth() != second.getWidth() || first.getHeight() != second.getHeight()) return false;
        for (int y = 0; y < first.getHeight(); y++)
            for (int x = 0; x < first.getWidth(); x++)
                if (first.getPixelRGBA(x, y) != second.getPixelRGBA(x, y)) return false;
        return true;
    }

    private static void ichor(PerfProfiles profiles, ResourceLocation id, Resource resource) throws Exception {
        var override = new Resource(InstalledAssets.pack("file/override"), resource::open, resource::metadata);
        try (var base = SOURCE.loadSprite(id, resource)) {
            base.increaseMipLevel(2);
            for (boolean compact : new boolean[]{false, true}) {
                for (boolean effects : new boolean[]{false, true}) {
                    System.setProperty("exilecraft.optimize.textures", Boolean.toString(!effects));
                    System.setProperty("exilecraft.optimize.effects", Boolean.toString(effects));
                    try (var sprite = CompactSprites.wrap(SOURCE, profiles, compact).loadSprite(id, resource)) {
                        assert sprite.width() == (effects ? 64 : 256);
                        assert (CompactSprites.particles(SOURCE, profiles, compact) != SOURCE) == effects;
                    } finally {
                        System.clearProperty("exilecraft.optimize.textures");
                        System.clearProperty("exilecraft.optimize.effects");
                    }
                }
            }
            for (boolean compact : new boolean[]{false, true}) {
                var loader = CompactSprites.wrap(SOURCE, profiles, compact);
                try (var original = loader.loadSprite(id, override); var sprite = loader.loadSprite(id, resource);
                     var custom = loader.loadSprite(id, resource, SpriteContents::new)) {
                    var metadata = sprite.metadata().getSection(AnimationMetadataSection.SERIALIZER).orElseThrow();
                    assert metadata.isInterpolatedFrames() && metadata.getDefaultFrameTime() == 8;
                    assert custom.width() == 256 && original.width() == 256;
                    assert sprite.width() == (compact ? 64 : 256) && sprite.height() == sprite.width();
                    assert sprite.getOriginalImage().getHeight() == 64 * sprite.height();
                    assert Arrays.equals(sprite.getUniqueFrames().toArray(), base.getUniqueFrames().toArray());
                    assert samePixels(sprite.getOriginalImage(), base.byMipLevel[compact ? 2 : 0]) : id;
                    assert samePixels(original.getOriginalImage(), base.getOriginalImage());
                    System.out.printf("%s compact=%s 64 frames x %d pixels%n", id, compact, sprite.width());
                }
            }
        }
    }

    private static void controls(PerfProfiles profiles) throws Exception {
        var id = ResourceLocation.parse("neovitae:ritual");
        byte[] png;
        try (var image = new NativeImage(256, 256, true)) {
            image.fillRect(0, 0, 256, 256, -1);
            png = image.asByteArray();
        }
        var builtin = new Resource(InstalledAssets.pack("mod/neovitae"), () -> new ByteArrayInputStream(png));
        var custom = new Resource(InstalledAssets.pack("file/override"), builtin::open);
        var loader = CompactSprites.particles(SOURCE, profiles, true);
        try (var a = loader.loadSprite(id, builtin); var b = loader.loadSprite(id, custom);
             var c = loader.loadSprite(id, builtin, SpriteContents::new);
             var d = loader.loadSprite(ResourceLocation.parse("other:ritual"), builtin)) {
            assert a.width() == 64 && b.width() == 256 && c.width() == 256 && d.width() == 256;
        }
        for (String key : List.of("exilecraft.fullEffects", "exilecraft.fullAtlas")) {
            System.setProperty(key, "true");
            assert CompactSprites.particles(SOURCE, profiles, true) == SOURCE;
            System.clearProperty(key);
        }
    }

    public static void main(String[] args) throws Exception {
        if (!CheckEffects.class.desiredAssertionStatus()) throw new IllegalArgumentException("Use -ea");
        var profiles = PerfProfiles.parse(JsonParser.parseString(Files.readString(Path.of(args[0]))).getAsJsonObject());
        controls(profiles);
        var loaders = List.of(SOURCE, CompactSprites.particles(SOURCE, profiles, false),
                CompactSprites.particles(SOURCE, profiles, true));
        assert loaders.get(1) == SOURCE;
        var atlases = loaders.stream().map(loader -> new Stitcher<Tile>(16384, 16384, 0)).toList();
        int strips = 0, count = 0;
        long[] pixels = new long[loaders.size()];
        try (var paths = Files.list(Path.of(args[1], "mods"))) {
            for (var path : paths.filter(p -> p.toString().endsWith(".jar")).sorted().toList()) {
                try (var zip = new ZipFile(path.toFile())) {
                    String ns = InstalledAssets.namespace(zip);
                    if (ns.isEmpty()) continue;
                    var mod = InstalledAssets.pack("mod/" + ns);
                    String root = "assets/" + ns + "/textures/";
                    var entries = zip.entries();
                    while (entries.hasMoreElements()) {
                        var entry = entries.nextElement();
                        var name = entry.getName();
                        if (!name.startsWith(root) || !name.endsWith(".png")) continue;
                        var file = name.substring(root.length(), name.length() - 4);
                        var sidecar = zip.getEntry(name + ".mcmeta");
                        if (ns.equals("the_sift") && (file.equals("block/ichor_still") || file.equals("block/ichor_flow"))) {
                            ichor(profiles, ResourceLocation.fromNamespaceAndPath(ns, file), new Resource(mod,
                                    () -> zip.getInputStream(entry), () -> ResourceMetadata.fromJsonStream(zip.getInputStream(sidecar))));
                            strips++;
                        }
                        if (!file.startsWith("particle/") || sidecar != null) continue;
                        var id = ResourceLocation.tryBuild(ns, file.substring("particle/".length()));
                        if (id == null) continue;
                        var resource = new Resource(mod, () -> zip.getInputStream(entry));
                        count++;
                        for (int i = 0; i < loaders.size(); i++) {
                            try (var sprite = loaders.get(i).loadSprite(id, resource)) {
                                assert sprite.name().equals(id);
                                pixels[i] += (long) sprite.width() * sprite.height();
                                atlases.get(i).registerSprite(new Tile(id, sprite.width(), sprite.height()));
                            }
                        }
                    }
                }
            }
        }
        assert count == 4175 && strips == 2 && pixels[2] < pixels[1] && pixels[1] == pixels[0];
        for (int i = 0; i < loaders.size(); i++) {
            var atlas = atlases.get(i);
            atlas.stitch();
            assert atlas.getWidth() == 4096 && atlas.getHeight() == (i == 2 ? 2048 : 4096);
            System.out.printf("%d particle PNGs, %.2f MiB, %dx%d%n", count, pixels[i] / 262144., atlas.getWidth(), atlas.getHeight());
        }
    }
}
