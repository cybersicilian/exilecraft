package com.cybersicilian.exile_core.budget;

import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/** Read the generated v3 layout only. The mod owns migration, recovery and all writes. */
public final class HullSettings {
    private HullSettings() {}

    private static final int LIMIT = 1024;

    // One palette per load or packet. Bound the extra index for custom worlds with mostly distinct rules.
    public static final class Palette {
        private final Map<Object, Object> known = new HashMap<>();

        public Object share(Object rule) {
            if (known.size() >= LIMIT) return known.getOrDefault(rule, rule);
            var previous = known.putIfAbsent(rule, rule);
            return previous == null ? rule : previous;
        }
    }

    public static Map<String, Object> read(Path path, MethodHandles.Lookup owner) {
        if (!Files.isRegularFile(path)) return null;
        try (var input = new JsonReader(Files.newBufferedReader(path))) {
            // Resolve the optional mod's public record once, with its own class loader.
            var type = owner.findClass(owner.lookupClass().getName() + "$HullProperty");
            if (!type.isRecord()) return null;
            var make = owner.findConstructor(type, MethodType.methodType(void.class, int.class, float.class));
            var palette = new Palette();
            var chances = new HashMap<String, Float>();
            // This temporary map is read only by load(). Generated rows average 104 bytes.
            // Size is just a hint. Keep insertion order without one node per block.
            int expected = (int) Math.min(65536, Files.size(path) / 104);
            var entries = new Object2ObjectLinkedOpenHashMap<String, Object>(expected, 0.85f);
            input.beginObject();
            if (!"_README".equals(input.nextName()) || input.peek() != JsonToken.STRING) return null;
            input.skipValue();
            if (!"_version".equals(input.nextName()) || input.peek() != JsonToken.NUMBER
                    || !"3".equals(input.nextString())) return null;
            while (input.hasNext()) {
                String id = input.nextName();
                if (id.startsWith("_") || entries.size() >= 100_000) return null;
                input.beginObject();
                if (!"maxWaterDepth".equals(input.nextName()) || input.peek() != JsonToken.NUMBER) return null;
                int depth = Integer.parseInt(input.nextString());
                if (!"implosionChance".equals(input.nextName()) || input.peek() != JsonToken.NUMBER) return null;
                String text = input.nextString();
                Float chance = chances.get(text);
                if (chance == null) {
                    chance = Math.max(0f, Math.min(1f, Float.parseFloat(text)));
                    if (chances.size() < LIMIT) chances.put(text, chance);
                }
                input.endObject();
                Object rule = make.invoke(depth, chance.floatValue());
                if (entries.put(id, palette.share(rule)) != null) return null;
            }
            input.endObject();
            return input.peek() == JsonToken.END_DOCUMENT ? entries : null;
        } catch (Throwable failure) {
            // MethodHandle.invoke declares Throwable. Propagate VM errors and let the original
            // loader handle I/O, class layout mismatches and unexpected JSON without publishing a prefix.
            if (failure instanceof Error error) throw error;
            return null;
        }
    }
}
