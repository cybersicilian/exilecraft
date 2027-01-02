import com.cybersicilian.exile.rules.recipes.IdPatterns;
import com.cybersicilian.exile_core.crafting.OldRecipeSkills;
import com.cybersicilian.exile_core.crafting.RecipeSkills;
import com.cybersicilian.exile_core.crafting.SkyWorkings;
import com.cybersicilian.exile_core.crafting.OldSkyWorkings;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;

/** Match the same recipe and the same first rule object in both listeners, including after a reload. */
public final class CheckRecipeVariants {
    private static final OldRecipeSkills OLD = OldRecipeSkills.INSTANCE;
    private static final RecipeSkills NOW = RecipeSkills.INSTANCE;
    private static final com.sun.management.ThreadMXBean CPU =
            (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
    private static volatile long sink;

    private static Object field(Object obj, String name) throws Exception {
        var field = obj.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(obj);
    }

    private static IdentityHashMap<Object, Integer> load(Object listener, String input) throws Exception {
        var read = listener.getClass().getDeclaredMethod("apply", Map.class, ResourceManager.class, ProfilerFiller.class);
        read.setAccessible(true);
        read.invoke(listener, CheckVariantTables.files(input), null, null);
        var rows = (List<?>) (listener == OLD || listener == OldSkyWorkings.INSTANCE
                ? field(listener, "rules") : field(field(listener, "current"), "rows"));
        var indices = new IdentityHashMap<Object, Integer>();
        for (int i = 0; i < rows.size(); i++) indices.put(rows.get(i), i);
        return indices;
    }

    private static void parity(String input, List<ResourceLocation> names) throws Exception {
        var before = load(OLD, input);
        var after = load(NOW, input);
        assert before.size() == after.size();
        int hits = 0;
        for (var name : names) {
            var a = OLD.rule(name);
            var b = NOW.rule(name);
            assert (a == null) == (b == null) : name;
            if (a == null) continue;
            hits++;
            assert before.get(a).equals(after.get(b)) && a.skill() == b.skill() && a.level() == b.rating()
                    && a.xp() == b.xp() && a.recipes().size() == b.recipes().size() : name;
        }
        System.out.printf("recipe parity rules=%d names=%d hits=%d%n", before.size(), names.size(), hits);
        if (before.isEmpty()) assert hits == 0;
    }

    /** The old level drives the current mastery rating. Legacy hard flags no longer affect a match (#3856). */
    private static void mastery() throws Exception {
        var recipe = ResourceLocation.parse("test:crop");
        var keys = List.of(recipe, ResourceLocation.parse("other:crop"));
        for (String flag : List.of(",\"hard\":true", ",\"hard\":false", "")) {
            String input = """
                    {"test:practice":{"skill":"farming","level":5,"xp":2.5,"recipes":["test:crop"]%s}}
                    """.formatted(flag);
            parity(input, keys);
            assert OLD.rule(recipe).hard() == flag.endsWith("true");
            var rule = NOW.rule(recipe);
            assert rule.rating() == 5 && rule.xp() == 2.5;
            assert NOW.rule(keys.get(1)) == null;
        }
        parity("{}", keys);
    }

    private static long run(boolean index, List<ResourceLocation> names) {
        long start = CPU.getCurrentThreadCpuTime();
        long value = 0;
        if (index) {
            for (var name : names) {
                var rule = NOW.rule(name);
                if (rule != null) value += 1 + rule.rating();
            }
        } else {
            for (var name : names) {
                var rule = OLD.rule(name);
                if (rule != null) value += 1 + rule.level();
            }
        }
        sink = value;
        return CPU.getCurrentThreadCpuTime() - start;
    }

    private static void timing(List<ResourceLocation> names) {
        long[] baseline = new long[9], indexed = new long[9];
        for (int i = 0; i < baseline.length; i++) {
            boolean order = (i & 1) == 0;
            long a = run(order, names);
            long first = sink;
            long b = run(!order, names);
            assert first == sink && first > 0;
            baseline[i] = order ? b : a;
            indexed[i] = order ? a : b;
        }
        Arrays.sort(baseline);
        Arrays.sort(indexed);
        System.out.printf("median recipe pass in us %d -> %d%n", baseline[4] / 1000, indexed[4] / 1000);
        allocations(names, false);
    }

    private static long skyPass(boolean indexed, List<ResourceLocation> names) {
        long start = CPU.getCurrentThreadCpuTime();
        int count = 0;
        if (indexed) {
            for (var id : names) if (SkyWorkings.INSTANCE.rule(id) != null) count++;
        } else {
            for (var id : names) if (OldSkyWorkings.INSTANCE.rule(id) != null) count++;
        }
        sink = count;
        return CPU.getCurrentThreadCpuTime() - start;
    }

    private static void sky(String input, List<ResourceLocation> names) throws Exception {
        var old = OldSkyWorkings.INSTANCE;
        var now = SkyWorkings.INSTANCE;
        var before = load(old, input);
        var after = load(now, input);
        assert before.size() == after.size();
        int hits = 0;
        for (var id : names) {
            var a = old.rule(id);
            var b = now.rule(id);
            assert (a == null) == (b == null) : id;
            if (a == null) continue;
            hits++;
            assert before.get(a).equals(after.get(b)) && a.night() == b.night()
                    && a.phases().equals(b.phases()) && a.aboveClouds() == b.aboveClouds() : id;
        }
        assert hits > 0;
        long[] original = new long[15], current = new long[15];
        for (int i = 0; i < original.length; i++) {
            boolean order = (i & 1) == 0;
            long a = skyPass(order, names);
            assert sink == hits;
            long b = skyPass(!order, names);
            assert sink == hits;
            original[i] = order ? b : a;
            current[i] = order ? a : b;
        }
        Arrays.sort(original);
        Arrays.sort(current);
        System.out.printf("sky parity rules=%d hits=%d median us %d -> %d%n",
                before.size(), hits, original[7] / 1000, current[7] / 1000);
        allocations(names, true);
        assert load(now, "{}").isEmpty() && skyPass(true, names) > 0 && sink == 0;
    }

    private static void allocations(List<ResourceLocation> names, boolean sky) {
        long start = CPU.getCurrentThreadAllocatedBytes();
        if (sky) skyPass(false, names); else run(false, names);
        long mid = CPU.getCurrentThreadAllocatedBytes();
        if (sky) skyPass(true, names); else run(true, names);
        long end = CPU.getCurrentThreadAllocatedBytes();
        System.out.printf("%s pass bytes %d -> %d%n", sky ? "sky" : "recipe", mid - start, end - mid);
    }

    private static void overlaps() {
        var rows = new ArrayList<>(List.of(
                new IdPatterns(List.of("  a:one  ", "a:f*", "a:*_big", "  ")),
                new IdPatterns(List.of("a:one", "a:five", "a:two_big", "b:two")),
                new IdPatterns(List.of("a:**", "b:*t*o", "b:t*")),
                new IdPatterns(List.of("*:one", "b:two")), new IdPatterns(List.of("bee*", "a", "x:pre/*")),
                new IdPatterns(List.of("y:*", "*:glob*", "z:prefix*")), IdPatterns.NONE));
        var random = new Random(3865);
        for (int j = 0; j < 100; j++) {
            Collections.shuffle(rows, random);
            var map = new IdPatterns.Index<>(rows, p -> p);
            assert map.rows().equals(rows);
            for (var id : List.of("a:one", "a:five", "a:two_big", "a:x/y", "b:two", "b:one", "x:other",
                    "bees:wax", "x:pre/sub", "y:glob123", "y:test", "z:prefix3", "minecraft:a", "z:")) {
                int first = 0;
                while (first < rows.size() && !rows.get(first).matches(id)) first++;
                int split = id.indexOf(':');
                String ns = id.substring(0, split), path = id.substring(split + 1);
                assert map.first(ns, path) == (first == rows.size() ? -1 : first);
                assert map.match(ns, path) == (first == rows.size() ? null : rows.get(first));
            }
        }
    }

    public static void main(String[] args) throws Exception {
        if (!CheckRecipeVariants.class.desiredAssertionStatus()) throw new AssertionError("require -ea");
        overlaps();
        mastery();
        Path base = Path.of(args[0]);
        var names = new LinkedHashSet<String>();
        for (String scope : List.of("release", "source", "extra")) {
            names.addAll(Files.readAllLines(base.resolve(scope + "/recipe-ids")));
        }
        System.out.printf("distinct recipe paths=%d%n", names.size());
        for (String scope : List.of("release", "source")) {
            String input = Files.readString(base.resolve(scope + "/recipe_skills.json"));
            for (var row : CheckVariantTables.files(input).values()) {
                for (var id : row.getAsJsonObject().getAsJsonArray("recipes")) {
                    names.add(id.getAsString().trim().replace("*", "fixture"));
                }
            }
            var keys = names.stream().map(ResourceLocation::tryParse).filter(java.util.Objects::nonNull).toList();
            parity(input, keys);
            timing(keys);
            sky(Files.readString(base.resolve(scope + "/sky_workings.json")), keys);
            parity("{}", keys);
        }
    }
}
