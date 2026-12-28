import com.cybersicilian.exile_core.client.perf.SharedText;
import com.google.common.collect.ImmutableMap;
import com.google.gson.JsonParser;
import java.io.*;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Field;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.regex.Pattern;
import java.util.zip.ZipFile;
import static java.nio.charset.StandardCharsets.UTF_8;

/** Matched retained-heap replay of the pinned mods' plain language strings. No game or live JVM. */
public final class CheckSharedText {
    private static final Pattern NUMERIC = Pattern.compile("%(\\d+\\$)?[\\d.]*[df]");
    private static Map<String, String> active, english;
    private static final List<byte[]> base = new ArrayList<>(), overlay = new ArrayList<>();

    static void check(boolean test) {
        if (!test) throw new AssertionError();
    }

    static void verify() {
        String key = new String("key"), value = new String("⛵ %1$s");
        var primary = new HashMap<>(Map.of(key, value, "other", "Übersetzung"));
        var fallback = ImmutableMap.of(new String("key"), new String(value), "other", "English",
                "only", "English", "accent", "e\u0301", "alt", "é");
        var result = SharedText.snapshot(primary, fallback);
        check(result.equals(fallback) && new ArrayList<>(fallback.entrySet()).equals(new ArrayList<>(result.entrySet())));
        check(result.keySet().iterator().next() == key && result.get(key) == value);
        check(result.get("other") == result.get("only"));
        primary.clear();
        check(result.equals(fallback));
        try { result.put(key, "bad"); throw new AssertionError(); } catch (UnsupportedOperationException expected) {}
        check(SharedText.snapshot(fallback, primary) == primary);
        check(SharedText.snapshot(new AbstractMap<>() {
            public Set<Entry<String, String>> entrySet() { throw new AssertionError(); }
        }, fallback) == fallback);
        check(SharedText.snapshot(ImmutableMap.of("key", "later"), fallback).equals(fallback));
    }

    static void verifyDense(int size, boolean dense) {
        var source = ImmutableMap.<String, String>builder();
        for (int i = 0; i < size; i++) source.put("entry" + i, new String("same"));
        var frozen = source.buildOrThrow();
        String value = new String("same");
        var primary = new HashMap<>(Map.of("entry0", value));
        var result = SharedText.snapshot(primary, frozen);
        check((result instanceof ImmutableMap) != dense);
        check(result.equals(frozen) && frozen.equals(result));
        check(new ArrayList<>(result.entrySet()).equals(new ArrayList<>(frozen.entrySet())));
        check(result.values().stream().allMatch(v -> v == value));
        primary.clear();
        check(result.get("entry0") == value && result.getOrDefault("missing", "default").equals("default"));
        try { result.put("new", "bad"); throw new AssertionError(); } catch (UnsupportedOperationException expected) {}
        try { result.entrySet().iterator().next().setValue("bad"); throw new AssertionError(); }
        catch (UnsupportedOperationException expected) {}
    }

    static String collect(Path mods, String locale) throws Exception {
        var digest = MessageDigest.getInstance("SHA-256");
        try (var jars = Files.list(mods)) {
            for (Path jar : jars.filter(p -> p.toString().endsWith(".jar")).sorted().toList()) {
                try (var zip = new ZipFile(jar.toFile())) {
                    for (var entries = zip.entries(); entries.hasMoreElements();) {
                        var e = entries.nextElement();
                        String name = e.getName();
                        if (!name.startsWith("assets/") || !name.endsWith(".json")) continue;
                        boolean en = name.endsWith("/lang/en_us.json");
                        if (!en && !name.endsWith("/lang/" + locale + ".json")) continue;
                        try (var input = zip.getInputStream(e)) {
                            byte[] bytes = input.readAllBytes();
                            digest.update(name.getBytes(UTF_8));
                            digest.update(bytes);
                            (en ? base : overlay).add(bytes);
                        }
                    }
                }
            }
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    static void load(List<byte[]> files, Map<String, String> out) {
        for (byte[] file : files) {
            var json = JsonParser.parseString(new String(file, UTF_8)).getAsJsonObject();
            for (var e : json.entrySet()) {
                if (e.getValue().isJsonPrimitive()) {
                    String text = e.getValue().getAsString();
                    out.put(e.getKey(), NUMERIC.matcher(text).replaceAll("%$1s"));
                }
            }
        }
    }

    static void prepare(boolean share) {
        active = new HashMap<>();
        load(base, active);
        load(overlay, active);
        var copy = new HashMap<String, String>();
        load(base, copy);
        english = ImmutableMap.copyOf(copy);
        if (share) {
            var t = System.nanoTime();
            var result = SharedText.snapshot(active, english);
            long elapsed = System.nanoTime() - t;
            check(result.equals(english) && new ArrayList<>(result.entrySet()).equals(new ArrayList<>(english.entrySet())));
            english = result;
            System.out.print("shareMs=" + (elapsed / 1e6) + " ");
        }
    }

    static void count() throws Exception {
        Field field = String.class.getDeclaredField("value");
        field.setAccessible(true);
        var strings = Collections.newSetFromMap(new IdentityHashMap<String, Boolean>());
        var arrays = Collections.newSetFromMap(new IdentityHashMap<byte[], Boolean>());
        for (var map : List.of(active, english)) {
            strings.addAll(map.keySet());
            strings.addAll(map.values());
        }
        for (String s : strings) arrays.add((byte[])field.get(s));
        long size = 0;
        for (byte[] b : arrays) size += (b.length + 23L) & ~7L;
        System.out.printf("active=%d english=%d strings=%d arrays=%d arrayBytes=%d%n",
                active.size(), english.size(), strings.size(), arrays.size(), size);
    }

    public static void main(String[] args) throws Exception {
        verify();
        if (args.length == 0) {
            verifyDense(6000, Boolean.getBoolean("exilecraft.compact")
                    && Boolean.getBoolean("exilecraft.experiment.denseFallback"));
            verifyDense(4096, false); // Sparse power-of-two allocation would cost too much.
            return;
        }
        String hash = collect(Path.of(args[0]), args[1]);
        System.out.printf("%s %s files=%d+%d hash=%s ", args[1], args[2], base.size(), overlay.size(), hash);
        check(!base.isEmpty() && ("en_us".equals(args[1]) || !overlay.isEmpty()));
        prepare(Boolean.parseBoolean(args[2]));
        base.clear();
        overlay.clear();
        var memory = ManagementFactory.getMemoryMXBean();
        for (int i = 0; i < 8; i++) {
            System.gc();
            Thread.sleep(200);
            if (i >= 5) System.out.print("heap" + i + "=" + memory.getHeapMemoryUsage().getUsed() + " ");
        }
        count();
    }
}
