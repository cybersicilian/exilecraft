package com.cybersicilian.exile_core.leads;

import com.cybersicilian.exile.rules.leads.Chapter;
import com.cybersicilian.exile.rules.leads.Lead;
import com.cybersicilian.exile.rules.leads.LeadBook;
import com.cybersicilian.exile.rules.leads.Step;
import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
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
 * The Leads, from {@code data/<ns>/exile/leads/*.json}. A file may declare a chapter and any number of leads;
 * leads may name a chapter from another file (Frontier writes its leads into Core's chapters):
 * <pre>{
 *   "chapter": { "id": "landfall", "act": 0, "title": "exile_core.lead.chapter.landfall",
 *                "closing": "exile_core.lead.chapter.landfall.closing" },
 *   "leads": {
 *     "twist": { "order": 3, "title": "exile_core.lead.twist", "body": "exile_core.lead.twist.body",
 *                "closing": "exile_core.lead.twist.closing", "after": ["stump"],
 *                "early": { "kind": "trigger", "trigger": "pickup", "match": "exile_tinkers:plant_fibre" },
 *                "steps": [ { "kind": "trigger", "trigger": "craft", "match": "exile_tinkers:cordage", "count": 2 } ],
 *                "notes": ["exile_core:first_plant_fibre"], "learn": ["exile_core:cordage"] } } }</pre>
 * Ids without a namespace take the file's ({@code twist} in {@code exile_core} is {@code exile_core:twist}); a
 * lead's {@code chapter} defaults to the file's chapter. Step kinds: {@code trigger}, {@code have}, {@code kill},
 * {@code skill} (with {@code skill} and {@code level}), {@code biome}, {@code dimension}, {@code advancement}.
 */
public final class LeadTable extends SimpleJsonResourceReloadListener {
    public static final LeadTable INSTANCE = new LeadTable();

    private volatile LeadBook book = LeadBook.empty();

    private LeadTable() { super(new Gson(), "exile/leads"); }

    public LeadBook book() { return book; }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<Chapter> chapters = new ArrayList<>();
        List<Lead> leads = new ArrayList<>();
        files.forEach((file, json) -> {
            String ns = file.getNamespace();
            try {
                JsonObject root = json.getAsJsonObject();
                String fileChapter = null;
                if (root.has("chapter")) {
                    JsonObject c = root.getAsJsonObject("chapter");
                    String id = ns(ns, str(c, "id") != null ? str(c, "id") : file.getPath());
                    chapters.add(new Chapter(id, c.has("act") ? c.get("act").getAsInt() : 0, str(c, "title"), str(c, "closing")));
                    fileChapter = id;
                }
                if (!root.has("leads")) return;
                for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("leads").entrySet()) {
                    try {
                        leads.add(lead(ns, ns(ns, e.getKey()), fileChapter, e.getValue().getAsJsonObject()));
                    } catch (RuntimeException ex) {
                        ExileCore.LOGGER.error("Bad lead {} in {}: {}", e.getKey(), file, ex.getMessage());
                    }
                }
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad lead file {}: {}", file, ex.getMessage());
            }
        });
        LeadBook b = new LeadBook(chapters, leads);
        for (String p : b.problems()) ExileCore.LOGGER.warn("Exile Core leads: {}", p);
        book = b;
        ExileCore.LOGGER.info("Exile Core: {} leads in {} chapters", b.size(), b.chapters().size());
    }

    private static Lead lead(String ns, String id, String fileChapter, JsonObject o) {
        String chapter = str(o, "chapter") != null ? ns(ns, str(o, "chapter")) : fileChapter;
        List<Step> steps = new ArrayList<>();
        for (JsonElement s : o.getAsJsonArray("steps")) steps.add(step(s.getAsJsonObject()));
        Step early = o.has("early") ? step(o.getAsJsonObject("early")) : null;
        return new Lead(id, chapter, o.has("order") ? o.get("order").getAsInt() : 0, str(o, "title"), str(o, "body"),
                str(o, "closing"), steps, o.has("ordered") && o.get("ordered").getAsBoolean(),
                ids(ns, o.getAsJsonArray("after")), early, ids(ns, o.getAsJsonArray("notes")),
                ids(ns, o.getAsJsonArray("learn")), strings(o.getAsJsonArray("give")));
    }

    static Step step(JsonObject s) {
        Step.Kind kind = Step.Kind.of(str(s, "kind"));
        String trigger = kind == Step.Kind.SKILL ? str(s, "skill") : str(s, "trigger");
        int count = kind == Step.Kind.SKILL && s.has("level") ? s.get("level").getAsInt()
                : s.has("count") ? s.get("count").getAsInt() : 1;
        return new Step(kind, trigger, str(s, "match"), count, str(s, "icon"), str(s, "text"));
    }

    private static String ns(String ns, String id) { return id.contains(":") ? id : ns + ":" + id; }

    private static List<String> ids(String ns, JsonArray a) {
        List<String> out = new ArrayList<>();
        if (a != null) for (JsonElement e : a) out.add(ns(ns, e.getAsString()));
        return out;
    }

    private static List<String> strings(JsonArray a) {
        List<String> out = new ArrayList<>();
        if (a != null) for (JsonElement e : a) out.add(e.getAsString());
        return out;
    }

    private static String str(JsonObject o, String key) {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString() : null;
    }
}
