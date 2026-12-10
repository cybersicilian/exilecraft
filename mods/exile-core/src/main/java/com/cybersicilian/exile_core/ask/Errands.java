package com.cybersicilian.exile_core.ask;

import com.cybersicilian.exile.rules.ask.Ask;
import com.cybersicilian.exile.rules.ask.Errand;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * What a character has done with everyday errands (#2279, {@link Errand}): the player tags errands set and need
 * (Millénaire's player tags), the errands met (so one isn't paid twice in its stand) and the errands promised (whose
 * lapse costs regard). Keyed by {@code Characters.id}; the errand forms themselves are data,
 * {@code data/<ns>/exile/errands/*.json}, read by {@link #templates}; the stars they are rated in and the reward ladder
 * are {@code data/<ns>/exile/stars.json} ({@link AskStars}). A town mod fills the errands from its shortages and pests
 * and registers them as an {@link Asks.Source}.
 */
public final class Errands extends SavedData {
    static final String NAME = "exile_core_errands";

    /**
     * A promised errand: the ask itself (whose regard it is, what is wanted, the day it lapses), the town it is fetched
     * from (null when brought from anywhere), the giver's name as the player met them, and what lapsing costs. The
     * quest tracker shows promises from this alone (#2683), so the giver need not be loaded.
     */
    public record Promise(Ask ask, UUID from, UUID to, String name, int penalty, List<String> onFailed) {
        public UUID giver() {
            return ask.giver();
        }

        public long due() {
            return ask.due();
        }
    }

    private final Map<UUID, Set<String>> tags = new HashMap<>();
    private final Map<UUID, Map<String, Long>> met = new HashMap<>();
    private final Map<UUID, Map<String, Promise>> promised = new HashMap<>();

    public static Errands get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(Errands::new, Errands::load, null), NAME);
    }

    public Set<String> tags(UUID who) {
        return Set.copyOf(tags.getOrDefault(who, Set.of()));
    }

    public boolean met(UUID who, String askId) {
        return met.getOrDefault(who, Map.of()).containsKey(askId);
    }

    /** Whether {@code who} has promised the errand {@code askId} and not yet met it or let it lapse. */
    public boolean promised(UUID who, String askId) {
        return promised.getOrDefault(who, Map.of()).containsKey(askId);
    }

    /** The errands {@code who} has promised and not yet met or let lapse, by ask id (some may be past due). */
    public Map<String, Promise> promises(UUID who) {
        return Map.copyOf(promised.getOrDefault(who, Map.of()));
    }

    /** The player takes an errand on from {@code giverName}: it now costs regard if it lapses. */
    public void promise(UUID who, Errand e, String giverName) {
        promised.computeIfAbsent(who, k -> new HashMap<>()).put(e.ask().id(),
                new Promise(e.ask(), e.from(), e.to(), giverName, e.penalty(), e.onFailed()));
        setDirty();
    }

    /**
     * Counts {@code n} more towards a promised errand (a hunt's heads), never past what it asks; false when {@code who}
     * holds no such promise.
     */
    public boolean count(UUID who, String askId, int n) {
        Promise p = promised.getOrDefault(who, Map.of()).get(askId);
        if (p == null || n <= 0 || p.ask().met()) return false;
        Ask a = p.ask();
        promised.get(who).put(askId, new Promise(a.withDone(Math.min(a.amount(), a.done() + n)), p.from(), p.to(), p.name(),
                p.penalty(), p.onFailed()));
        setDirty();
        return true;
    }

    /** How far {@code who} has come on a promised errand: its heads so far, or 0 when it isn't promised. */
    public int progress(UUID who, String askId) {
        Promise p = promised.getOrDefault(who, Map.of()).get(askId);
        return p == null ? 0 : p.ask().done();
    }

    /** An errand met: remembered through its stand, its promise kept, its tags set. */
    public void done(UUID who, Errand e) {
        met.computeIfAbsent(who, k -> new HashMap<>()).put(e.ask().id(), e.ask().due());
        promised.getOrDefault(who, new HashMap<>()).remove(e.ask().id());
        tags.computeIfAbsent(who, k -> new HashSet<>()).addAll(e.onDone());
        setDirty();
    }

    /**
     * The promises of {@code who} that lapsed before {@code today}, removed with their tags set; the caller takes the
     * regard. Errands met long ago are forgotten here too.
     */
    public List<Promise> lapse(UUID who, long today) {
        List<Promise> out = new ArrayList<>();
        Map<String, Promise> mine = promised.getOrDefault(who, new HashMap<>());
        mine.values().removeIf(p -> {
            if (p.due() >= today) return false;
            out.add(p);
            tags.computeIfAbsent(who, k -> new HashSet<>()).addAll(p.onFailed());
            return true;
        });
        met.getOrDefault(who, new HashMap<>()).values().removeIf(due -> due < today);
        if (!out.isEmpty()) setDirty();
        return out;
    }

    // --- templates ---

    private static volatile ResourceManager readFrom;
    private static volatile List<Errand.Template> templates = List.of();

    /** Every errand form in the data, read again after a reload. A form that doesn't parse is skipped and logged. */
    public static List<Errand.Template> templates(MinecraftServer server) {
        ResourceManager rm = server.getResourceManager();
        if (rm != readFrom) {
            List<Errand.Template> out = new ArrayList<>();
            rm.listResources("exile/errands", id -> id.getPath().endsWith(".json")).forEach((id, res) -> {
                try (Reader r = res.openAsReader()) {
                    String name = id.getPath().substring("exile/errands/".length()).replace(".json", "");
                    out.add(template(id.getNamespace() + ":" + name, JsonParser.parseReader(r).getAsJsonObject()));
                } catch (Exception ex) {
                    com.mojang.logging.LogUtils.getLogger().warn("Errand form {} skipped: {}", id, ex.getMessage());
                }
            });
            templates = List.copyOf(out);
            readFrom = rm;
        }
        return templates;
    }

    static Errand.Template template(String id, JsonObject j) {
        JsonObject reward = j.has("reward") ? j.getAsJsonObject("reward") : new JsonObject();
        JsonObject tagsOf = j.has("tags") ? j.getAsJsonObject("tags") : new JsonObject();
        JsonObject hunt = j.has("hunt") ? j.getAsJsonObject("hunt") : null;
        return new Errand.Template(id,
                Ask.Kind.valueOf(j.get("kind").getAsString().toUpperCase(Locale.ROOT)),
                Errand.Binding.valueOf(j.has("with") ? j.get("with").getAsString().toUpperCase(Locale.ROOT) : "GIVER"),
                j.get("days").getAsInt(), num(j, "days_of_use", 1), num(j, "below", 0.6), (int) num(j, "min_regard", 0),
                num(reward, "pay", 1.2), (int) num(reward, "regard", 3), (int) num(j, "penalty", 0),
                strings(j, "requires"), strings(j, "forbids"), strings(tagsOf, "done"), strings(tagsOf, "failed"),
                hunt == null ? null : new Errand.Hunt((int) num(hunt, "heads", 1), (long) num(hunt, "per_head", 0)),
                strings(j, "months"), strings(j, "goods"));
    }

    private static double num(JsonObject j, String key, double fallback) {
        return j.has(key) ? j.get(key).getAsDouble() : fallback;
    }

    private static List<String> strings(JsonObject j, String key) {
        List<String> out = new ArrayList<>();
        if (j.has(key)) for (JsonElement e : j.getAsJsonArray(key)) out.add(e.getAsString());
        return out;
    }

    // --- save ---

    static Errands load(CompoundTag tag, HolderLookup.Provider provider) {
        Errands e = new Errands();
        for (String key : tag.getAllKeys()) {
            UUID who;
            try {
                who = UUID.fromString(key);
            } catch (IllegalArgumentException ignored) {
                continue;
            }
            CompoundTag c = tag.getCompound(key);
            Set<String> t = new HashSet<>();
            for (Tag s : c.getList("tags", Tag.TAG_STRING)) t.add(s.getAsString());
            if (!t.isEmpty()) e.tags.put(who, t);
            CompoundTag m = c.getCompound("met");
            Map<String, Long> mm = new HashMap<>();
            for (String id : m.getAllKeys()) mm.put(id, m.getLong(id));
            if (!mm.isEmpty()) e.met.put(who, mm);
            CompoundTag p = c.getCompound("promised");
            Map<String, Promise> pm = new HashMap<>();
            for (String id : p.getAllKeys()) {
                CompoundTag q = p.getCompound(id);
                List<String> failed = new ArrayList<>();
                for (Tag s : q.getList("failed", Tag.TAG_STRING)) failed.add(s.getAsString());
                // promises saved before #2683 hold only giver, due, penalty and failed: they lapse as before, untracked
                Ask ask = new Ask(kind(q.getString("kind")), id, q.getUUID("giver"),
                        q.hasUUID("town") ? q.getUUID("town") : null, q.getString("want"), q.getInt("amount"),
                        q.getInt("done"), q.getLong("due"), q.getInt("stars"));
                pm.put(id, new Promise(ask, q.hasUUID("from") ? q.getUUID("from") : null,
                        q.hasUUID("to") ? q.getUUID("to") : null, q.getString("name"),
                        q.getInt("penalty"), failed));
            }
            if (!pm.isEmpty()) e.promised.put(who, pm);
        }
        return e;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        Set<UUID> all = new HashSet<>(tags.keySet());
        all.addAll(met.keySet());
        all.addAll(promised.keySet());
        for (UUID who : all) {
            CompoundTag c = new CompoundTag();
            c.put("tags", strings(tags.getOrDefault(who, Set.of())));
            CompoundTag m = new CompoundTag();
            met.getOrDefault(who, Map.of()).forEach(m::putLong);
            c.put("met", m);
            CompoundTag p = new CompoundTag();
            promised.getOrDefault(who, Map.of()).forEach((id, q) -> {
                CompoundTag t = new CompoundTag();
                t.putUUID("giver", q.giver());
                t.putLong("due", q.due());
                t.putInt("penalty", q.penalty());
                t.put("failed", strings(q.onFailed()));
                t.putString("kind", q.ask().kind().name());
                if (q.ask().town() != null) t.putUUID("town", q.ask().town());
                t.putString("want", q.ask().want());
                t.putInt("amount", q.ask().amount());
                t.putInt("done", q.ask().done());
                t.putInt("stars", q.ask().stars());
                if (q.from() != null) t.putUUID("from", q.from());
                if (q.to() != null) t.putUUID("to", q.to());
                t.putString("name", q.name());
                p.put(id, t);
            });
            c.put("promised", p);
            tag.put(who.toString(), c);
        }
        return tag;
    }

    private static Ask.Kind kind(String name) {
        for (Ask.Kind k : Ask.Kind.values()) if (k.name().equals(name)) return k;
        return Ask.Kind.DELIVERY;
    }

    private static ListTag strings(java.util.Collection<String> values) {
        ListTag out = new ListTag();
        for (String s : values) out.add(StringTag.valueOf(s));
        return out;
    }
}
