package com.cybersicilian.exile_core.client.perf;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.zip.ZipFile;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.atlas.SpriteResourceLoader;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceMetadata;

/** Replay static vanilla-layout PNGs with the NeoForge loader, without a display or a world. */
public final class CheckAtlasBudget {
    private static final SpriteResourceLoader SOURCE = SpriteResourceLoader.create(List.of(AnimationMetadataSection.SERIALIZER));

    private static void controls(PerfProfiles profiles, PerfProfiles old) throws Exception {
        var normal = CompactSprites.wrap(SOURCE, profiles, false);
        var compact = CompactSprites.wrap(SOURCE, profiles, true);
        var legacy = CompactSprites.wrap(SOURCE, old, true);
        System.setProperty("exilecraft.keepSpriteMips", "true");
        assert CompactSprites.wrap(SOURCE, profiles, false) == SOURCE;
        assert CompactSprites.wrap(SOURCE, old, false) == SOURCE;
        System.clearProperty("exilecraft.keepSpriteMips");
        var id = ResourceLocation.parse("celestech:block/test");
        byte[] png;
        try (var image = new NativeImage(1024, 1024, true)) {
            image.fillRect(0, 0, 1024, 1024, -1);
            png = image.asByteArray();
        }
        var mod = InstalledAssets.pack("mod/celestech");
        var builtin = new Resource(mod, () -> new ByteArrayInputStream(png));
        var custom = new Resource(InstalledAssets.pack("file/test.zip"), () -> new ByteArrayInputStream(png));
        var animated = new Resource(mod, builtin::open, () -> ResourceMetadata.fromJsonStream(
                new ByteArrayInputStream("{\"animation\":{\"width\":512,\"height\":512}}".getBytes(java.nio.charset.StandardCharsets.UTF_8))));
        try (var a = normal.loadSprite(id, builtin); var b = compact.loadSprite(id, builtin);
             var c = normal.loadSprite(id, custom); var d = compact.loadSprite(id, custom);
             var e = legacy.loadSprite(id, custom); var f = compact.loadSprite(id, builtin, SpriteContents::new);
             var g = normal.loadSprite(ResourceLocation.parse("celestech:item/test"), builtin);
             var h = compact.loadSprite(id, animated); var i = normal.loadSprite(id, animated)) {
            assert a.width() == 1024 && b.width() == 128;
            assert c.width() == 1024 && d.width() == e.width() && e.width() == 256;
            assert f.width() == 1024 && g.width() == 1024;
            assert h.width() == 512 && h.getOriginalImage().getWidth() == 1024;
            assert i.width() == 512 && i.getOriginalImage().getWidth() == 1024;
        }
        System.setProperty("exilecraft.fullAtlas", "true");
        assert CompactSprites.wrap(SOURCE, profiles, true) == SOURCE;
        assert CompactSprites.wrap(SOURCE, profiles, false) == SOURCE;
        System.clearProperty("exilecraft.fullAtlas");
        System.out.println("PASS profile, pack, path, animation, constructor and opt-out controls");
    }

    // Estimate duplicate base pixels without retaining textures or changing their ownership.
    // Include dimensions and every channel, even RGB underneath fully transparent pixels.
    private static final class Duplicates {
        private record Image(int width, int height, String digest) {}
        private final HashSet<Image> seen = new HashSet<>();
        private final MessageDigest digest;
        private int copies;
        private long bytes;

        Duplicates() throws java.security.NoSuchAlgorithmException {
            digest = MessageDigest.getInstance("SHA-256");
        }

