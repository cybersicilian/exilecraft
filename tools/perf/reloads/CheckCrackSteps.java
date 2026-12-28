package com.cybersicilian.exile_frontier.client;

import com.mojang.blaze3d.platform.NativeImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.resources.FallbackResourceManager;
import net.minecraft.server.packs.resources.ResourceProvider;

/** Compare the production cutout path to the original eager algorithm. */
public final class CheckCrackSteps {
    private static final class Tracking extends TextureManager {
        int registered, released;
        Tracking(FallbackResourceManager resources) { super(resources); }
        @Override public void register(ResourceLocation id, AbstractTexture texture) {
            super.register(id, texture);
            registered++;
        }
        @Override public void release(ResourceLocation id) {
            assert getTexture(id, null) != null;
            super.release(id);
            released++;
        }
        DynamicTexture at(ResourceLocation id) { return (DynamicTexture) getTexture(id, null); }
    }

    static void compare(NativeImage src, NativeImage actual, int k) {
        assert src.getWidth() == actual.getWidth() && src.getHeight() == actual.getHeight();
        int threshold = Math.round(255f * (1f - k / 8f));
        for (int y = 0; y < src.getHeight(); y++) {
            for (int x = 0; x < src.getWidth(); x++) {
                int pixel = src.getPixelRGBA(x, y);
                int a = pixel >>> 24;
                int expected = a > 0 && a >= threshold ? pixel | 0xff000000 : 0;
                assert actual.getPixelRGBA(x, y) == expected;
            }
        }
    }

    public static void check(Path root) throws Exception {
        var resources = new FallbackResourceManager(PackType.CLIENT_RESOURCES, "exile_frontier");
        resources.push(new PathPackResources(new PackLocationInfo("mod/exile_frontier", null, null, Optional.empty()), root));
        var textures = new Tracking(resources);
        boolean lazy = Boolean.parseBoolean(System.getProperty("exilecraft.optimize.damageSheets", "true"));
        int maps = 0;
        ResourceLocation last = null;
        var folder = root.resolve("assets/exile_frontier");
        try (var files = Files.walk(folder.resolve("textures"))) {
            for (var file : files.filter(p -> p.toString().endsWith("_cracks.png")).toList()) {
                var map = ResourceLocation.fromNamespaceAndPath("exile_frontier", folder.relativize(file).toString());
                last = map;
                maps++;
                try (var src = NativeImage.read(resources.open(map))) {
                    int before = textures.registered;
                    int requests = 0;
                    for (int k : new int[]{5, 1, 8, 2, 3, 7, 4, 6}) {
                        var at = CrackSteps.sheet(map, k, resources, textures);
                        assert at != null && at.equals(CrackSteps.sheet(map, k, ResourceProvider.EMPTY, textures));
                        assert textures.registered == before + (lazy ? ++requests : 8);
                        compare(src, textures.at(at).getPixels(), k);
                    }
                }
                var hot = CrackSteps.sheet(map, 5, resources, textures);
                var cold = CrackSteps.sheet(map, 8, resources, textures);
                var held = textures.at(hot);
                var unused = textures.at(cold);
                CrackSteps.sweep(textures);
                assert textures.registered - textures.released == 8;
                for (int i = 0; i < 3; i++) {
                    assert hot.equals(CrackSteps.sheet(map, 5, ResourceProvider.EMPTY, textures));
                    CrackSteps.sweep(textures);
                    assert textures.at(hot) == held;
                    assert textures.registered - textures.released == (lazy ? 1 : 8);
                }
                assert (unused.getPixels() == null) == lazy;
                assert cold.equals(CrackSteps.sheet(map, 8, resources, textures));
                try (var src = NativeImage.read(resources.open(map))) {
                    compare(src, textures.at(cold).getPixels(), 8);
                }
                CrackSteps.sweep(textures);
                CrackSteps.sweep(textures);
                assert textures.registered - textures.released == (lazy ? 0 : 8);
                CrackSteps.clear(textures);
                assert textures.released == textures.registered;
            }
        }
        assert maps > 0;
        System.out.println("PASS idle sweep, active retention and full reactivation for " + maps + " maps");
        var pack = Path.of("pack-" + Boolean.getBoolean("exilecraft.compact"));
        Path target = pack.resolve("assets/exile_frontier").resolve(last.getPath());
        Files.createDirectories(target.getParent());
        resources.push(new PathPackResources(new PackLocationInfo("file/cracks", null, null, Optional.empty()), pack));
        assert CrackSteps.sheet(last, 2, ResourceProvider.EMPTY, textures) == null;
        CrackSteps.clear(textures);
        for (int i = 0; i < 20; i++) {
            try (var image = new NativeImage(256, 1, true)) {
                for (int x = 0; x < 256; x++) image.setPixelRGBA(x, 0, (x << 24) | i);
                Files.write(target, image.asByteArray());
                int k = 1 + i % 8;
                var at = CrackSteps.sheet(last, k, resources, textures);
                var generated = textures.at(at);
                compare(image, generated.getPixels(), k);
                assert textures.registered - textures.released == (lazy ? 1 : 8);
                CrackSteps.clear(textures);
                CrackSteps.clear(textures);
                assert generated.getPixels() == null && textures.at(at) == null;
            }
        }
        Files.delete(target);
        var at = CrackSteps.sheet(last, 2, resources, textures);
        try (var original = NativeImage.read(resources.open(last))) {
            compare(original, textures.at(at).getPixels(), 2);
        }
        var replacement = new DynamicTexture(new NativeImage(4, 4, true));
        textures.register(at, replacement);
        assert CrackSteps.sheet(last, 2, resources, textures) == null;
        CrackSteps.sweep(textures);
        CrackSteps.sweep(textures);
        CrackSteps.clear(textures);
        assert textures.at(at) == replacement && replacement.getPixels() != null;
        textures.release(at);
        System.out.println("PASS " + maps + " maps x 8 steps, sparse reloads, alpha thresholds, missing/replaced textures");
    }
}
