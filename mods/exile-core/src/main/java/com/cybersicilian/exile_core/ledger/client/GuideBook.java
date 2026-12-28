package com.cybersicilian.exile_core.ledger.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Text and references only. No screen, input, packet or item-use actions in the document. */
final class GuideBook {
    record Section(String id, String title, String text, List<String> links, List<String> items) {}

    static final java.util.Comparator<Section> ALPHABETICAL = java.util.Comparator
            .comparing(Section::title, String.CASE_INSENSITIVE_ORDER).thenComparing(Section::id);

    interface Source {
        Map<String, String> language();
        String locale();
        Map<String, String> files(String namespace, String root, String suffix);
        String key(String name);
        String recipe(String name, java.util.function.Consumer<String> output);
        boolean visible(String requirement);
    }

    final Source source;
    final List<Section> sections = new ArrayList<>();
    final Map<String, String> creatures = new HashMap<>();
    final Map<String, Runnable> onRead = new HashMap<>();
    private final String namespace;
    private final Set<String> links = new LinkedHashSet<>(), items = new LinkedHashSet<>();
    private final StringBuilder body = new StringBuilder();
    private String id, title;

    GuideBook(Source source, String namespace) {
        this.source = source;
        this.namespace = namespace;
    }

    String tr(String text) { return text == null ? "" : source.language().getOrDefault(text, text); }

    /** Keep a malformed resource from cutting off the rest of a book. */
    static JsonElement parse(String data) {
        try {
            return com.google.gson.JsonParser.parseString(data);
        } catch (com.google.gson.JsonParseException invalid) {
            return com.google.gson.JsonNull.INSTANCE;
        }
    }

    static String label(String id) {
        String name = id.substring(Math.max(id.lastIndexOf(':'), id.lastIndexOf('/')) + 1)
                .replace('_', ' ').replace('-', ' ').trim();
        return name.isEmpty() ? "" : name.substring(0, 1).toUpperCase(Locale.ROOT) + name.substring(1);
    }

    String named(String key) {
        return source.language().getOrDefault(key, label(key.substring(key.lastIndexOf('.') + 1)));
    }

    void begin(String key, String heading) {
        end();
        id = key;
        title = plain(tr(heading)).replace('\n', ' ').strip();
        if (title.isBlank()) title = label(key);
    }

    void end() {
        if (id != null && (!body.isEmpty() || !items.isEmpty() || !links.isEmpty())) {
            sections.add(new Section(id, title, body.toString().strip(), List.copyOf(links), List.copyOf(items)));
        }
        links.clear();
        items.clear();
        body.setLength(0);
        id = null;
    }

    void link(String target) {
        String path = target.split("#", 2)[0].replaceFirst("^[a-z0-9_]+:", "").replaceFirst("\\.(md|txt|json)$", "");
        if (path.isEmpty() || path.contains("://") || path.startsWith("//")) return;
        if (path.startsWith("/")) path = path.substring(1);
        if (path.startsWith("./") || path.startsWith("../") || (!path.contains("/") && id.contains("/") && target.contains(".md"))) {
            String base = id.substring(0, id.lastIndexOf('/') + 1);
            while (path.startsWith("../")) {
                int slash = base.lastIndexOf('/', base.length() - 2);
                base = base.substring(0, slash + 1);
                path = path.substring(3);
            }
            path = base + path.replaceFirst("^\\./", "");
        }
        links.add(path);
    }

    String recipe(String name) {
        return source.recipe(name, items::add);
    }

    String item(String raw) {
        String key = raw.split("[{\\[ ,]", 2)[0];
        if (!key.contains(":")) key = namespace + ":" + key;
        if (!key.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) return label(raw);
        items.add(key);
        String suffix = key.replace(':', '.');
        return source.language().getOrDefault("item." + suffix, named("block." + suffix));
    }

    void add(String line) {
        if (line == null || line.isBlank()) return;
        String cleaned = clean(tr(line));
        if (!cleaned.isBlank()) {
            if (!body.isEmpty()) body.append("\n\n");
            body.append(cleaned);
        }
    }

