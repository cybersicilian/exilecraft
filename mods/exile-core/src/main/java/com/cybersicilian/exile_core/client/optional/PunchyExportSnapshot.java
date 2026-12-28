package com.cybersicilian.exile_core.client.optional;

import com.cybersicilian.exile_core.client.perf.PackedMap;
import com.google.gson.*;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.util.Map;
import punchy.config.PunchyTuningConfig.Data;
import punchy.config.PunchyTuningConfig.SpecificEntry;

/** Keep an independent copy for export without rebuilding all the expanded item rules at each reload. */
public final class PunchyExportSnapshot {
    private PunchyExportSnapshot() {}

    private static final TypeToken<Map<String, SpecificEntry>> ITEMS = new TypeToken<>() {};
    private static final Gson HEADER = new GsonBuilder().addSerializationExclusionStrategy(new ExclusionStrategy() {
        @Override public boolean shouldSkipClass(Class<?> type) { return false; }
        @Override public boolean shouldSkipField(FieldAttributes f) {
            return f.getDeclaringClass() == Data.class && f.getName().equals("itemSpecific");
        }
    }).create();
    // Punchy 3.2c creates a plain Gson with pretty printing. Omit whitespace for this in-memory copy.
    private static final Gson DATA = new Gson();

    public static Data copy(Data source) throws IOException {
        Data copy = DATA.fromJson(HEADER.toJsonTree(source), Data.class);
        copy.itemSpecific = new PackedMap<>(DATA, ITEMS, source.itemSpecific);
        return copy;
    }
}
