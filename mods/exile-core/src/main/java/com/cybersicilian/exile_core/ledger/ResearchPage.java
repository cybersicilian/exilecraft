package com.cybersicilian.exile_core.ledger;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * The Ledger's Research page (#3256, #1145, #22): the world's technology tree, queue, progress and kit bank as plain
 * records synced inside {@link Ledger.Pages} under {@value #KEY}. Exile Compat installs {@link Service} against
 * Manifold's {@code ManifoldResearch} and {@code ManifoldTechnologies}, so Exile Core stays decoupled from Manifold.
 * A click on a row queues a technology (with its missing prerequisites) or takes it off the queue through
 * {@link Ledger.Action#RESEARCH_QUEUE} and {@link Ledger.Action#RESEARCH_DEQUEUE}, with no operator permissions needed.
 */
public record ResearchPage(List<Tech> techs, List<String> queue, String head, Map<String, Integer> bank) {
    /** Maximum unlock item/recipe ids carried per technology for icons and hover tooltips. */
    public static final int UNLOCKS_SHOWN = 8;

    public static final String KEY = "research";
    public static final ResearchPage EMPTY = new ResearchPage(List.of(), List.of(), "", Map.of());

    private static final Pattern ACT_PATH = Pattern.compile("^act(\\d+)(?:/|$)");

    /** One kit a technology unit costs. */
    public record Kit(String item, int count) {}

    /**
     * One technology in the tree.
     *
     * @param id            full id, e.g. {@code exile:act1/create_core}
     * @param act           act number (1..9), or 0 when the id does not name one
     * @param kits          kits per unit
     * @param count         total units needed
     * @param units         units finished so far ({@code count} when {@code done})
     * @param done          whether the technology is finished
     * @param queueIndex    0-based position in the world queue, or -1 when not queued
     * @param prerequisites prerequisite technology ids
     * @param unlocks       up to {@link #UNLOCKS_SHOWN} unlock item/recipe ids
     * @param unlockTotal   total number of unlocks on this technology
     * @param order         list sort order from data
     */
    public record Tech(String id, int act, List<Kit> kits, int count, int units, boolean done, int queueIndex,
                       List<String> prerequisites, List<String> unlocks, int unlockTotal, int order) {
        public Tech {
            kits = List.copyOf(kits);
            prerequisites = List.copyOf(prerequisites);
            unlocks = List.copyOf(unlocks);
        }

        public boolean queued() { return queueIndex >= 0; }
    }

    /** Server-side bridge to Manifold's research queue and technology tree; installed by Exile Compat. */
    public interface Service {
        Service NONE = new Service() {
            @Override
            public ResearchPage read(MinecraftServer server) { return EMPTY; }

            @Override
            public boolean enqueue(MinecraftServer server, ResourceLocation id) { return false; }

            @Override
            public boolean dequeue(MinecraftServer server, ResourceLocation id) { return false; }
        };

        ResearchPage read(MinecraftServer server);

        boolean enqueue(MinecraftServer server, ResourceLocation id);

        boolean dequeue(MinecraftServer server, ResourceLocation id);
    }

    public static volatile Service service = Service.NONE;

    /** Client: the page from the last Ledger the server sent, and a monotonic counter for list refresh. */
    public static ResearchPage latest = EMPTY;
    public static long version = 0;

    public ResearchPage {
        techs = List.copyOf(techs);
        queue = List.copyOf(queue);
        bank = Map.copyOf(bank);
    }

    public static void install(Service s) {
        service = s == null ? Service.NONE : s;
    }

    public static void accept(ResearchPage page) {
        latest = page == null ? EMPTY : page;
        version++;
    }

    public boolean any() { return !techs.isEmpty(); }

    public static CompoundTag write(ServerPlayer player) {
        return service.read(player.server).tag();
    }

    /** Extracts the act number from a technology id's path ({@code act1/...} -> 1), or 0 when absent. */
    public static int actOf(ResourceLocation id, int order) {
        Matcher m = ACT_PATH.matcher(id.getPath());
        if (m.find()) return Integer.parseInt(m.group(1));
        return order >= 100 ? order / 100 : 0;
    }

    /** Title Case display name for a technology id ({@code exile:act1/create_core} -> {@code Create Core}). */
    public static String title(String id) {
        int colon = id.indexOf(':');
        String path = colon >= 0 ? id.substring(colon + 1) : id;
        int slash = path.lastIndexOf('/');
        String leaf = slash >= 0 ? path.substring(slash + 1) : path;
        StringBuilder out = new StringBuilder();
        for (String part : leaf.split("[_-]+")) {
            if (part.isEmpty()) continue;
            if (!out.isEmpty()) out.append(' ');
            out.append(Character.toUpperCase(part.charAt(0)));
            if (part.length() > 1) out.append(part.substring(1).toLowerCase(Locale.ROOT));
        }
        return out.isEmpty() ? id : out.toString();
    }

    public CompoundTag tag() {
        CompoundTag t = new CompoundTag();
        t.putString("head", head);
        ListTag q = new ListTag();
        for (String id : queue) q.add(StringTag.valueOf(id));
        t.put("queue", q);
        CompoundTag b = new CompoundTag();
        bank.forEach(b::putInt);
        t.put("bank", b);
        ListTag list = new ListTag();
        for (Tech tech : techs) {
            CompoundTag c = new CompoundTag();
            c.putString("id", tech.id());
            c.putInt("act", tech.act());
            c.putInt("count", tech.count());
            c.putInt("units", tech.units());
            c.putBoolean("done", tech.done());
            c.putInt("q", tech.queueIndex());
            c.putInt("unlock_total", tech.unlockTotal());
            c.putInt("order", tech.order());
            ListTag kits = new ListTag();
            for (Kit k : tech.kits()) {
                CompoundTag kt = new CompoundTag();
                kt.putString("item", k.item());
                kt.putInt("count", k.count());
                kits.add(kt);
            }
            c.put("kits", kits);
            ListTag prereqs = new ListTag();
            for (String p : tech.prerequisites()) prereqs.add(StringTag.valueOf(p));
            c.put("prereqs", prereqs);
            ListTag unlocks = new ListTag();
            for (String u : tech.unlocks()) unlocks.add(StringTag.valueOf(u));
            c.put("unlocks", unlocks);
            list.add(c);
        }
        t.put("techs", list);
        return t;
    }

    public static ResearchPage read(CompoundTag t) {
        if (t == null || t.isEmpty()) return EMPTY;
        String head = t.getString("head");
        List<String> queue = strings(t.getList("queue", Tag.TAG_STRING));
        Map<String, Integer> bank = new LinkedHashMap<>();
        CompoundTag b = t.getCompound("bank");
        for (String key : b.getAllKeys()) {
            int n = b.getInt(key);
            if (n > 0) bank.put(key, n);
        }
        List<Tech> techs = new ArrayList<>();
        ListTag list = t.getList("techs", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag c = list.getCompound(i);
            List<Kit> kits = new ArrayList<>();
            ListTag kl = c.getList("kits", Tag.TAG_COMPOUND);
            for (int j = 0; j < kl.size(); j++) {
                CompoundTag kt = kl.getCompound(j);
                kits.add(new Kit(kt.getString("item"), Math.max(1, kt.getInt("count"))));
            }
            techs.add(new Tech(
                    c.getString("id"),
                    c.getInt("act"),
                    kits,
                    Math.max(1, c.getInt("count")),
                    Math.max(0, c.getInt("units")),
                    c.getBoolean("done"),
                    c.contains("q") ? c.getInt("q") : -1,
                    strings(c.getList("prereqs", Tag.TAG_STRING)),
                    strings(c.getList("unlocks", Tag.TAG_STRING)),
                    c.getInt("unlock_total"),
                    c.getInt("order")));
        }
        return new ResearchPage(techs, queue, head, bank);
    }

    private static List<String> strings(ListTag list) {
        List<String> out = new ArrayList<>(list.size());
        for (int i = 0; i < list.size(); i++) out.add(list.getString(i));
        return out;
    }
}
