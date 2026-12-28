package com.cybersicilian.exile_wilderness.client.sky;

import java.util.Random;
import java.util.zip.CRC32;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.world.phys.Vec3;

public final class CheckCloudGrid {
    public static void main(String[] args) {
        var random = new Random(3709);
        CloudGrid grid = new CloudGrid(64);
        float[] cover = new float[65*65];
        long checked = 0;
        for (int pass = 0; pass < 96; pass++) {
            float radius = switch ((pass / 2) % 3) {
                case 0 -> 86.4f;
                case 1 -> 172.8f;
                default -> 431.33f;
            };
            float r = random.nextFloat(), g = random.nextFloat(), b = random.nextFloat(), opacity = random.nextFloat();
            for (int i = 0; i < cover.length; i++)
                grid.alpha[i] = cover[i] = i < 2 ? i : random.nextFloat();
            grid.shade(radius, 224, r, g, b, opacity);
            for (int i = 0; i < cover.length; i++) {
                float k = cover[i], shade = .92f + (.72f - .92f) * k;
                float step = 2 * radius / 64;
                float rim = DeckMesh.rim(i / 65 * step - radius, i % 65 * step - radius, radius);
                equal(grid.height[i], 224 + 6f * (1 - k));
                equal(grid.red[i], r * shade);
                equal(grid.green[i], g * shade);
                equal(grid.blue[i], b * shade);
                equal(grid.alpha[i], k * opacity * rim);
                checked += 5;
            }
        }
        // Exercise the optimizing compiler independently of the parity pass.
        for (int i = 0; i < 6000; i++) {
            System.arraycopy(cover, 0, grid.alpha, 0, cover.length);
            grid.shade(128f, 224, .3f, .8f, 1, .75f);
        }
        equal(grid.alpha[2112], cover[2112] * .75f);
        System.out.println(checked + " cloud components match bitwise");
        var crc = new CRC32();
        try (var storage = new ByteBufferBuilder(512 * 1024)) {
            for (int pass = 0; pass < 12; pass++) {
                var builder = new BufferBuilder(storage, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL);
                var tint = new Vec3(.7, .81, .625);
                float radius = 75.5f + pass * 10;
                if (pass % 3 == 0) {
                    DeckMesh.sea(builder, -2300, 192, 132, tint, radius, 210, .45f, (x,z,out) -> {
                        out[0] = .3f;
                        out[1] = .45f;
                        out[2] = (float)Math.sin(x);
                    });
                } else {
                    DeckMesh.underside(builder, 9000, -421, 251.2, tint, radius, 214, .53f,
                            (x,z) -> (float)(Math.cos(x * .3 + z * .4) * .5 + .5));
                }
                try (var mesh = builder.buildOrThrow()) {
                    var data = mesh.vertexBuffer();
                    // The final byte of each normal is padding with unspecified contents.
                    while (data.hasRemaining()) {
                        for (int i = 0; i < 27; i++) crc.update(data.get());
                        data.get();
                    }
                }
            }
        }
        System.out.println("12 sea and underside meshes CRC32 " + Long.toHexString(crc.getValue()));
    }

    private static void equal(float a, float b) {
        if (Float.floatToRawIntBits(a) != Float.floatToRawIntBits(b))
            throw new AssertionError(a + " != " + b);
    }
}
