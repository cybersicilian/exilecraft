package com.cybersicilian.exile_core.client.perf;

import com.google.common.collect.ForwardingMap;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Array;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.Inflater;
import net.minecraft.resources.ResourceLocation;

/** Store cold, loader-owned meshes without retaining a pack, file handle or rendering context. */
public final class PackedMeshes extends ForwardingMap<String, Object[]> {
    private record Piece(ResourceLocation texture, int[] starts, float[] boxes, int vertices, int normals) {}
    private record Bone(String name, Piece[] pieces) {}
    private record Cold(List<Bone> bones, MethodHandle create, byte[] bytes) {}
    private Cold cold;
    private volatile Map<String, Object[]> live;

    private PackedMeshes(Cold cold) {
        this.cold = cold;
    }

    /** Only the loader's own ordinary access is used for its package-local record class. */
    public static Map<String, Object[]> pack(MethodHandles.Lookup owner, Map<String, Object[]> original) {
        if (original == null || original.getClass() != HashMap.class || original.isEmpty()) return original;
        try {
            var type = original.values().iterator().next().getClass().getComponentType();
            if (!type.isRecord() || type.getDeclaringClass() != owner.lookupClass() || !type.getSimpleName().equals("Pieza"))
                return original;
            var create = owner.findConstructor(type, MethodType.methodType(void.class,
                    ResourceLocation.class, float[].class, int[].class, float[].class, float[].class));
            var texture = owner.findVirtual(type, "textura", MethodType.methodType(ResourceLocation.class));
            var data = owner.findVirtual(type, "datos", MethodType.methodType(float[].class));
            var start = owner.findVirtual(type, "inicio", MethodType.methodType(int[].class));
            var boxes = owner.findVirtual(type, "cajas", MethodType.methodType(float[].class));
            var normal = owner.findVirtual(type, "normales", MethodType.methodType(float[].class));
            var bones = new ArrayList<Bone>(original.size());
            var output = new ByteArrayOutputStream();
            var deflater = new Deflater(Deflater.BEST_SPEED);
            var scratch = buffer();
            long raw = 0;
            try (var zip = new DeflaterOutputStream(output, deflater, 8192)) {
                for (var entry : original.entrySet()) {
                    var row = entry.getValue();
                    if (row.getClass().componentType() != type) return original;
                    var pieces = new Piece[row.length];
                    for (int n = 0; n < row.length; n++) {
                        var piece = row[n];
                        var vertices = (float[]) data.invoke(piece);
                        var normals = (float[]) normal.invoke(piece);
                        raw += 4L * vertices.length + 4L * normals.length;
                        pieces[n] = new Piece((ResourceLocation) texture.invoke(piece), (int[]) start.invoke(piece),
                                (float[]) boxes.invoke(piece), vertices.length, normals.length);
                        write(zip, scratch, vertices);
                        write(zip, scratch, normals);
                    }
                    bones.add(new Bone(entry.getKey(), pieces));
                }
            } finally {
                deflater.end();
            }
            if (output.size() + 32768L >= raw) return original;
            return new PackedMeshes(new Cold(bones, create, output.toByteArray()));
        } catch (Throwable incompatible) {
            if (incompatible instanceof Error error) throw error;
            return original;
        }
    }

    private static ByteBuffer buffer() {
        return ByteBuffer.allocate(32768).order(ByteOrder.LITTLE_ENDIAN);
    }

    private static void write(OutputStream stream, ByteBuffer scratch, float[] values) throws IOException {
        var copy = scratch.asFloatBuffer();
        for (int i = 0; i < values.length; i += copy.capacity()) {
            int count = Math.min(values.length - i, copy.capacity());
            copy.clear().put(values, i, count);
            stream.write(scratch.array(), 0, count * 4);
        }
    }

    private static float[] read(Inflater stream, ByteBuffer scratch, int size) throws DataFormatException {
        var result = new float[size];
        var copy = scratch.asFloatBuffer();
        for (int i = 0; i < size; i += copy.capacity()) {
            int count = Math.min(size - i, copy.capacity());
            int offset = 0;
            while (offset < count * 4) {
                int bytes = stream.inflate(scratch.array(), offset, count * 4 - offset);
                if (bytes == 0) throw new DataFormatException("Truncated vertices");
                offset += bytes;
            }
            copy.clear().get(result, i, count);
        }
        return result;
    }

    @Override
    protected Map<String, Object[]> delegate() {
        var ready = live;
        return ready != null ? ready : restore();
    }

    private synchronized Map<String, Object[]> restore() {
        if (live != null) return live;
        var result = LinkedHashMap.<String, Object[]>newLinkedHashMap(cold.bones.size());
        var scratch = buffer();
        var zip = new Inflater();
        try {
            zip.setInput(cold.bytes);
            for (var bone : cold.bones) {
                var row = (Object[]) Array.newInstance(cold.create.type().returnType(), bone.pieces.length);
                for (int n = 0; n < row.length; n++) {
                    var p = bone.pieces[n];
                    row[n] = cold.create.invoke(p.texture, read(zip, scratch, p.vertices),
                            p.starts, p.boxes, read(zip, scratch, p.normals));
                }
                result.put(bone.name, row);
            }
            if (zip.inflate(scratch.array(), 0, 1) != 0 || !zip.finished() || zip.getRemaining() != 0)
                throw new DataFormatException("Unexpected vertex block size");
        } catch (Throwable failure) {
            if (failure instanceof Error error) throw error;
            throw new IllegalStateException("Mesh restore failed", failure);
        } finally {
            zip.end();
        }
        cold = null;
        live = result;
        return result;
    }
}
