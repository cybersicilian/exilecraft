package com.cybersicilian.exile_core.client.perf;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.BufferedWriter;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.AbstractMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

/**
 * A detached, editable Gson round trip for a cold copy of a string-keyed map. Entries use the
 * supplied codec's encoding rules, including omission of nulls. First access materializes a normal
 * map and releases the compressed copy. Writes require the same coordination as for that map.
 */
public final class PackedMap<V> extends AbstractMap<String, V> {
    private final TypeToken<Map<String, V>> type;
    private final Gson codec;
    private byte[] saved;
    private Map<String, V> live;

    public PackedMap(Gson codec, TypeToken<Map<String, V>> type, Map<String, V> source) throws IOException {
        this.codec = Objects.requireNonNull(codec);
        this.type = Objects.requireNonNull(type);
        Objects.requireNonNull(source);
        var out = new ByteArrayOutputStream();
        var compressor = new Deflater(Deflater.BEST_SPEED);
        // Report malformed Unicode so the caller can preserve it with the original in-memory copy.
        try (var zip = new DeflaterOutputStream(out, compressor, 8192);
             var writer = new BufferedWriter(new OutputStreamWriter(zip, StandardCharsets.UTF_8.newEncoder()))) {
            codec.toJson(source, type.getType(), writer);
        } finally {
            compressor.end();
        }
        saved = out.toByteArray();
    }

    private synchronized Map<String, V> open() {
        if (live != null) return live;
        // Only inflate data produced by the constructor above.
        try (var stream = new InflaterInputStream(new ByteArrayInputStream(saved));
             var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            live = Objects.requireNonNull(codec.fromJson(reader, type));
            saved = null;
            return live;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override public int size() { return open().size(); }
    @Override public boolean containsKey(Object key) { return open().containsKey(key); }
    @Override public V get(Object key) { return open().get(key); }
    @Override public V put(String key, V value) { return open().put(key, value); }
    @Override public V remove(Object key) { return open().remove(key); }
    @Override public Set<Entry<String, V>> entrySet() { return open().entrySet(); }
}
