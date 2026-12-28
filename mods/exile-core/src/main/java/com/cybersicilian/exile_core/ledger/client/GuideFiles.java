package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.GuideBook.label;
import static com.cybersicilian.exile_core.ledger.client.GuideBook.parse;
import static com.cybersicilian.exile_core.ledger.client.GuideBook.value;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** The installed pack supplies the prose. Load only one volume and overlay localized files by path. */
final class GuideFiles {
    private GuideFiles() {}

    private static Map<String, String> localized(GuideBook b, String mod, String root, String suffix) {
        Map<String, String> files = new TreeMap<>(b.source.files(mod, root + "/en_us", suffix));
        if (!b.source.locale().equals("en_us")) files.putAll(b.source.files(mod, root + "/" + b.source.locale(), suffix));
        return files;
    }

    static void read(GuideBook b, String mod, String volume) {
        switch (mod) {
            case "tconstruct" -> tinkers(b, volume);
            case "minetorio" -> factory(b);
            case "wildernature" -> wildlife(b);
            case "alexscaves" -> caves(b);
            case "alexsmobs" -> localized(b, mod, "book/animal_dictionary", ".txt").forEach((key, text) -> {
                b.begin(key, b.named("entity.alexsmobs." + key));
                b.creatures.put(key, "alexsmobs:" + key);
                b.add(text.replaceAll("(?<!>)\\R(?!<)", " "));
            });
            case "immersiveengineering" -> {
                var manual = localized(b, mod, "manual", ".txt");
                var ordered = new LinkedHashMap<String, String>();
                if (manual.containsKey("introduction")) ordered.put("introduction", manual.get("introduction"));
                ordered.putAll(manual);
                ordered.forEach((key, text) -> {
                    String[] lines = text.split("\\R", 2);
                    b.begin(key, lines[0]);
                    b.add(lines.length > 1 ? lines[1] : lines[0]);
                });
            }
            case "parcool" -> markdown(b, localized(b, mod, "parcool_guide", ".md"));
            default -> GuideWords.read(b, mod);
        }
    }

    private static final Pattern HEADER = Pattern.compile("(?m)^# +([^\\r\\n]+)");
    private static final Pattern NAME = Pattern.compile("(?m)^ +title: *([^\\r\\n]+)");
    private static final Pattern FRONT = Pattern.compile("(?s)^---\\R.*?\\R---\\R");

    static void markdown(GuideBook b, Map<String, String> files) {
        List<String> first = List.of("welcome", "tutorial", "index", "getting-started", "getting-started/index");
        var keys = new ArrayList<>(files.keySet());
        keys.sort(Comparator.<String>comparingInt(k -> first.contains(k) ? first.indexOf(k) : first.size()).thenComparing(k -> k));
        for (String key : keys) {
            String raw = files.get(key);
            String text = FRONT.matcher(raw).replaceFirst("");
            var h = HEADER.matcher(text);
            var n = NAME.matcher(raw);
            String title = n.find() ? n.group(1) : h.find() ? h.group(1) : label(key);
            b.begin(key, title.replaceAll("^[\"']|[\"']$", ""));
            b.add(text.replaceAll("(?s)<!--.*?-->", "").replaceAll("(?s)<GameScene[^>]*>.*?</GameScene>", "")
                    .replaceAll("(?<!\\n)\\n(?![\\n#*|<>-])", " "));
        }
    }

    private static void caves(GuideBook b) {
        var text = localized(b, "alexscaves", "books", ".txt");
        var pages = b.source.files("alexscaves", "books", ".json");
        List<String> keys = new ArrayList<>(text.keySet());
        keys.sort(Comparator.comparing(k -> k.equals("root") ? "" : k));
        for (String key : keys) {
            if (!pages.containsKey(key)) continue;
            JsonElement data = parse(pages.get(key));
            if (!data.isJsonObject()) continue;
            JsonObject page = data.getAsJsonObject();
            String gate = value(page, "required_progression");
            if (!gate.isEmpty() && !b.source.visible(gate)) continue;
            String title = value(page, "title");
            b.begin(key, title.isEmpty() ? label(key) : b.named(title));
            b.add(text.get(key));
        }
    }

