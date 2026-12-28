package com.cybersicilian.exile_core.ledger.client;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

/** Books whose pages and captions live in the active language table. */
final class GuideWords {
    private GuideWords() {}

    static void read(GuideBook b, String mod) {
        Map<String, String> words = b.source.language();
        switch (mod) {
            case "create" -> ponder(b, words);
            case "ars_nouveau" -> notebook(b, words);
            case "betterfishtanks" -> {
                var guide = words.keySet().stream().filter(k -> k.startsWith("guide.betterfishtanks.")).sorted().toList();
                for (String name : List.of("intro", "fishtank", "fishtank_ui", "fishbag", "randomfishbag",
                        "aquarist_table", "decorations", "food", "fisheggs", "config")) {
                    String root = "guide.betterfishtanks." + name + ".";
                    b.begin(name, root + "title");
                    guide.stream().filter(k -> k.startsWith(root) && (k.contains(".text")
                            || k.endsWith(".creative_only"))).forEach(b::add);
                }
            }
            case "punchy_moves" -> {
                String root = mod + ".tutorial.";
                for (int i = 0; words.containsKey(root + "body." + i); i++) {
                    b.begin("step" + i, root + "title." + i);
                    b.add(root + "body." + i);
                }
            }
            case "aether" -> words.keySet().stream().filter(k -> k.startsWith("lore.block.aether.")
                    || k.startsWith("lore.item.aether.") || k.startsWith("lore.aether.")).sorted().forEach(k -> {
                b.begin(k, b.named(k.substring(5)));
                b.item("aether:" + k.substring(k.lastIndexOf('.') + 1));
                b.add(k);
            });
            case "monsterexpansion" -> words.keySet().stream().filter(k -> k.contains(".monsterexpansion."))
                    .sorted().forEach(k -> {
                        if (k.startsWith("monsterology.") && k.endsWith(".title")) {
                            String root = k.substring(0, k.length() - 5);
                            b.begin(root, k);
                            for (String field : List.of("type", "lore", "fighting_tips")) b.add(words.get(root + field));
                        } else if (k.startsWith("effect.") && k.endsWith(".guidebook_description")) {
                            b.begin(k, b.named(k.substring(0, k.lastIndexOf('.'))));
                            b.add(k);
                        } else if (k.startsWith("quest.") && k.endsWith(".name")) {
                            String root = k.substring(0, k.length() - 4);
                            b.begin(root, k);
                            b.add(words.get(root + "objective"));
                            b.add(words.get(root + "description"));
                        }
                    });
        }
    }

    private static void ponder(GuideBook b, Map<String, String> words) {
        var scenes = new TreeMap<String, TreeMap<Integer, String>>();
        var caption = Pattern.compile("(.+\\.ponder\\..+)\\.text_(\\d+)");
        words.forEach((key, value) -> {
            if (!key.contains(".ponder.")) return;
            if (key.endsWith(".header")) scenes.computeIfAbsent(key.substring(0, key.length() - 7), k -> new TreeMap<>());
            var match = caption.matcher(key);
            if (match.matches()) scenes.computeIfAbsent(match.group(1), k -> new TreeMap<>())
                    .put(Integer.parseInt(match.group(2)), value);
        });
        scenes.forEach((key, lines) -> {
            String title = words.getOrDefault(key + ".header", b.named(key));
            // A silent demonstration still has a play button and belongs in the index.
            if (lines.isEmpty()) {
                b.end();
                b.sections.add(new GuideBook.Section(key, title, "", List.of(), List.of()));
                return;
            }
            b.begin(key, title);
            lines.values().forEach(b::add);
        });
    }

    private static void notebook(GuideBook b, Map<String, String> words) {
        var articles = new TreeMap<String, TreeMap<Integer, String>>(java.util.Comparator.comparing(
                name -> name.startsWith("introduction_to_") ? "!" + name : name));
        var page = Pattern.compile("ars_nouveau\\.page(\\d*)\\.(.+)");
        words.forEach((key, value) -> {
            if (!key.startsWith("ars_nouveau.")) return;
            var match = page.matcher(key);
            if (match.matches()) articles.computeIfAbsent(match.group(2), k -> new TreeMap<>())
                    .put(match.group(1).isEmpty() ? 0 : Integer.parseInt(match.group(1)), value);
        });
        articles.forEach((key, lines) -> {
            String name = lines.getOrDefault(0, "");
            boolean heading = !name.isEmpty() && lines.size() > 1 && name.length() < 50;
            b.begin(key, heading ? name : words.getOrDefault("item.ars_nouveau." + key, b.named("block.ars_nouveau." + key)));
            if (heading) lines.remove(0);
            lines.values().forEach(b::add);
        });
        words.keySet().stream().filter(k -> k.startsWith("ars_nouveau.") && (k.contains("_desc.")
                || k.contains(".tome_flavor."))).sorted().forEach(k -> {
            String name = k.replace("_desc.", "_name.").replace("_flavor.", "_name.");
            b.begin(k, b.named(name).replace("Glyph ", "").replace("_glyph_", " + ").replace(" glyph ", " + "));
            b.add(k);
        });
    }
}
