package com.cybersicilian.exile_core.ask;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

/**
 * A prize in kind for an errand (Ian, 2026-12-18: fishing quests that pay in tackle). An errand form marks itself with
 * a done-tag ({@code "tags": {"done": [...]}}); a prize file, {@code data/<ns>/exile/errand_prizes/*.json}, names such
 * a tag and a gift loot table, and every hand-in of an errand carrying the tag rolls that table for the player:
 *
 * <pre>{@code {"tag": "errands:fished_for_town", "loot": "exile_core:errand_prizes/tackle"}}</pre>
 *
 * It is the one reward not drawn from the giver's purse or the town's stock (docs/progression/DESIGN-CALLS.md): the
 * giver makes it from what was brought, as a fisher ties flies and cuts bait from the catch. Keep prizes to things
 * made of the errand's own goods.
 */
public final class ErrandPrizes {
    private static volatile ResourceManager readFrom;
    private static volatile Map<String, ResourceLocation> prizes = Map.of();

    private ErrandPrizes() {}

    /** The prize table of every done-tag that has one, read again after a reload. */
    public static Map<String, ResourceLocation> prizes(MinecraftServer server) {
        ResourceManager rm = server.getResourceManager();
        if (rm != readFrom) {
            Map<String, ResourceLocation> out = new HashMap<>();
            rm.listResources("exile/errand_prizes", id -> id.getPath().endsWith(".json")).forEach((id, res) -> {
                try (Reader r = res.openAsReader()) {
                    JsonObject j = JsonParser.parseReader(r).getAsJsonObject();
                    out.put(j.get("tag").getAsString(), ResourceLocation.parse(j.get("loot").getAsString()));
                } catch (Exception ex) {
                    com.mojang.logging.LogUtils.getLogger().warn("Errand prize {} skipped: {}", id, ex.getMessage());
                }
            });
            prizes = Map.copyOf(out);
            readFrom = rm;
        }
        return prizes;
    }

    /** One roll of the prize table of each of {@code doneTags} that has one, for {@code player}. */
    public static List<ItemStack> roll(ServerPlayer player, List<String> doneTags) {
        List<ItemStack> out = new ArrayList<>();
        Map<String, ResourceLocation> all = prizes(player.server);
        for (String tag : doneTags) {
            ResourceLocation id = all.get(tag);
            if (id == null) continue;
            LootTable table = player.server.reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, id));
            out.addAll(table.getRandomItems(new LootParams.Builder(player.serverLevel())
                    .withParameter(LootContextParams.ORIGIN, player.position())
                    .withParameter(LootContextParams.THIS_ENTITY, player)
                    .create(LootContextParamSets.GIFT)));
        }
        return out;
    }

    /** Rolls and hands over the prizes of an errand met; returns what was given. */
    public static List<ItemStack> give(ServerPlayer player, List<String> doneTags) {
        List<ItemStack> won = roll(player, doneTags);
        won.forEach(s -> player.getInventory().placeItemBackInInventory(s.copy()));
        return won;
    }
}
