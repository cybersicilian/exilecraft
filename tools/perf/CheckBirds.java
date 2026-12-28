package com.cybersicilian.exile_wilderness.client.migrants;

import com.mojang.blaze3d.vertex.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import org.joml.Vector3f;

/** Compare the instanced mesh against the original Minecraft vertex writer, including triangle order. */
public final class CheckBirds {
    public static void main(String[] args) {
        ByteBuffer shape = ByteBuffer.allocate(BirdShape.STRIDE * BirdShape.TRIANGLE_VERTICES).order(ByteOrder.nativeOrder());
        BirdShape.triangles(shape);
        assert !shape.hasRemaining();
        var batch = new BirdBatch();
        for (int i = 0; i < BirdShape.CAPACITY; i++) batch.add(i, 1, 2, 3, 4, 5, 255);
        assert batch.bytes() == BirdShape.INSTANCE_BYTES * BirdShape.CAPACITY;
        batch.clear();
        assert batch.bytes() == 0;
        int[] triangle = {0,1,2,2,3,0};
        try (var bytes = new ByteBufferBuilder(4096)) {
            for (int i = 0; i < 256; i++) {
                var builder = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
                Vector3f pos = new Vector3f(i - 123.25f, i/7f - 18, -i/11f);
                Vector3f fwd = new Vector3f((float)Math.cos(i),0,(float)Math.sin(i));
                Vector3f side = new Vector3f(-fwd.z,0,fwd.x);
                float beat = .55f * (float)Math.sin(i * .3);
                Flocks.bird(builder, pos, fwd, side, beat, i);
                try (var mesh = builder.buildOrThrow()) {
                    var reference = mesh.vertexBuffer().order(ByteOrder.nativeOrder());
                    assert reference.remaining() == 384;
                    shape.rewind();
                    for (int j = 0; j < BirdShape.TRIANGLE_VERTICES; j++) {
                        int offset = (j / 6 * 4 + triangle[j % 6]) * 16;
                        float f = shape.getFloat(), s = shape.getFloat(), y = shape.getFloat(), weight = shape.getFloat();
                        assert pos.x + fwd.x * f + side.x * s == reference.getFloat(offset);
                        assert pos.y + (y + weight * beat) == reference.getFloat(offset+4);
                        assert pos.z + fwd.z * f + side.z * s == reference.getFloat(offset+8);
                        for (int c = 0; c < 3; c++) assert shape.get() == reference.get(offset+12+c);
                        assert shape.get() == (byte)255 && reference.get(offset+15) == (byte)i;
                    }
                }
            }
        }
        System.out.println("256 poses, 9216 triangle vertices, maximum batch and reset OK");
    }
}
