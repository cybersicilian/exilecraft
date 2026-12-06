package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * What a perk asks of the player, for its tooltip: {@code needs} (what to hold, wear or stand at; empty for nothing),
 * {@code how} (how it is set off, or when it works by itself) and whether it acts in play yet. The first two are each
 * node's own fields in {@code exile/skills/*.json}; live is {@code exile/perk_status/live.json}, written by
 * {@code tools/skills/check_perks.py --write}, which also keeps the running tally (docs/skills/perk-tally.md).
 * There are over a thousand perks, so none should leave the player guessing what to carry or press.
 */
public final class PerkGuide {
    /** One perk's guide. live: it acts in play; a perk still waiting for its verb says so on its tooltip. */
    public record Guide(String needs, String how, boolean live) {
        public static final Guide NONE = new Guide("", "", true);
    }

    static final ResourceLocation LIVE = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "exile/perk_status/live.json");

    /** Replaced whole on each reload, like the skill tables it is read beside. */
    private static volatile Map<String, Guide> GUIDES = Map.of();

    private PerkGuide() {}

    public static Guide of(String nodeId) { return GUIDES.getOrDefault(nodeId, Guide.NONE); }

    /** Reads each node's needs and how from the skill tables, and which nodes act from live.json. */
    static void load(Map<ResourceLocation, JsonElement> files, ResourceManager rm) {
        Set<String> live = live(rm);
        Map<String, Guide> out = new HashMap<>();
        for (JsonElement f : files.values()) {
            if (!f.isJsonObject() || !f.getAsJsonObject().has("branches")) continue;
            JsonObject table = f.getAsJsonObject();
            String skill = table.get("skill").getAsString();
            for (JsonElement b : table.getAsJsonArray("branches")) {
                for (JsonElement ne : b.getAsJsonObject().getAsJsonArray("nodes")) {
                    JsonObject n = ne.getAsJsonObject();
                    String id = skill + "." + n.get("id").getAsString();
                    out.put(id, new Guide(str(n, "needs"), str(n, "how"), live == null || live.contains(id)));
                }
            }
        }
        GUIDES = Map.copyOf(out);
        ExileCore.LOGGER.info("Exile Core: {} perk guides, {} perks live", out.size(),
                out.values().stream().filter(Guide::live).count());
    }

    /** The nodes that act, or null when live.json is missing (then none is marked as waiting). */
    private static Set<String> live(ResourceManager rm) {
        return rm.getResource(LIVE).map(r -> {
            try (Reader in = r.openAsReader()) {
                Set<String> ids = new HashSet<>();
                JsonParser.parseReader(in).getAsJsonObject().getAsJsonArray("live").forEach(e -> ids.add(e.getAsString()));
                return ids;
            } catch (Exception ex) {
                ExileCore.LOGGER.error("Bad {}: {}", LIVE, ex.getMessage());
                return null;
            }
        }).orElse(null);
    }

    private static String str(JsonObject o, String key) { return o.has(key) ? o.get(key).getAsString() : ""; }

    /** Writes a perk's guide into the Ledger view's tag for it. */
    public static void put(CompoundTag t, String nodeId) {
        Guide g = of(nodeId);
        t.putString("needs", g.needs());
        t.putString("how", g.how());
        t.putBoolean("waiting", !g.live());
    }

    /** A guide back out of a Ledger view tag; a tag without one (a feat) reads as {@link Guide#NONE}. */
    public static Guide read(CompoundTag t) {
        return new Guide(t.getString("needs"), t.getString("how"), !t.getBoolean("waiting"));
    }

    /** The tooltip lines: what it needs, how to use it, and a plain warning when it does nothing yet. */
    public static void tip(List<Component> tip, Guide g) {
        if (g == Guide.NONE || g.how().isEmpty() && g.live()) return;
        tip.add(Component.translatableWithFallback("exile_core.perk.needs", "Needs: %s",
                g.needs().isEmpty() ? Component.translatableWithFallback("exile_core.perk.nothing", "nothing") : Component.literal(g.needs()))
                .withStyle(ChatFormatting.DARK_AQUA));
        if (!g.how().isEmpty()) {
            tip.add(Component.translatableWithFallback("exile_core.perk.how", "How: %s", g.how()).withStyle(ChatFormatting.DARK_GREEN));
        }
        if (!g.live()) {
            tip.add(Component.translatableWithFallback("exile_core.perk.waiting", "Not in play yet: it does nothing for now")
                    .withStyle(ChatFormatting.RED));
        }
    }
}
