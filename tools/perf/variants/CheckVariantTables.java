import com.cybersicilian.exile.rules.Skill;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * Run the two real reload listeners on separately parsed input. Count only each
 * direct ID index, including its backing storage and keys. Skip globally held skills and enums.
 */
public final class CheckVariantTables {
    static final class Graph {
        final IdentityHashMap<Object, Boolean> seen = new IdentityHashMap<>();

        long measure(Object object) throws ReflectiveOperationException {
            if (object == null || object instanceof Enum<?> || object instanceof Skill || object instanceof Class<?>
                    || seen.put(object, Boolean.TRUE) != null) return 0;
            Class<?> type = object.getClass();
            long total = Sizes.size(object);
            if (type.isArray()) {
                if (!type.componentType().isPrimitive()) {
                    for (int i = 0; i < Array.getLength(object); i++) total += measure(Array.get(object, i));
                }
            } else {
                for (Class<?> c = type; c != null; c = c.getSuperclass()) {
                    for (Field f : c.getDeclaredFields()) {
                        if (Modifier.isStatic(f.getModifiers()) || f.getType().isPrimitive()) continue;
                        f.setAccessible(true);
                        total += measure(f.get(object));
                    }
                }
            }
            return total;
        }
    }

    private record Case(String name, String file, String index, String... extra) {}
    private static final List<Case> CASES = List.of(
            new Case("FurnitureTable", "furniture", "byBlock", "byState", "byNamespace", "byTag"),
            new Case("FoodTable", "foods", "foods"),
            new Case("SkillXpTable", "skill_xp", "byBlock", "byUse", "byTag", "fallbackTags"),
            new Case("ActXpTable", "act_xp", "acts"),
            new Case("MachineXpTable", "machine_xp", "byBlock"),
            new Case("FieldFinds$Catalog", "field_finds", "byTable"),
            new Case("PerkUses", "perk_uses", "byItem"),
            new Case("GenomeStrips", "genome_strip", "keys"));

    static Map<ResourceLocation, JsonElement> files(String input) {
        var files = new LinkedHashMap<ResourceLocation, JsonElement>();
        JsonParser.parseString(input).getAsJsonObject().entrySet().forEach(e ->
                files.put(ResourceLocation.parse(e.getKey()), e.getValue()));
        return files;
    }

    private static Object field(Object instance, String field) throws ReflectiveOperationException {
        var f = instance.getClass().getDeclaredField(field);
        f.setAccessible(true);
        return f.get(instance);
    }

    private static final class Reader {
        final Object listener;
        final Method apply;
        final Case test;
        Object index;
        Method get;

        Reader(Case test, String prefix) throws ReflectiveOperationException {
            this.test = test;
            String folder = switch (test.name) {
                case "MachineXpTable" -> "compat";
                case "FieldFinds$Catalog" -> "loot";
                case "PerkUses" -> "skills";
                case "GenomeStrips" -> "critters.vat";
                default -> "data";
            };
            var type = Class.forName("com.cybersicilian.exile_core." + folder + "." + prefix + test.name);
            var constructor = type.getDeclaredConstructor();
            constructor.setAccessible(true);
            listener = constructor.newInstance();
            apply = type.getDeclaredMethod("apply", Map.class, ResourceManager.class, ProfilerFiller.class);
            apply.setAccessible(true);
        }

        void read(String input) throws ReflectiveOperationException {
            apply.invoke(listener, files(input), null, null);
            index = field(listener, test.index);
            if (test.name.equals("FurnitureTable")) {
                get = listener.getClass().getMethod("forKey", ResourceLocation.class);
            } else if (!(index instanceof Map<?, ?>)) {
                get = index.getClass().getDeclaredMethod("get", ResourceLocation.class);
                get.setAccessible(true);
            }
        }

        int size() throws ReflectiveOperationException {
            if (index instanceof Map<?, ?> map) return map.size();
            Method method = index.getClass().getDeclaredMethod("size");
            method.setAccessible(true);
            return (Integer) method.invoke(index);
        }

