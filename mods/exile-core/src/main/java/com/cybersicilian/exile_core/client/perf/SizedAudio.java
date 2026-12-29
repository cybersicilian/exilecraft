package com.cybersicilian.exile_core.client.perf;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.sounds.ChunkedSampleByteBuf;
import net.minecraft.client.sounds.FloatSampleSource;
import net.minecraft.client.sounds.JOrbisAudioStream;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceProvider;

/** Size hints only for complete decodes. The decoder remains the authority on sample count. */
public final class SizedAudio extends JOrbisAudioStream {
    private record Size(int encoded, int decoded) {}
    private static final Map<ResourceLocation, Size> SIZES = sizes();
    private final int capacity;

    public SizedAudio(InputStream input, int capacity) throws IOException {
        super(input);
        this.capacity = capacity;
    }

    private static Map<ResourceLocation, Size> sizes() {
        var sizes = new HashMap<ResourceLocation, Size>();
        var in = SizedAudio.class.getResourceAsStream("/exile_core/sound-sizes.tsv");
        if (in == null) return Map.of();
        try (var rows = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            for (String line; (line = rows.readLine()) != null;) {
                var fields = line.split("\\t");
                if (fields.length != 3) return Map.of();
                var id = ResourceLocation.tryParse(fields[0]);
                int encoded = Integer.parseInt(fields[1]);
                int decoded = Integer.parseInt(fields[2]);
                if (id == null || encoded <= 0 || decoded < 524288 || decoded > (32 << 20)
                        || (decoded & 1) != 0 || sizes.put(id, new Size(encoded, decoded)) != null) return Map.of();
            }
        } catch (IOException | NumberFormatException ignored) {
            return Map.of();
        }
        return sizes;
    }

    public static int capacity(ResourceLocation id, InputStream input, ResourceProvider provider) {
        Size size = SIZES.get(id);
        if (size == null) return 0;
        try {
            // available() can be just a lower bound. A mismatch only skips this optimization.
            if (input.available() != size.encoded) return 0;
        } catch (IOException ignored) {
            return 0;
        }
        return bundled(id, provider) ? size.decoded : 0;
    }

    static boolean bundled(ResourceLocation id, ResourceProvider provider) {
        if (!SIZES.containsKey(id)) return false;
        var resource = provider.getResource(id).orElse(null);
        return resource != null && resource.source() != null
                && ("mod/" + id.getNamespace()).equals(resource.sourcePackId());
    }

    @Override public ByteBuffer readAll() throws IOException {
        return collect(this, capacity);
    }

    static ByteBuffer collect(FloatSampleSource source, int capacity) throws IOException {
        // Keep vanilla sample conversion, growth and final flip even for a stale hint.
        var output = new ChunkedSampleByteBuf(capacity);
        while (source.readChunk(output)) {
            // A packet can yield zero samples. Only readChunk signals EOF.
        }
        return output.get();
    }
}
