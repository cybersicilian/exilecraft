import ca.fxco.moreculling.api.quad.QuadOpacity;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import net.caffeinemc.mods.sodium.client.model.quad.BakedQuadView;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;

/** Same warmed JVM, same sprite and vertex inputs, independent woven BakedQuad classes. */
public final class FaceReads extends ClassLoader {
    public interface Pass { int read(int step, int mask); }

    public static final class Reader implements Pass {
        private final BakedQuad[] faces = new BakedQuad[65536];
        public Reader(int[][] vertices, TextureAtlasSprite[] tiles) {
            var directions = Direction.values();
            for (int i = 0; i < faces.length; i++) {
                int k = i * 317 & 65535;
                faces[i] = new BakedQuad(vertices[k], -1, directions[k % 6], tiles[k & 255], true);
                assert ((QuadOpacity) faces[i]).moreculling$getTextureTranslucency() == tiles[k & 255].translucent;
            }
        }

        public int read(int step, int mask) {
            int total = 0;
            for (int i = 0; i < 1048576; i++) {
                var face = faces[i * step & mask];
                total += ((BakedQuadView) face).getFlags() + (((QuadOpacity) face).moreculling$getTextureTranslucency() ? 8 : 0);
            }
            return total;
        }
    }

    private Class<?> define(String name, byte[] bytes) {
        return defineClass(name, bytes, 0, bytes.length);
    }

    private Pass load(String mode, int[][] vertices, TextureAtlasSprite[] tiles) throws Exception {
        String quad = "net.minecraft.client.renderer.block.model.BakedQuad";
        define(quad, Files.readAllBytes(Path.of(mode, quad.replace('.', '/') + ".class")));
        String reader = "FaceReads$Reader";
        try (var stream = getSystemResourceAsStream(reader + ".class")) {
            return (Pass) define(reader, stream.readAllBytes())
                    .getConstructor(int[][].class, TextureAtlasSprite[].class).newInstance(vertices, tiles);
        }
    }

    public static void main(String[] args) throws Exception {
        var tiles = new TextureAtlasSprite[256];
        Arrays.setAll(tiles, TextureAtlasSprite::new);
        int[][] data = new int[65536][32];
        var random = new java.util.Random(3798);
        for (var v : data) for (int i = 0; i < 32; i += 8) {
            for (int j = 0; j < 3; j++) v[i + j] = Float.floatToRawIntBits(random.nextBoolean() ? 1f : 0f);
        }
        var runs = new Pass[]{new FaceReads().load("stock", data, tiles), new FaceReads().load("packed", data, tiles)};
        var clock = ManagementFactory.getThreadMXBean();
        for (int mask : new int[]{4095, 65535}) for (int step : new int[]{1, 317}) {
            int expected = runs[0].read(step, mask);
            var times = new long[2][16];
            int wins = 0;
            for (int round = -12; round < 16; round++) {
                for (int j = 0; j < 2; j++) {
                    int mode = (round & 1) ^ j;
                    long start = clock.getCurrentThreadCpuTime();
                    int actual = runs[mode].read(step, mask);
                    long cost = clock.getCurrentThreadCpuTime() - start;
                    assert actual == expected;
                    if (round >= 0) times[mode][round] = cost;
                }
                if (round >= 0 && times[1][round] < times[0][round]) wins++;
            }
            for (var series : times) Arrays.sort(series);
            System.out.printf("PAIRED n=%d stride=%d sum=%d stock=%.3f packed=%.3f faster=%d/16%n",
                    mask + 1, step, expected, (times[0][7]+times[0][8])/2e6, (times[1][7]+times[1][8])/2e6, wins);
        }
    }
}
