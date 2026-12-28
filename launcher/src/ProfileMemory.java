package exile;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.*;
import java.util.LinkedHashMap;
import java.util.Set;
import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

/** Carry only Java settings from the same managed installation selected for player migration. */
final class ProfileMemory {
    private static final Set<String> PRISM_KEYS = Set.of("OverrideMemory", "MinMemAlloc", "MaxMemAlloc",
            "OverrideJavaArgs", "JvmArgs");

    private ProfileMemory() {}

    static String official(JsonObject entries, Instances.Installed source, MemoryMode next) {
        if (source == null || !(entries.get(source.id()) instanceof JsonObject old)
                || !source.game().toString().equals(value(old.get("gameDir")))
                || !Target.LOADER.equals(value(old.get("lastVersionId")))) return next.official();
        String flags = value(old.get("javaArgs"));
        if (flags == null) return next.official();
        return next.generated(flags) ? next.official() : flags;
    }

    private static String value(JsonElement field) {
        return field != null && field.isJsonPrimitive() && field.getAsJsonPrimitive().isString()
                ? field.getAsString() : null;
    }

    // Do not copy unrelated Prism settings (e.g. launch hooks or account and runtime paths).
    static String prism(Instances.Installed source, MemoryMode next) throws IOException {
        if (source == null) return next.prismSettings();
        Path cfg = source.dir().resolve("instance.cfg");
        if (!Files.isRegularFile(cfg, NOFOLLOW_LINKS)) return next.prismSettings();
        var values = new LinkedHashMap<String,String>();
        boolean general = false;
        for (String line : Files.readAllLines(cfg)) {
            if (line.startsWith("[")) general = line.strip().equals("[General]");
            int pos = line.indexOf('=');
            if (!general || pos < 1) continue;
            String key = line.substring(0, pos);
            if (PRISM_KEYS.contains(key) && values.putIfAbsent(key, line) != null)
                throw new IOException("Duplicate Prism setting " + key + ". Check the previous instance.");
        }
        if (values.isEmpty()) return next.prismSettings();
        String result = String.join("\n", values.values()) + "\n";
        return MemoryMode.STANDARD.matchesPrism(result) || MemoryMode.COMPACT.matchesPrism(result)
                ? next.prismSettings() : result;
    }
}
