package com.cybersicilian.exile_core.chemistry;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.lang.management.ManagementFactory;
import java.util.*;
import static java.nio.charset.StandardCharsets.UTF_8;

/** Runs against both versions of the real parser with the same packaged item table. */
public final class CheckMakeupRows {
    public static void main(String[] args) throws Exception {
        var table = MakeupData.base();
        var memory = ManagementFactory.getMemoryMXBean();
        for (int i = 0; i < 8; i++) {
            System.gc();
            Thread.sleep(200);
        }
        long heap = memory.getHeapMemoryUsage().getUsed();
        var rows = Collections.newSetFromMap(new IdentityHashMap<List<String>, Boolean>());
        var symbols = Collections.newSetFromMap(new IdentityHashMap<String, Boolean>());
        Set<String> raw = new HashSet<>();
        try (var reader = new InputStreamReader(MakeupData.class.getResourceAsStream(MakeupData.BASE), UTF_8)) {
            var items = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("items");
            if (items.size() != table.size() || items.size() == 0 || table != MakeupData.base()) throw new AssertionError();
            for (var entry : items.entrySet()) {
                String text = entry.getValue().getAsString();
                var row = table.get(entry.getKey());
                if (!List.of(text.split(" ")).equals(row)) throw new AssertionError(entry.getKey());
                rows.add(row);
                symbols.addAll(row);
                raw.add(text);
            }
        }
        if (Boolean.parseBoolean(args[0]) && rows.size() != raw.size()) throw new AssertionError();
        if (Boolean.getBoolean("exilecraft.compact") && Boolean.getBoolean("exilecraft.experiment.makeupSymbols")
                && symbols.size() != new HashSet<>(symbols).size()) throw new AssertionError("duplicate symbols");
        try { rows.iterator().next().add("X"); throw new AssertionError(); }
        catch (UnsupportedOperationException expected) {}
        System.out.printf("sharing=%s heap=%d items=%d rows=%d strings=%d%n",
                args[0], heap, table.size(), rows.size(), symbols.size());
    }
}
