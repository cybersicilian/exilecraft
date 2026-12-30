package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.economy.EconomyData;
import com.cybersicilian.exile_commons.economy.EconomyView;
import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.economy.PriceLevel;
import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_commons.economy.WorldEconomy;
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
import java.util.Locale;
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
        // Server properties are read only by the game. Browser experiments never set them.
        JsonObject policy = new JsonObject();
        policy.addProperty("wage_tax", Math.clamp(Integer.getInteger("exile.economy.wageTax", 0), 0, 100));
        policy.addProperty("dividend", Math.clamp(Integer.getInteger("exile.economy.dividend", 0), 0, 10000));
        String good = System.getProperty("exile.economy.good", "");
        if (good.matches("[a-z0-9_]{1,48}")) {
            policy.addProperty("good", good);
            policy.addProperty("ceiling", Math.clamp(Integer.getInteger("exile.economy.ceiling", 0), 0, 1000000000));
        }
        snapshot.add("policy", policy);
        EconomySteps.addTo(snapshot); // the trades' station steps, for the database's simulation (#2155)
        snapshot.add("inflation", inflation(data, day)); // the database steps the price level from it (#2323)
        return snapshot;
    }

    /**
     * What the economy's database sets the price level from that its rows don't hold (#2323; the rules crate's
     * {@code econ::price_level::Inflation}): the tuning, each tier's daily spend a head at base prices, and the coin and
     * reserve outside the towns' treasuries and purses: Ledger accounts, and the purses and reserves of players seen
     * within the active window, online or not.
     */
    static JsonObject inflation(SettlementData data, long day) {
        PriceLevel.Params p = EconomyData.inflation();
        JsonObject o = new JsonObject();
        o.addProperty("elasticity", p.elasticity());
        o.addProperty("min", p.min());
        o.addProperty("max", p.max());
        o.addProperty("drift", p.drift());
        o.addProperty("holdDays", p.holdDays());
        JsonObject spend = new JsonObject();
        for (Tier t : Tier.values()) {
            spend.addProperty(t.name().toLowerCase(Locale.ROOT), PriceLevel.dailySpend(DailyTick.goods.all(), t));
        }
        o.add("spend", spend);
        double[] players = data.economy().moneyAndDemand(p, new WorldEconomy.Census(0, 0), day);
        long accounts = 0;
        for (SettlementData.Town t : data.towns()) {
            accounts = Math.addExact(accounts, t.finance.census());
            for (long v : t.accounts.values()) accounts = Math.addExact(accounts, v);
        }
        o.addProperty("money", players[0] + accounts);
        o.addProperty("demand", players[1]);
        return o;
    }

    private static CompletableFuture<Void> writes = CompletableFuture.completedFuture(null);

    static void write(MinecraftServer server, SettlementData data, long day) {
        JsonObject daily = snapshot(server, data, day);
        // The link thread may mutate its payload. Keep the close and its history isolated.
        EconomyLink.push(server, daily.deepCopy());
        publish(server, data, day, daily, true);
    }

    /** An in-flight checkpoint deferred the books. Replace today's report without
     * sending a second sync or adding a second line to the price series. */
    static void refresh(MinecraftServer server, SettlementData data, long day) {
        publish(server, data, day, snapshot(server, data, day), false);
    }

    private static void publish(MinecraftServer server, SettlementData data, long day, JsonObject daily, boolean close) {
        for (var item : daily.getAsJsonArray("towns")) {
            JsonObject row = item.getAsJsonObject();
            data.town(java.util.UUID.fromString(row.get("id").getAsString())).ifPresent(t -> {
                if (t.finance.day == day && EconomyLink.financeAccess().publishable()) row.add("filings", com.google.gson.JsonParser.parseString(t.finance.bulletin()));
            });
        }
        String today = PRETTY.toJson(daily);
        String line = close ? LINE.toJson(history(daily)) + "\n" : "";
        Path dir = server.getWorldPath(LevelResource.ROOT).resolve("exile");
        writes = writes.handle((v, failure) -> null).thenRunAsync(() -> {
            try {
                Files.createDirectories(dir);
                Path tmp = dir.resolve("economy.json.tmp");
                Files.writeString(tmp, today, StandardCharsets.UTF_8);
                Files.move(tmp, dir.resolve("economy.json"), StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
                if (close) {
                    Files.writeString(dir.resolve("economy-history.jsonl"), line, StandardCharsets.UTF_8,
                            StandardOpenOption.CREATE, StandardOpenOption.APPEND);
                }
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
