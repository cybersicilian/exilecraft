package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.economy.EconomyView;
import com.cybersicilian.exile_commons.economy.Market;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Writes the economy's daily snapshot into the world's save, the web view's fallback when Maincloud can't be reached
 * (docs/economy.md § Seeing it outside the game; the live page follows {@link EconomyLink}): {@code <world>/exile/economy.json}, today's markets, and one line a day in
 * {@code economy-history.jsonl}, each town's prices, so the page can draw them over time. Built on the server thread
 * so it is one consistent day; written off it.
 */
final class EconomyExport {
    private static final Gson PRETTY = new GsonBuilder().setPrettyPrinting().create();
    private static final Gson LINE = new Gson();

    private EconomyExport() {
    }

    /** The economy as it stands, on the server thread. */
    static JsonObject snapshot(MinecraftServer server, SettlementData data, long day) {
        List<EconomyView.Place> places = new ArrayList<>();
        for (SettlementData.Town t : data.towns()) {
            places.add(new EconomyView.Place(t.settlement, t.dimension == null ? "minecraft:overworld" : t.dimension,
                    t.center.getX(), t.center.getZ()));
        }
        JsonObject snapshot = EconomyView.snapshot(server.getWorldData().getLevelName(), day, Market.priceLevel(),
                DailyTick.goods, DailyTick.professions, places, data.links(), TownLinks.lastHaul());
        EconomySteps.addTo(snapshot); // the trades' station steps, for the database's simulation (#2155)
        return snapshot;
    }

    static void write(MinecraftServer server, SettlementData data, long day) {
        JsonObject snapshot = snapshot(server, data, day);
        EconomyLink.push(server, snapshot);   // the live page on Maincloud (#2127)
        String today = PRETTY.toJson(snapshot);
        String line = LINE.toJson(history(snapshot)) + "\n";
        Path dir = server.getWorldPath(LevelResource.ROOT).resolve("exile");
        CompletableFuture.runAsync(() -> {
            try {
                Files.createDirectories(dir);
                Path tmp = dir.resolve("economy.json.tmp");
                Files.writeString(tmp, today, StandardCharsets.UTF_8);
                Files.move(tmp, dir.resolve("economy.json"), StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
                Files.writeString(dir.resolve("economy-history.jsonl"), line, StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (IOException | RuntimeException e) {
                ExileCommons.LOG.warn("Could not write the economy snapshot: {}", e.getMessage());
            }
        });
    }

    /** One day's line: the day, the price level, and each town's price of each good it deals in. */
    static JsonObject history(JsonObject snapshot) {
        JsonObject out = new JsonObject();
        out.add("day", snapshot.get("day"));
        out.add("priceLevel", snapshot.get("priceLevel"));
        JsonObject towns = new JsonObject();
        snapshot.getAsJsonArray("towns").forEach(t -> {
            JsonObject prices = new JsonObject();
            t.getAsJsonObject().getAsJsonArray("market").forEach(m ->
                    prices.add(m.getAsJsonObject().get("good").getAsString(), m.getAsJsonObject().get("price")));
            towns.add(t.getAsJsonObject().get("id").getAsString(), prices);
        });
        out.add("towns", towns);
        return out;
    }
}
