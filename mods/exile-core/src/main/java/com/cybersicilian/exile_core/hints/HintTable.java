package com.cybersicilian.exile_core.hints;

import com.cybersicilian.exile.rules.hints.Hint;
import com.cybersicilian.exile.rules.hints.HintBook;
import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * The first-steps hints, from {@code data/<ns>/exile/hints/*.json}. Each file maps a key to one hint; the hint's id
 * is {@code <ns>:<key>} (or the key itself, if it already has a namespace):
 * <pre>{ "first_log": { "trigger": "pickup", "match": "#minecraft:logs", "text": "exile_core.hint.first_log",
 *                    "delay": 20, "order": 0, "replaces": "other_mod:some_hint", "tooltip": true } }</pre>
 * Keys starting with {@code _} are notes and skipped. Only {@code trigger} and {@code text} are required.
 * {@code tooltip} marks a diegetic process's how-to: that once it also stands in the world as a card ({@link HintTip}). See {@link ExileHints} for the triggers Core fires.
 */
public final class HintTable extends SimpleJsonResourceReloadListener {
    public static final HintTable INSTANCE = new HintTable();

    private volatile HintBook book = HintBook.empty();

    private HintTable() { super(new Gson(), "exile/hints"); }

    public HintBook book() { return book; }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<Hint> hints = new ArrayList<>();
        files.forEach((file, json) -> {
            try {
                for (Map.Entry<String, JsonElement> e : json.getAsJsonObject().entrySet()) {
                    if (e.getKey().startsWith("_")) continue; // a note, such as "_note"
                    try {
                        JsonObject o = e.getValue().getAsJsonObject();
                        String id = e.getKey().contains(":") ? e.getKey() : file.getNamespace() + ":" + e.getKey();
                        hints.add(new Hint(id, str(o, "trigger"), str(o, "match"), str(o, "text"),
                                o.has("delay") ? o.get("delay").getAsInt() : 0,
                                o.has("order") ? o.get("order").getAsInt() : 0, str(o, "replaces"),
                                o.has("tooltip") && o.get("tooltip").getAsBoolean()));
                    } catch (RuntimeException ex) {
                        ExileCore.LOGGER.error("Bad hint {} in {}: {}", e.getKey(), file, ex.getMessage());
                    }
                }
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad hint file {}: {}", file, ex.getMessage());
            }
        });
        book = new HintBook(hints);
        ExileCore.LOGGER.info("Exile Core: {} first-steps hints", book.size());
    }

    private static String str(JsonObject o, String key) {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString() : null;
    }
}
