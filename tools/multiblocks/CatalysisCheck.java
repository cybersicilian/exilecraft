package com.cybersicilian.exile_core.chemistry.catalysis;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

import static com.cybersicilian.exile_core.chemistry.catalysis.Catalysis.Stop.*;

/** Offline check. Compile with Catalysis.java and Gson, run from the repository root with the plant definition path. */
public final class CatalysisCheck {
    private static void require(boolean ok, String subject) {
        if (!ok) throw new AssertionError(subject);
    }

    private static JsonObject read(Path file) throws Exception {
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
    }

    private static void checkExtraction(Path frame, Catalysis book, Set<String> feeds) throws Exception {
        var bore = read(frame.resolveSibling("deep_bore.json"));
        var spec = bore.getAsJsonObject("properties").getAsJsonObject("deep_bore");
        require(bore.getAsJsonObject("upgrades").get("act").getAsInt() == 7
                && spec.get("ore_share").getAsDouble() == .25, "bore yield and tier");
        var targets = Map.of("tconstruct:cobalt_ingot", "tconstruct:raw_cobalt",
                "chemlib:nickel_ingot", "create:crushed_raw_nickel",
                "minecraft:netherite_ingot", "minecraft:ancient_debris",
                "minecraft:lapis_lazuli", "minecraft:lapis_lazuli",
                "exile_core:beryl_crystal", "exile_core:beryl_crystal",
                "oritech:still_oil_bucket", "oritech:still_oil");
        var seen = new java.util.HashSet<String>();
        for (var entry : spec.getAsJsonArray("lenses")) {
            var lens = entry.getAsJsonObject();
            if (!lens.has("sample")) continue;
            var sample = lens.get("sample").getAsString();
            String output = lens.get(lens.has("fluid") ? "fluid" : "spoil").getAsString();
            require(seen.add(sample) && output.equals(targets.get(sample)), sample);
            require(book.routes().get(sample).flag() == null, "encounter material in bore: " + sample);
            if (lens.has("fluid")) require(lens.get("mb").getAsInt() == 250, "oil yield");
            feeds.add(output);
        }
        require(seen.equals(targets.keySet()), "missing sample");
        if (feeds.contains("minecraft:ancient_debris")) feeds.add("minecraft:netherite_scrap");

        // Follow actual pack recipes, including the optional Fragment Forge and the water centrifuge.
        Path recipes = Path.of("datapacks/exile-progression/data/oritech/recipe");
        var forge = read(recipes.resolve("grinder/crushed/nickel.json"));
        var centrifuge = read(recipes.resolve("centrifuge/fluid/clump/nickel.json"));
        var tag = centrifuge.getAsJsonArray("ingredients").get(0).getAsJsonObject().get("tag").getAsString();
        require(tag.equals("c:clumps/nickel") && centrifuge.getAsJsonObject("fluidInput").get("fluid")
                .getAsString().equals("minecraft:water"), "water centrifuge");
        var clumps = read(Path.of("mods/oritech/common/src/main/generated/data/c/tags/item/clumps/nickel.json"));
        require(feeds.contains(forge.getAsJsonArray("ingredients").get(0).getAsJsonObject().get("item").getAsString()),
                "bore to fragment forge");
        var grit = forge.getAsJsonArray("results").get(0).getAsJsonObject().get("id");
        require(clumps.getAsJsonArray("values").contains(grit), "grit fits centrifuge");
        for (var product : centrifuge.getAsJsonArray("results")) feeds.add(product.getAsJsonObject().get("id").getAsString());
        require(feeds.contains("oritech:nickel_gem") && feeds.contains("chemlib:chromium_oxide_dust"), "co-products");
        require(book.routes().get("chemlib:nickel_ingot").feed().equals("oritech:nickel_gem")
                && book.routes().get("tconstruct:cobalt_ingot").feed().equals("tconstruct:raw_cobalt")
                && book.routes().get("minecraft:netherite_ingot").feed().equals("minecraft:netherite_scrap")
                && book.routes().get("minecraft:echo_shard").feed().equals("exile_core:starglass_shard"), "production chains");
    }

    public static void main(String[] args) throws Exception {
        var root = read(Path.of(args[0]));
        var spec = root.getAsJsonObject("properties").getAsJsonObject("catalysis");
        var book = Catalysis.read(spec);
        var gates = Map.of(
                "minecraft:nether_star", "boss/wither",
                "exile_tinkers:starsteel_ingot", "boss/wither",
                "minecraft:echo_shard", "boss/warden",
                "exile_frontier:scorchsteel_ingot", "boss/foundry_keeper",
                "exile_frontier:cinderite_ingot", "boss/slag_regent",
                "exile_frontier:drawsteel_ingot", "boss/hundredcar",
                "exile_frontier:bell_shard", "boss/tolling_ring");
        var catalysts = Map.of("exile_tinkers:starsteel_ingot", "minecraft:nether_star",
                "exile_frontier:cinderite_ingot", "exile_frontier:regents_ember");
        var discoveries = Set.of("exile_core:starglass_shard", "tconstruct:cobalt_ingot", "chemlib:nickel_ingot",
                "minecraft:netherite_ingot", "minecraft:lapis_lazuli", "chemlib:chromium_oxide_dust",
                "exile_core:beryl_crystal", "oritech:still_oil_bucket");
        require(book.act() == 7 && root.get("act").getAsInt() == 7, "Act 7");
        require(!book.mayInstall(7, "minecraft:air", f -> true), "missing sample");
        require(book.routes().size() == gates.size() + discoveries.size(), "material count");
        for (var r : book.routes().values()) {
            String s = r.sample(), c = catalysts.get(s), gate = gates.get(s);
            require(gate != null || discoveries.contains(s), s);
            require(java.util.Objects.equals(gate, r.flag()) && java.util.Objects.equals(c, r.catalyst()), s);
            Predicate<String> earned = f -> f.equals(gate);
            require(!book.mayInstall(6, s, earned) && book.mayInstall(7, s, earned), s);
            require(book.mayInstall(7, s, f -> false) == (gate == null), s);
            int n = r.units(), e = r.fe(), l = r.mb();
            if (gate != null) require(r.check(f -> false, c, n, true, e, l) == SEALED, s);
            if (c != null) require(r.check(earned, s, n, true, e, l) == CATALYST, s);
            require(r.check(earned, c, n - 1, true, e, l) == FEED, s);
            require(r.check(earned, c, n, false, e, l) == FULL, s);
            require(r.check(earned, c, n, true, e - 1, l) == POWER, s);
            require(r.check(earned, c, n, true, e, l - 1) == LIQUID, s);
            require(r.check(earned, c, n, true, e, l) == READY, s);
            if (s.equals("oritech:still_oil_bucket")) require("oritech:still_oil".equals(r.fluid()) && r.amount() == 1000, s);
            else require(r.fluid() == null, s);
        }
        var feeds = new java.util.HashSet<>(Set.of("minecraft:glass", "minecraft:charcoal",
                "minecraft:cobblestone", "#c:ingots/steel"));
        checkExtraction(Path.of(args[0]), book, feeds);
        for (int i = 0; i < book.routes().size(); i++)
            for (var r : book.routes().values()) if (feeds.contains(r.feed()) && r.fluid() == null) feeds.add(r.sample());
        for (var r : book.routes().values()) require(feeds.contains(r.feed()), "unreachable feed for " + r.sample());
        System.out.println("6 bore samples, 15 routes, 7 encounter checks, 2 companion catalysts, all feeds reachable");
    }
}
