package com.cybersicilian.exile_core.client.perf;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.ByteArrayInputStream;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.atlas.SpriteResourceLoader;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceMetadata;

/** Exercise native image ownership without GL. Never add these checks to the client classpath. */
final class CheckSpriteMips {
    private static final SpriteResourceLoader SOURCE = SpriteResourceLoader.create(List.of(AnimationMetadataSection.SERIALIZER));

    private final int depth;
    private long released;
    private int count;

    CheckSpriteMips(int depth) {
        this.depth = depth;
    }

    void accept(SpriteContents sprite) {
        if (!(sprite instanceof StaticSprite candidate)) return;
        candidate.increaseMipLevel(depth);
        long bytes = verify(candidate, false);
        if (bytes > 0) count++;
        released += bytes;
    }

    void report(String profile) {
        System.out.printf("%s: %,d static sprites, %.2f MiB secondary native images released%n",
                profile, count, released / 1048576.);
        assert released > 0;
    }

    private static long verify(StaticSprite sprite, boolean checkClosed) {
        var all = sprite.byMipLevel;
        var base = sprite.getOriginalImage();
        var pixels = Arrays.stream(all).map(NativeImage::getPixelsRGBA).toArray(int[][]::new);
        sprite.finishUpload(true);
        if (sprite.byMipLevel == all) return 0; // Unsupported layout stays intact.
        assert sprite.byMipLevel.length == 1 && sprite.byMipLevel[0] == base && sprite.getOriginalImage() == base;
        long bytes = 0;
        for (int i = 1; i < all.length; i++) {
            bytes += 4L * pixels[i].length;
            if (!checkClosed) continue;
            try {
                all[i].getPixelRGBA(0, 0);
                throw new AssertionError("Unreleased mip " + sprite.name());
            } catch (IllegalStateException expected) {
                // NativeImage checks for closed images before reading memory.
            }
        }
        sprite.prepareUpload();
        assert sprite.byMipLevel.length == all.length;
        for (int i = 0; i < all.length; i++)
            assert Arrays.equals(sprite.byMipLevel[i].getPixelsRGBA(), pixels[i]) : sprite.name();
        var restored = sprite.byMipLevel;
        sprite.finishUpload(true);
        sprite.prepareUpload();
        assert restored == sprite.byMipLevel : "Repeat uploads must not regenerate";
        return bytes;
    }

    static void controls(PerfProfiles profiles) throws Exception {
        byte[] bytes;
        try (var img = new NativeImage(64, 64, false)) {
            for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++)
                img.setPixelRGBA(x, y, x * 0x01020409 ^ y * 0x0a105301);
            bytes = img.asByteArray();
        }
        // A solid texture is always eligible. The alpha gradient above can trip coverage guards.
        byte[] solid;
        try (var image = new NativeImage(256, 256, true)) {
            image.fillRect(0, 0, 256, 256, -1);
            solid = image.asByteArray();
        }
        var id = ResourceLocation.parse("sample:block/check");
        var pack = InstalledAssets.pack("mod/sample");
        var reducible = new Resource(pack, () -> new ByteArrayInputStream(solid));
        var original = new Resource(pack, () -> new ByteArrayInputStream(bytes));
        var user = new Resource(InstalledAssets.pack("file/check.zip"), original::open);
        var animated = new Resource(pack, original::open, () -> ResourceMetadata.fromJsonStream(
                new ByteArrayInputStream("{\"animation\":{\"width\":32,\"height\":32}}".getBytes(java.nio.charset.StandardCharsets.UTF_8))));
        for (boolean compact : new boolean[]{false, true}) {
            var loader = CompactSprites.wrap(SOURCE, profiles, compact);
            try (var sprite = loader.loadSprite(id, original); var custom = loader.loadSprite(id, original, SpriteContents::new);
                 var override = loader.loadSprite(id, user); var anim = loader.loadSprite(id, animated);
                 var other = loader.loadSprite(ResourceLocation.parse("other:item/test"), original)) {
                assert sprite instanceof StaticSprite;
                assert custom.getClass() == SpriteContents.class && override.getClass() == SpriteContents.class;
                assert anim.getClass() == SpriteContents.class && other.getClass() == SpriteContents.class;
                sprite.increaseMipLevel(compact ? 2 : 4);
                assert verify((StaticSprite) sprite, true) > 0;
            }
            try (var sprite = loader.loadSprite(id, original)) {
                var raw = (StaticSprite) sprite;
                raw.finishUpload(true);
                assert raw.byMipLevel.length == 1;
                raw.increaseMipLevel(2);
                raw.finishUpload(true);
                assert raw.byMipLevel.length == 1;
            }
            var trmt = new Resource(InstalledAssets.pack("mod/trmt"), original::open);
            try (var sprite = loader.loadSprite(ResourceLocation.parse("trmt:block/test"), trmt)) {
                assert sprite.getClass() == SpriteContents.class;
            }
            try (var queued = (StaticSprite) loader.loadSprite(id, original)) {
                queued.increaseMipLevel(2);
                var images = queued.byMipLevel;
                queued.finishUpload(false);
                queued.finishUpload(true);
                assert images == queued.byMipLevel && images.length == 3;
                images[2].getPixelRGBA(0, 0);
            }
            for (boolean reduce : new boolean[]{false, true}) {
                for (boolean release : new boolean[]{false, true}) {
                    System.setProperty("exilecraft.optimize.textures", Boolean.toString(reduce));
                    System.setProperty("exilecraft.optimize.spriteMips", Boolean.toString(release));
                    try (var sprite = CompactSprites.wrap(SOURCE, profiles, compact).loadSprite(id, reducible)) {
                        assert (sprite instanceof StaticSprite) == release;
                        assert sprite.width() == (reduce ? 32 : 256) : sprite.width();
                    } finally {
                        System.clearProperty("exilecraft.optimize.textures");
                        System.clearProperty("exilecraft.optimize.spriteMips");
                    }
                }
            }
            System.setProperty("exilecraft.optimize.spriteMips", "true");
            System.setProperty("exilecraft.keepSpriteMips", "true");
            try (var sprite = CompactSprites.wrap(SOURCE, profiles, compact).loadSprite(id, original)) {
                assert sprite.getClass() == SpriteContents.class;
            } finally {
                System.clearProperty("exilecraft.keepSpriteMips");
                System.clearProperty("exilecraft.optimize.spriteMips");
            }
        }
        System.out.println("PASS repeated upload, exact pixels, close, no mips, custom constructor, packs, animations and bypass");
    }
}