        void accept(NativeImage image) {
            int w = image.getWidth(), h = image.getHeight();
            if (image.format() != NativeImage.Format.RGBA) throw new AssertionError(image.format());
            byte[] row = new byte[w * 4];
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int rgba = image.getPixelRGBA(x, y);
                    for (int c = 0; c < 4; c++) row[4 * x + c] = (byte) (rgba >>> (8 * c));
                }
                digest.update(row);
            }
            if (!seen.add(new Image(w, h, HexFormat.of().formatHex(digest.digest())))) {
                copies++;
                bytes += 4L * w * h;
            }
        }

        void report(String profile) {
            System.out.printf("%s: %,d repeated images, %.2f MiB duplicate base RGBA%n", profile, copies, bytes / 1048576.);
        }
    }

    public static void main(String[] args) throws Exception {
        if (!CheckAtlasBudget.class.desiredAssertionStatus()) throw new IllegalArgumentException("Use -ea");
        var json = JsonParser.parseString(Files.readString(Path.of(args[0]))).getAsJsonObject();
        var profiles = PerfProfiles.parse(json);
        json.remove("bundled_sprites");
        var old = PerfProfiles.parse(json);
        controls(profiles, old);
        CheckSpriteMips.controls(profiles);
        if (args.length == 1) return;

        var loaders = List.of(SOURCE, CompactSprites.wrap(SOURCE, profiles, false),
                CompactSprites.wrap(SOURCE, old, true), CompactSprites.wrap(SOURCE, profiles, true));
        var standard = new Duplicates();
        var compact = new Duplicates();
        var fullMips = new CheckSpriteMips(4);
        var compactMips = new CheckSpriteMips(2);
        var uncappedMips = new CheckSpriteMips(4);
        long[] pixels = new long[4];
        int files = 0;
        try (var paths = Files.list(Path.of(args[1], "mods"))) {
            for (var path : paths.filter(p -> p.toString().endsWith(".jar")).sorted().toList()) {
                try (var zip = new ZipFile(path.toFile())) {
                    // Fixture assumes the first mod owns its own namespace. Exclude all other namespaces.
                    String namespace = InstalledAssets.namespace(zip);
                    if (namespace.isEmpty()) continue;
                    var source = InstalledAssets.pack("mod/" + namespace);
                    String prefix = "assets/" + namespace + "/textures/";
                    var entries = zip.entries();
                    while (entries.hasMoreElements()) {
                        var name = entries.nextElement().getName();
                        if (!name.startsWith(prefix) || !name.endsWith(".png") || zip.getEntry(name + ".mcmeta") != null) continue;
                        String file = name.substring(prefix.length(), name.length() - 4);
                        if (!file.startsWith("block/") && !file.startsWith("item/")) continue;
                        var id = ResourceLocation.tryBuild(namespace, file);
                        if (id == null) continue;
                        var resource = new Resource(source, () -> zip.getInputStream(zip.getEntry(name)));
                        files++;
                        int[] original = null;
                        for (int n = 0; n < loaders.size(); n++) {
                            try (var sprite = loaders.get(n).loadSprite(id, resource)) {
                                if (sprite == null || !sprite.name().equals(id)) throw new AssertionError(id);
                                var image = sprite.getOriginalImage();
                                if (n == 0) original = image.getPixelsRGBA();
                                if (n == 1) {
                                    assert java.util.Arrays.equals(original, image.getPixelsRGBA()) : id;
                                    standard.accept(image);
                                    fullMips.accept(sprite);
                                }
                                if (n == 3) {
                                    compact.accept(image);
                                    compactMips.accept(sprite);
                                    // Release and rebuild mutate the sprite. Replay the other launch with fresh pixels.
                                    try (var fresh = loaders.get(n).loadSprite(id, resource)) {
                                        assert fresh != null && fresh.name().equals(id) && fresh.width() == sprite.width()
                                                && fresh.height() == sprite.height() : id;
                                        uncappedMips.accept(fresh);
                                    }
                                }
                                pixels[n] += (long) sprite.width() * sprite.height();
                            }
                        }
                    }
                }
            }
        }
        System.out.printf("%d PNGs, base RGBA MiB Standard %.2f -> %.2f, Compact %.2f -> %.2f%n", files,
                pixels[0] / 262144., pixels[1] / 262144., pixels[2] / 262144., pixels[3] / 262144.);
        standard.report("Standard");
        compact.report("Compact");
        fullMips.report("Standard");
        compactMips.report("Compact capped");
        uncappedMips.report("Compact uncapped");
        assert pixels[1] == pixels[0] && pixels[3] < pixels[2];
    }
}
