package com.cybersicilian.exile_core.client.perf;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.AbstractSet;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.Spliterator;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;
import net.minecraft.resources.ResourceLocation;

/** Read-only ordered snapshot for a large, rarely opened resource browser. No supplier, pack or stream is retained. */
public final class PackedLocations extends AbstractSet<ResourceLocation> {
    private final int count;
    private byte[] compressed;
    private volatile Set<ResourceLocation> live;

    private PackedLocations(LinkedHashSet<ResourceLocation> source) throws IOException {
        count = source.size();
        var out = new ByteArrayOutputStream();
        var deflater = new Deflater(Deflater.BEST_SPEED);
        try (var zip = new DeflaterOutputStream(out, deflater, 8192);
             var data = new DataOutputStream(new BufferedOutputStream(zip, 32768))) {
            String last = null;
            for (var id : source) {
                if (id == null || !ResourceLocation.isValidPath(id.getPath()))
                    throw new IOException("Non-standard resource identifier");
                var ns = id.getNamespace();
                boolean changed = !ns.equals(last);
                data.writeBoolean(changed);
                if (changed) {
                    if (!ResourceLocation.isValidNamespace(ns)) throw new IOException("Non-standard resource namespace");
                    data.writeUTF(ns);
                    last = ns;
                }
                data.writeUTF(id.getPath());
            }
        } finally {
            deflater.end();
        }
        compressed = out.toByteArray();
    }

    /** Return null to keep the caller's normal defensive copy for small indexes or unsupported names. */
    public static Set<ResourceLocation> snapshot(LinkedHashSet<ResourceLocation> source) {
        if (source.size() < 4096 || source.getClass() != LinkedHashSet.class) return null;
        try {
            return Collections.unmodifiableSet(new PackedLocations(source));
        } catch (IOException e) {
            return null;
        }
    }

    private Set<ResourceLocation> open() {
        var ready = live;
        return ready != null ? ready : restore();
    }

    /** Recreate the exact encounter order once, including across concurrent picker reads. */
    private synchronized Set<ResourceLocation> restore() {
        if (live != null) return live;
        var result = LinkedHashSet.<ResourceLocation>newLinkedHashSet(count);
        try (var zip = new InflaterInputStream(new ByteArrayInputStream(compressed));
             var in = new DataInputStream(new BufferedInputStream(zip, 32768))) {
            String ns = null;
            for (int i = 0; i < count; i++) {
                if (in.readBoolean()) ns = in.readUTF();
                result.add(ResourceLocation.fromNamespaceAndPath(ns, in.readUTF()));
            }
            if (result.size() != count || in.read() != -1) throw new IOException("Unexpected resource index size");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        live = result;
        compressed = null;
        return result;
    }

    @Override public int size() { return count; }
    @Override public Iterator<ResourceLocation> iterator() { return open().iterator(); }
    @Override public boolean contains(Object key) { return open().contains(key); }
    @Override public Spliterator<ResourceLocation> spliterator() { return open().spliterator(); }
}