        Object lookup(ResourceLocation key) throws ReflectiveOperationException {
            if (test.name.equals("FurnitureTable")) return get.invoke(listener, key);
            if (index instanceof Map<?, ?> map) return map.get(key);
            return get.invoke(index, key);
        }

        String dish(ResourceLocation key) throws ReflectiveOperationException {
            return (String) listener.getClass().getMethod("dishKey", String.class).invoke(listener, key.toString());
        }
    }

    private static void compare(Reader original, Reader current, String input) throws Exception {
        original.read(input);
        current.read(input);
        long before = new Graph().measure(original.index), after = new Graph().measure(current.index);
        assert original.size() == current.size();
        if (original.test.file.equals("genome_strip")) {
            assert original.index.equals(current.index);
            System.out.printf("genome_strip ids=%d baseline=%d loaded=%d%n", current.size(), before, after);
            if (current.size() > 0) assert before > after;
            return;
        }
        var ids = new LinkedHashSet<ResourceLocation>();
        for (var json : files(input).values()) {
            var obj = json.getAsJsonObject();
            if (original.test.file.equals("skill_xp")) obj = obj.getAsJsonObject("entries");
            for (String key : obj.keySet()) {
                ResourceLocation id = ResourceLocation.tryParse(key);
                if (id != null) ids.add(original.test.file.equals("field_finds") ? id.withPrefix("entities/") : id);
            }
        }
        ids.add(ResourceLocation.parse("fixture:absent"));
        int hits = 0;
        for (var key : ids) {
            var a = original.lookup(key);
            var b = current.lookup(key);
            // Nested records belong to separately compiled classes. Their component strings are comparable.
            assert Objects.equals(Objects.toString(a), Objects.toString(b)) : key + " " + a + " != " + b;
            assert current.lookup(key) == b : key;
            if (a != null) hits++;
            if (original.test.file.equals("foods")) assert original.dish(key).equals(current.dish(key)) : key;
        }
        assert hits == original.size() : hits + " vs " + original.size();
        for (String field : original.test.extra) {
            String a = field(original.listener, field).toString(), b = field(current.listener, field).toString();
            assert a.equals(b) : field;
        }
        long resolved = new Graph().measure(current.index);
        System.out.printf("%s ids=%d baseline=%d loaded=%d resolved=%d%n", original.test.file, hits, before, after, resolved);
        if (hits >= 10) assert before > resolved : original.test.name + " no saving";
    }

    public static void main(String[] args) throws Exception {
        if (!CheckVariantTables.class.desiredAssertionStatus()) throw new AssertionError("require -ea");
        for (var test : CASES) {
            var original = new Reader(test, "Old");
            var current = new Reader(test, "");
            for (String arg : args) {
                Path path = Path.of(arg, test.file + ".json");
                if (test.file.equals("field_finds") && path.getParent().endsWith("release")
                        && !Files.exists(path)) continue;
                String input = Files.readString(path);
                compare(original, current, input);
                assert current.size() > 0;
            }
            compare(original, current, "{}");
            assert current.size() == 0;
            if (test.file.equals("furniture")) {
                String data = """
                        {"test:first":{"a:oak":{"category":"seat"},"b:oak":{"category":"seat"},
                          "chair":{"category":"decor"},":stool":{"category":"seat"},
                          "a:oak[open=true]":{"category":"display"},"a:*":{"category":"room"},
                          "#a:beds":{"category":"bed"}},
                         "test:last":{"a:oak":{"category":"seat","room":"study","act":5}}}
                        """;
                compare(original, current, data);
                assert current.size() == 4;
                assert !current.lookup(ResourceLocation.parse("a:oak")).equals(current.lookup(ResourceLocation.parse("b:oak")));
                compare(original, current, "{\"test:new\":{\"a:oak\":{\"category\":\"bed\"}}}");
                assert current.size() == 1 && current.lookup(ResourceLocation.parse("b:oak")) == null;
            }
        }
    }
}
