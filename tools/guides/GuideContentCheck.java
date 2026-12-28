package com.cybersicilian.exile_core.ledger.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipFile;

/** Offline. Compile GuideBook, GuideFiles, GuideWords and GuideLessons with Gson. Run at repo root with the mods folder.
 * This reads data only. Client unlock APIs, recipe resolution and UI interaction need the live pack. */
public final class GuideContentCheck implements GuideBook.Source {
    private final Map<String, String> words = new HashMap<>(), resources = new HashMap<>();
    private boolean unlocked;
    private int total;
    private final Map<String, HashSet<String>> chapters = new HashMap<>();

    public Map<String, String> language() { return words; }
    public String locale() { return "en_us"; }
    public String key(String name) { return "binding"; }
    public String recipe(String name, java.util.function.Consumer<String> resultItem) {
        if (name.equals("test:make_press")) resultItem.accept("create:mechanical_press");
        return "recipe " + name;
    }
    public boolean visible(String gate) { return unlocked; }

    public Map<String, String> files(String ns, String root, String suffix) {
        var files = new TreeMap<String, String>();
        String prefix = ns + "/" + root + "/";
        resources.forEach((key, text) -> {
            if (key.startsWith(prefix) && key.endsWith(suffix))
                files.put(key.substring(prefix.length(), key.length() - suffix.length()), text);
        });
        return files;
    }

    private void load(Path folder) throws IOException {
        var guide = java.util.regex.Pattern.compile(
                "(tconstruct/book|wildernature/field_guide|alexscaves/books|alexsmobs/book|immersiveengineering/manual|"
                + "minetorio/guide|parcool/parcool_guide|ae2/ae2guide)/.*\\.(txt|json|md)");
        var languages = java.util.Set.of("minecraft", "wildernature", "alexscaves", "alexsmobs", "tconstruct", "ae2", "create",
                "punchy_moves", "ars_nouveau", "aether", "betterfishtanks", "monsterexpansion", "parcool", "minetorio");
        try (var jars = Files.list(folder)) {
            for (Path path : jars.filter(p -> p.toString().endsWith(".jar")).toList()) {
                try (var z = new ZipFile(path.toFile())) {
                    for (var file : java.util.Collections.list(z.entries())) {
                        String key = file.getName();
                        if (!key.startsWith("assets/") && !key.startsWith("data/")) continue;
                        key = key.substring(key.indexOf('/') + 1);
                        boolean lang = key.endsWith("/lang/en_us.json");
                        if (lang && !languages.contains(key.substring(0, key.indexOf('/')))) continue;
                        if (!lang && !key.contains("/patchouli_books/") && !guide.matcher(key).matches()) continue;
                        if (file.isDirectory() || !(key.endsWith(".json") || key.endsWith(".txt") || key.endsWith(".md"))) continue;
                        String raw;
                        try (var input = z.getInputStream(file)) { raw = new String(input.readAllBytes(), StandardCharsets.UTF_8); }
                        if (!lang) resources.put(key, raw);
                        else {
                            try {
                                JsonParser.parseString(raw).getAsJsonObject().entrySet().forEach(e -> {
                                    if (e.getValue().isJsonPrimitive()) words.put(e.getKey(), e.getValue().getAsString());
                                });
                            } catch (RuntimeException ignored) { /* unrelated pack translations */ }
                        }
                    }
                }
            }
        }
    }

