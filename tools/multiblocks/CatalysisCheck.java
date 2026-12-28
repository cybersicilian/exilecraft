package com.cybersicilian.exile_core.chemistry.catalysis;

import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

import static com.cybersicilian.exile_core.chemistry.catalysis.Catalysis.Stop.*;

/** Offline check. Compile with Catalysis.java and Gson, pass the plant definition path as the sole argument. */
public final class CatalysisCheck {
    private static void require(boolean ok, String subject) {
        if (!ok) throw new AssertionError(subject);
    }

    public static void main(String[] args) throws Exception {
        var root = JsonParser.parseString(Files.readString(Path.of(args[0]))).getAsJsonObject();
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
        for (int i = 0; i < book.routes().size(); i++)
            for (var r : book.routes().values()) if (feeds.contains(r.feed()) && r.fluid() == null) feeds.add(r.sample());
        for (var r : book.routes().values()) require(feeds.contains(r.feed()), "unreachable feed for " + r.sample());
        System.out.println("15 routes, 7 encounter checks, 2 companion catalysts, all feeds reachable");
    }
}