    private static void wildlife(GuideBook b) {
        b.source.files("wildernature", "field_guide", ".json").forEach((key, text) -> {
            JsonElement data = parse(text);
            if (!data.isJsonObject()) return;
            JsonObject page = data.getAsJsonObject();
            String entity = value(page, "entity").replace(':', '.');
            if (entity.isEmpty() || !b.source.language().containsKey("entity." + entity)) return;
            b.begin(key, b.named("entity." + entity));
            b.creatures.put(key, value(page, "entity"));
            for (String field : List.of("friendly", "neutral", "defensive", "tameable"))
                if (value(page, field).equals("true")) b.add(b.named("exile_core.ledger.guides." + field));
            String food = value(page, "food");
            if (!food.isBlank() && !food.equals("minecraft:air")) b.add(b.named("exile_core.ledger.guides.food") + " · " + b.item(food));
            if (page.has("spawn") && page.get("spawn").isJsonObject()) {
                JsonObject spawn = page.getAsJsonObject("spawn");
                if (spawn.has("biomes")) b.add(spawn.getAsJsonArray("biomes").asList().stream()
                        .map(v -> b.named("biome." + v.getAsString().replace(':', '.'))).collect(Collectors.joining(", ")));
            }
        });
    }

    private static void tinkers(GuideBook b, String volume) {
        String root = "book/" + volume;
        var files = localized(b, "tconstruct", root, ".json");
        var layout = b.source.files("tconstruct", root + "/sections", ".json");
        Map<String, String> ordered = new LinkedHashMap<>();
        JsonElement index = parse(b.source.files("tconstruct", root, "index.json").getOrDefault("", "[]"));
        if (index.isJsonArray()) for (JsonElement section : index.getAsJsonArray()) {
            String path = value(section.getAsJsonObject(), "data").replace(".json", "").replace("sections/", "");
            if (!layout.containsKey(path)) continue;
            JsonElement list = parse(layout.get(path));
            if (!list.isJsonArray()) continue;
            for (JsonElement row : list.getAsJsonArray()) {
                if (!row.isJsonObject()) continue;
                String file = value(row.getAsJsonObject(), "data").replace(".json", "");
                if (files.containsKey(file)) ordered.put(file, files.get(file));
            }
        }
        ordered.putAll(files);
        ordered.forEach((key, raw) -> {
            JsonElement parsed = parse(raw);
            if (!parsed.isJsonObject()) return;
            JsonObject page = parsed.getAsJsonObject();
            String title = value(page, "title");
            String modifier = value(page, "modifier_id"), tool = value(page, "tool");
            if (title.isEmpty() && !modifier.isEmpty()) title = b.named("modifier." + modifier.replace(':', '.'));
            if (title.isEmpty() && !tool.isEmpty()) title = b.named("item." + tool.replace(':', '.'));
            b.begin(key, title.isEmpty() ? label(key).replace("Tconstruct ", "") : title);
            for (String field : List.of("description", "text", "subText", "properties", "effects", "tooltip")) b.text(page.get(field));
            if (!tool.isEmpty()) b.item(tool);
            if (!value(page, "recipe").isEmpty()) b.add(b.source.recipe(value(page, "recipe")));
            if (!value(page, "item").isEmpty()) b.add(b.item(value(page, "item")));
            if (page.has("grid")) b.text(page.get("grid"));
            if (page.has("result")) b.text(page.get("result"));
            if (page.has("operations")) b.text(page.get("operations"));
        });
    }

    private static void factory(GuideBook b) {
        var files = b.source.files("minetorio", "guide", ".json");
        String raw = files.getOrDefault("guide_" + b.source.locale(), files.get("guide"));
        if (raw == null) return;
        for (JsonElement e : parse(raw).getAsJsonObject().getAsJsonArray("pages")) {
            JsonObject page = e.getAsJsonObject();
            b.begin(value(page, "id"), value(page, "title"));
            if (page.has("blocks")) blocks(b, page.getAsJsonArray("blocks"));
            if (page.has("children")) for (JsonElement child : page.getAsJsonArray("children")) b.link(child.getAsString());
        }
    }

    private static void blocks(GuideBook b, JsonArray blocks) {
        for (JsonElement e : blocks) {
            JsonObject block = e.getAsJsonObject();
            if (block.has("text")) b.add(value(block, "marker") + runs(b, block.getAsJsonArray("text")));
            if (block.has("rows")) for (JsonElement row : block.getAsJsonArray("rows")) {
                b.add(row.getAsJsonArray().asList().stream().map(c -> runs(b, c.getAsJsonArray())).collect(Collectors.joining(" · ")));
            }
            if (block.has("item")) b.add(b.item(value(block, "item")));
            if (block.has("blocks")) blocks(b, block.getAsJsonArray("blocks"));
        }
    }

    private static String runs(GuideBook b, JsonArray text) {
        StringBuilder line = new StringBuilder();
        for (JsonElement e : text) {
            JsonObject run = e.getAsJsonObject();
            line.append(value(run, "s"));
            if (run.has("link")) b.link(value(run, "link"));
        }
        return line.toString();
    }
}