    private static void require(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private GuideBook check(String mod, String name, int minimum) {
        var b = new GuideBook(this, mod);
        if (mod.equals("ae2")) GuideFiles.markdown(b, files(mod, "ae2guide", ".md"));
        else GuideFiles.read(b, mod, name);
        b.end();
        var ids = new HashSet<String>();
        for (var s : b.sections) {
            require(!s.id().isBlank() && ids.add(s.id()), mod + " duplicate or missing id " + s.id());
            require(!s.title().isBlank(), mod + " missing title " + s.id());
            require(!s.text().contains("<NEWLINE>") && !s.text().contains("<ItemLink"), mod + " markup " + s.id());
        }
        long links = b.sections.stream().flatMap(s -> s.links().stream()).filter(ids::contains).count();
        System.out.println(mod + " " + name + " " + ids.size() + " sections, " + links + " internal links");
        require(ids.size() >= minimum, mod + " expected at least " + minimum);
        String path = switch (mod) {
            case "ae2" -> "guide";
            case "immersiveengineering" -> "manual";
            case "minetorio" -> "guide_book";
            case "parcool" -> "parcool_guide";
            case "ars_nouveau" -> "worn_notebook";
            default -> name;
        };
        chapters.put(mod + ":" + path, ids);
        total += ids.size();
        return b;
    }

    private void check() {
        for (String name : List.of("materials_and_you", "puny_smelting", "mighty_smelting",
                "fantastic_foundry", "tinkers_gadgetry", "encyclopedia")) check("tconstruct", name, 25);
        check("alexsmobs", "", 91);
        var initial = check("alexscaves", "", 1);
        require(initial.sections.stream().noneMatch(s -> s.id().equals("magnetic_caves/chapter")), "locked chapter");
        unlocked = true;
        var caves = check("alexscaves", "", 68);
        require(caves.sections.getFirst().links().contains("magnetic_caves/chapter"), "chapter link");
        check("wildernature", "", 10);
        require(check("immersiveengineering", "", 113).sections.getFirst().id().equals("introduction"), "manual order");
        check("minetorio", "", 179);
        require(check("ae2", "", 125).sections.getFirst().id().equals("index"), "AE2 index");
        var demo = new GuideBook(this, "example");
        demo.begin("basics/one", "First page");
        demo.add("$(l:basics/two)Second$()$(br2)Use <key name=\"example\"/> and [follow](../more.md)");
        demo.end();
        var first = demo.sections.getFirst();
        require(first.text().equals("Second\n\nUse binding and follow") && first.links().equals(List.of("basics/two", "more")),
                "formatting or link resolution");
        var scenes = check("create", "", 167);
        require(scenes.sections.stream().anyMatch(s -> s.id().equals("create.ponder.analog_lever")
                && !s.text().isBlank()), "captioned scene");
        require(scenes.sections.stream().anyMatch(s -> s.id().equals("create.ponder.creative_motor_mojang")),
                "silent scene missing from index");
        check("betterfishtanks", "", 10);
        check("aether", "", 240);
        check("ars_nouveau", "", 450);
        check("punchy_moves", "", 4);
        check("monsterexpansion", "", 23);
        var course = check("parcool", "", 34);
        var sorted = course.sections.stream().sorted(GuideBook.ALPHABETICAL).toList();
        require(course.sections.getFirst().id().equals("welcome") && course.sections.get(1).id().equals("tutorial"),
                "authored order");
        require(sorted.size() == course.sections.size() && !sorted.equals(course.sections)
                && sorted.contains(course.sections.getFirst()), "index must preserve the course");
        var books = new HashSet<String>();
        int entries = 0;
        for (var file : resources.entrySet()) {
            String key = file.getKey();
            if (!key.contains("/patchouli_books/") || !key.contains("/en_us/entries/") || !key.endsWith(".json")) continue;
            var entry = JsonParser.parseString(file.getValue()).getAsJsonObject();
            if (!entry.has("pages")) continue;
            var b = new GuideBook(this, key.split("/")[0]);
            b.begin(key, GuideBook.value(entry, "name"));
            for (var page : entry.getAsJsonArray("pages")) if (page.isJsonObject()) b.page(page.getAsJsonObject());
            b.end();
            if (!b.sections.isEmpty()) {
                books.add(key.substring(0, key.indexOf("/en_us/")));
                String[] parts = key.split("/", 6);
                chapters.computeIfAbsent(parts[0] + ":" + parts[2], k -> new HashSet<>())
                        .add(parts[5].substring(0, parts[5].length() - 5));
                entries++;
            }
        }
        System.out.println(total + " sections plus " + entries + " Patchouli entries from " + books.size() + " books");
        require(books.size() >= 10 && entries > 100, "missing Patchouli content");
    }

    private void lessons() throws IOException {
        var assets = Path.of("mods/exile-core/src/main/resources/assets/exile_core");
        var bindings = JsonParser.parseString(Files.readString(assets.resolve("guide_lessons/chapters.json"))).getAsJsonObject();
        var index = new GuideLessons();
        for (String file : List.of("scenes", "skills", "rooms", "forms")) {
            var data = JsonParser.parseString(Files.readString(assets.resolve("ponder/" + file + ".json")));
            data.getAsJsonObject().getAsJsonObject("scenes").entrySet().forEach(e -> {
                var board = e.getValue().getAsJsonObject();
                for (var item : board.getAsJsonArray("components"))
                    index.register(item.getAsString(), "exile_core.ponder." + e.getKey(), board.get("family").getAsString());
            });
        }
        int count = 0;
        for (String book : bindings.keySet()) {
            JsonObject rules = bindings.getAsJsonObject(book);
            for (String id : rules.keySet()) {
                // Written pages and the live fishing overview are checked by check_journal.py.
                if (!book.startsWith("exile_core:") && !book.equals("tide:fishing_journal"))
                    require(chapters.containsKey(book) && chapters.get(book).contains(id), "unknown " + book + " / " + id);
                var chapter = new GuideBook.Section(id, "Translated", "", List.of(), List.of());
                var actual = index.resolve(bindings, book, chapter);
                var expected = rules.getAsJsonArray(id);
                require(!actual.isEmpty() && actual.size() == expected.size(), "unresolved or duplicate lesson " + id);
                for (int i = 0; i < actual.size(); i++)
                    require(actual.get(i).id().equals("exile_core.ponder." + expected.get(i).getAsString()), "order " + id);
                count += actual.size();
            }
        }
        var blank = new GuideLessons();
        var page = new GuideBook.Section("exile_core.guide.survivalist.15", "Pouring", "", List.of(), List.of());
        require(blank.resolve(bindings, "exile_core:survivalist", page).isEmpty(), "missing provider");
        require(index.resolve(bindings, "other:book", page).isEmpty(), "cross-book leak");
        var demo = new GuideBook(this, "test");
        demo.begin("demo", "Press");
        demo.item("minecraft:stick");
        demo.item("tconstruct:tinker_station");
        demo.item("ae2:drive");
        demo.add(demo.recipe("test:make_press"));
        demo.item("farmersdelight:cooking_pot");
        demo.end();
        var section = demo.sections.getFirst();
        index.demonstration("create:mechanical_press");
        var hits = index.resolve(bindings, "test:manual", section);
        require(hits.equals(List.of(new GuideLessons.Target("create:mechanical_press", true),
                new GuideLessons.Target("exile_core.ponder.cooking_pot", false))), "recipe, shared or incidental anchors " + hits);
        System.out.println(count + " chapter links across " + bindings.size() + " guides, ordered and resolved");
    }

    public static void main(String[] args) throws IOException {
        var check = new GuideContentCheck();
        check.load(Path.of(args[0]));
        check.check();
        check.lessons();
    }
}
