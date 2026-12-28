package com.cybersicilian.exile_core.client.perf;

import com.mojang.blaze3d.platform.NativeImage;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceMetadata;
import org.lwjgl.stb.*;
import static org.lwjgl.stb.STBRectPack.*;

/** Post-pack replay. No GL context. Use the three real finder implementations after weaving. */
public final class CheckAtlasRows {
    record Tile(int width, int height, ResourceLocation name) implements Stitcher.Entry {}

    private static final class Icon extends TextureAtlasSprite {
        Icon(int w, int h, int x, int y, SpriteContents s) { super(AtlasRows.BLOCKS, s, w, h, x, y); }
    }

    private static void controls() {
        Tile tile = new Tile(32, 32, ResourceLocation.parse("sample:tile"));
        var pack = new Stitcher<Tile>(8192, 8192, 2) {
            @Override public void gatherSprites(Stitcher.SpriteLoader<Tile> loader) {
                loader.load(tile, 0, 4096);
            }
        };
        assert AtlasRows.height(pack, 8192, 2) == (AtlasRows.ENABLED ? 4352 : 8192);
        assert AtlasRows.height(pack, 6144, 2) == 6144;
        assert AtlasRows.height(pack, 8192, 9) == 8192;
        var empty = new Stitcher<Tile>(8192, 8192, 2);
        assert AtlasRows.height(empty, 8192, 2) == 8192;
        for (int y : new int[]{-4, 1, 8192, 8160}) {
            var bounds = new AtlasRows.Bounds<Tile>(8192, 2);
            bounds.load(tile, 0, y);
            assert bounds.height() == 8192;
        }
    }

    private static int countNodes(Object node, Field[] fields) throws Exception {
        if (node == null || node instanceof TextureAtlasSprite) return 0;
        int count = 1;
        for (var field : fields) count += countNodes(field.get(node), fields);
        return count;
    }

    private static void probe(String name, Map<ResourceLocation, TextureAtlasSprite> icons) throws Exception {
        Class<?> type = Class.forName(name);
        var ctor = type.getDeclaredConstructor(Map.class, TextureAtlas.class);
        Method find = type.getDeclaredMethod("find", float.class, float.class);
        ctor.setAccessible(true);
        find.setAccessible(true);
        Object index = ctor.newInstance(icons, null);
        Field root = type.getDeclaredField("root");
        root.setAccessible(true);
        Field[] branches = Arrays.stream(root.getType().getDeclaredFields())
                .filter(field -> field.getType() == Object.class).toArray(Field[]::new);
        assert branches.length == 4;
        for (var branch : branches) branch.setAccessible(true);
        int nodes = countNodes(root.get(index), branches);
        assert nodes > 0 && nodes < 10L * icons.size() : nodes;
        int queries = 0;
        for (var sprite : icons.values()) {
            for (float delta : new float[]{0.05f, 0.5f, 0.95f}) {
                var hit = find.invoke(index, sprite.getU(delta), sprite.getV(delta));
                if (hit != sprite) throw new AssertionError(name + " " + sprite + " " + delta);
                queries++;
            }
        }
        System.out.println(name + " hits=" + queries + " nodes=" + nodes);
    }

    // Model the endpoints of a full-sprite quad. Sodium 0.8.13 CompactChunkVertex
    // rounds to 15 bits and adds an inward step. DefaultShaderInterface and
    // block_layer_opaque.vsh undo most of it. Eight subtexel bits is a test case.
    private static void precision(Collection<TextureAtlasSprite> sprites, int height) throws Exception {
        Class<?> encoder = Class.forName("net.caffeinemc.mods.sodium.client.render.chunk.vertex.format.impl.CompactChunkVertex");
        Method encode = encoder.getDeclaredMethod("encodeTexture", float.class, float.class);
        encode.setAccessible(true);
        float shrink = (float)(1.0 / 32768 - 1.0 / height / 256);
        int outside = 0;
        double worst = 0;
        for (var sprite : sprites) {
            float mid = (sprite.getV0() + sprite.getV1()) * .5f;
            for (boolean top : new boolean[]{true, false}) {
                int y = sprite.getY() + (top ? 0 : sprite.contents().height());
                int bits = (int)encode.invoke(null, mid, top ? sprite.getV0() : sprite.getV1());
                float decoded = (bits & 32767) / 32768f + ((bits & 32768) == 0 ? -shrink : shrink);
                double inward = ((double)decoded * height - y) * (top ? 1 : -1);
                if (inward < 0) outside++;
                worst = Math.max(worst, -inward);
            }
        }
        System.out.printf("Sodium model: %d/%d outward endpoints, max %.6f texel%n", outside, sprites.size()*2, worst);
        if (Integer.bitCount(height) == 1) assert outside == 0;
    }

    private static int align(int n, int mip) {
        int mask = (1 << mip) - 1;
        return (n + mask) & ~mask;
    }