    private static final Pattern TAG = Pattern.compile(
            "\\$\\(([^)]*)\\)|<([^>]{1,350})>|\\{([^{}|]+)\\|([^{}]+)}|(!?)\\[([^]\\n]*)]\\(([^)]*)\\)");
    private static final Pattern ATTR = Pattern.compile("(?:id|name|item|block|recipe|src)=['\"]([^'\"]+)['\"]");
    private static final Pattern LEGACY = Pattern.compile("§[0-9a-fk-orA-FK-OR]|\\$\\(\\)|\\[#]\\([a-zA-Z0-9]*\\)");
    private static String plain(String text) { return LEGACY.matcher(text).replaceAll(""); }

    private String clean(String input) {
        String text = TAG.matcher(plain(input)).replaceAll(m -> Matcher.quoteReplacement(tag(m)));
        return text.replace("\r\n", "\n").replaceAll("(?m)^#{1,6} +", "").replace("**", "").replace("`", "")
                .replaceAll("(?<!\\w)\\*([^*\\n]+)\\*(?!\\w)", "$1").replaceAll("[ \\t]+", " ")
                .replaceAll(" *\\n *", "\n").replaceAll("\\n{3,}", "\n\n").strip();
    }

    private String tag(MatchResult m) {
        String code = m.group(1);
        if (code != null) {
            if (code.startsWith("l:")) link(code.substring(2));
            if (code.startsWith("item:")) return item(code.substring(5));
            if (code.startsWith("k:")) return source.key(code.substring(2));
            if (code.startsWith("li")) return "\n• ";
            return switch (code) {
                case "br2", "p" -> "\n\n";
                case "br" -> "\n";
                default -> "";
            };
        }
        if (m.group(3) != null) {
            link(m.group(4));
            return m.group(3);
        }
        if (m.group(5) != null) {
            if (m.group(5).isEmpty()) link(m.group(7));
            return m.group(6);
        }
        String tag = m.group(2);
        if (tag.equals("br") || tag.equals("br/")) return "\n";
        if (tag.equals("NEWLINE") || tag.equals("np")) return "\n\n";
        String[] parts = tag.split(";");
        if (parts.length >= 3 && parts[0].equals("link")) {
            link(parts[1]);
            return parts[2];
        }
        if (parts.length >= 2 && parts[0].equals("keybind")) return source.key(parts[1]);
        if (parts.length >= 3 && parts[0].equals("config")) return parts.length > 4 ? parts[3] : label(parts[2]);
        Matcher attr = ATTR.matcher(tag);
        if (attr.find()) {
            String value = attr.group(1);
            if (tag.startsWith("key ")) return source.key(value);
            if (tag.startsWith("Recipe ")) return "\n" + recipe(value.contains(":") ? value : namespace + ":" + value) + "\n";
            if (tag.startsWith("Item") || tag.startsWith("Block") || tag.startsWith("RecipeFor")) {
                link(value);
                return tag.startsWith("ItemLink") ? item(value) : "\n" + item(value) + "\n";
            }
        }
        return tag.matches("[A-Za-z/&#].*") ? "" : m.group();
    }

    static String value(JsonObject o, String key) {
        JsonElement v = o.get(key);
        return v != null && v.isJsonPrimitive() ? v.getAsString() : "";
    }

    /** Native Patchouli has already filtered conditions and locked pages before this call. */
    void page(JsonObject page) {
        for (String field : List.of("title", "name", "heading", "text", "description", "text2", "caption")) {
            if (page.has(field)) text(page.get(field));
        }
        for (String field : List.of("item", "input", "output", "entity", "recipe", "recipe2", "recipe_id", "multiblock_id")) {
            String v = value(page, field);
            if (v.isEmpty()) continue;
            if (field.startsWith("recipe")) add(recipe(v.contains(":") ? v : namespace + ":" + v));
            else if (field.equals("entity")) add(named("entity." + v.replace(':', '.')));
            else if (field.equals("multiblock_id")) add(label(v));
            else add(item(v));
        }
    }

    void text(JsonElement value) {
        if (value == null || value.isJsonNull()) return;
        if (value.isJsonArray()) value.getAsJsonArray().forEach(this::text);
        else if (value.isJsonObject()) {
            JsonObject o = value.getAsJsonObject();
            if (!value(o, "item").isEmpty()) {
                String count = value(o, "amount_needed");
                add((count.isEmpty() ? "" : count + " × ") + item(value(o, "item")));
            }
            add(value(o, "translate"));
            add(value(o, "text"));
            text(o.get("extra"));
        } else add(value.getAsString());
    }
}