    private static void check(String profile, List<Tile> tiles, int mip) throws Exception {
        long aligned = 0;
        for (var t : tiles) aligned += (long) align(t.width, mip) * align(t.height, mip);
        tiles.sort(Comparator.comparingInt((Tile t) -> align(t.height, mip))
                .thenComparingInt(t -> align(t.width, mip)).reversed().thenComparing(Tile::name));
        for (int[] dims : new int[][]{{8192,8192}, {16384,8192}, {16384,16384}}) {
            int w = dims[0], h = dims[1];
            try (var ctx = STBRPContext.malloc(); var nodes = STBRPNode.malloc(w);
                 var rs = STBRPRect.calloc(tiles.size())) {
                for (int j = 0; j < tiles.size(); j++) {
                    Tile tile = tiles.get(j);
                    rs.get(j).id(j).w(align(tile.width, mip)).h(align(tile.height, mip));
                }
                stbrp_init_target(ctx, w, h, nodes);
                if (stbrp_pack_rects(ctx, rs) == 0) continue;
                var pack = new Stitcher<Tile>(w, h, mip) {
                    @Override public void gatherSprites(Stitcher.SpriteLoader<Tile> loader) {
                        for (int j = 0; j < tiles.size(); j++) {
                            var rect = rs.get(j);
                            loader.load(tiles.get(rect.id()), rect.x(), rect.y());
                        }
                    }
                };
                int crop = AtlasRows.height(pack, h, mip);
                long saved = 0, bytes = 0;
                for (int m = 0; m <= mip; m++) {
                    bytes += 4L * (w >> m) * (crop >> m);
                    saved += 4L * (w >> m) * ((h - crop) >> m);
                }
                System.out.printf("%s: %,d tiles, aligned base %.3f MiB, allocated RGBA8 %.3f MiB%n",
                        profile, tiles.size(), aligned / 262144., bytes / 1048576.);
                System.out.printf("mip=%d %dx%d -> %dx%d, raw %.2f MiB saved%n", mip, w, h, w, crop, saved / 1048576.);
                var frames = new HashMap<Long, SpriteContents>();
                var occupied = new BitSet((w >> mip) * (crop >> mip));
                var icons = new LinkedHashMap<ResourceLocation, TextureAtlasSprite>();
                try {
                    pack.gatherSprites((tile, x, y) -> {
                        assert x >= 0 && y >= 0 && x + tile.width <= w && y + tile.height <= crop;
                        assert align(x, mip) == x && align(y, mip) == y;
                        for (int row = y; row < y + tile.height; row += 1 << mip) {
                            int start = (row >> mip) * (w >> mip) + (x >> mip);
                            int end = start + (align(tile.width, mip) >> mip);
                            int next = occupied.nextSetBit(start);
                            assert next < 0 || next >= end;
                            occupied.set(start, end);
                        }
                        long shape = ((long)tile.width << 32) | tile.height;
                        var image = frames.computeIfAbsent(shape, unused -> new SpriteContents(tile.name,
                                new FrameSize(tile.width, tile.height), new NativeImage(tile.width, tile.height, true),
                                ResourceMetadata.EMPTY));
                        var sprite = new Icon(w, crop, x, y, image);
                        assert Math.round(sprite.getV0() * crop) == y;
                        assert Math.round(sprite.getV1() * crop) == y + tile.height;
                        if (icons.put(tile.name, sprite) != null) throw new AssertionError(tile.name);
                    });
                    assert icons.size() == tiles.size();
                    precision(icons.values(), crop);
                    probe("net.fabricmc.fabric.impl.renderer.SpriteFinderImpl", icons);
                    probe("appeng.thirdparty.fabric.SpriteFinderImpl", icons);
                    probe("guideme.scene.export.SpriteFinder", icons);
                } finally { frames.values().forEach(SpriteContents::close); }
                return;
            }
        }
        throw new AssertionError("Atlas overflow");
    }

    public static void main(String[] args) throws Exception {
        if (!CheckAtlasRows.class.desiredAssertionStatus()) throw new IllegalArgumentException("Use -ea");
        if (System.getProperty("exilecraft.optimize.atlasRows") == null) assert !AtlasRows.ENABLED;
        controls();
        if (args.length == 0) return;
        for (int i : new int[]{2, 0}) {
            var tiles = new ArrayList<Tile>();
            for (String row : Files.readAllLines(Path.of(args[0]))) {
                String[] f = row.split(" ");
                tiles.add(new Tile(Integer.parseInt(f[i]), Integer.parseInt(f[i+1]), ResourceLocation.parse(f[4])));
            }
            if (i == 0) {
                check("Standard", tiles, 4);
            } else {
                // A dedicated GPU can lift the cap next launch. Start both sorts from the same order.
                check("Compact capped", new ArrayList<>(tiles), 2);
                check("Compact uncapped", tiles, 4);
            }
        }
    }
}
