package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.work.goal.ToolCategory;
import com.cybersicilian.exile.rules.work.goal.WorkGoal;
import com.cybersicilian.exile_command.ExileCommand;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import org.slf4j.Logger;

/**
 * The work goals (#2508): {@code data/<ns>/work_goals/<id>.json}, one {@link WorkGoal} each, and the tool categories
 * they name, {@code data/<ns>/work_tools/<id>.json} ({@code {"entries": [{"tag": "<tag>", "rank": 10}, {"item": "<id>",
 * "rank": 5}]}}). Millénaire's generic goals (gather, harvest, plant, mine, slaughter, cook, craft, tend a furnace,
 * visit) are these files, driving the districts and stations through {@link Hand}. With no file loaded the built-in
 * set keeps the old order: each trade's district, then a station of the trade. Goal fields are snake case; every one
 * but {@code handler} has a default.
 */
@EventBusSubscriber(modid = ExileCommand.MODID)
public final class WorkGoals extends SimpleJsonResourceReloadListener {
    private static final Logger LOG = LogUtils.getLogger();
    /** Used when no goal file loads: the old fixed order, so a broken datapack never leaves the town idle. */
    static final List<WorkGoal> BUILT_IN = builtIn();
    public static final WorkGoals INSTANCE = new WorkGoals();
    static final Tools TOOLS = new Tools();

    private volatile List<WorkGoal> goals = BUILT_IN;
    /** Each goal's {@code icon} item, for the look-at card (#2517); a goal without one shows what the worker holds. */
    private volatile Map<String, ResourceLocation> icons = Map.of();
    /** The station goals' {@code fitting}s (#2451): what a raised building of their trades is fitted with. */
    private volatile List<Fitting> fittings = List.of();
    /**
     * Each goal's {@code yields}: the goods (Commons commodity ids) its work gives, for the town page's Jobs tab
     * (docs/townsfolk-jobs.md). A station goal that names none gives its worker's own trade's product.
     */
    private volatile Map<String, List<String>> yields = Map.of();

    /**
     * What a station goal fits a raised workshop of its trades with (#2451, {@code role/growth/Fittings}): the station
     * block set by the building's work spot, and the item chalked on its in crate's lid so haulers stock it. A station
     * that makes what an out crate orders (a crafting stump, the prep table) also names its {@code order}, chalked on the
     * out crate's lid (#2749). In a goal file: {@code "fitting": {"station": "<block id>", "sample": "<item id>",
     * "order": "<item id>"}}, {@code order} optional.
     */
    public record Fitting(String goal, Set<String> trades, ResourceLocation station, ResourceLocation sample,
                          Optional<ResourceLocation> order) {
    }

    private WorkGoals() {
        super(new Gson(), "work_goals");
    }

    @SubscribeEvent
    public static void register(AddReloadListenerEvent e) {
        e.addListener(INSTANCE);
        e.addListener(TOOLS);
    }

    /** Every goal loaded. */
    public static List<WorkGoal> all() {
        return INSTANCE.goals;
    }

    /** The goods a goal's file says its work gives; empty when it names none. */
    public static List<String> yields(WorkGoal goal) {
        return INSTANCE.yields.getOrDefault(goal.id(), List.of());
    }

    /**
     * A trade's job sheet: the work goals its people may take that name the trade (so not the goals anyone may take,
     * nor leisure), in goal id order. What the Jobs tab lists and a keeper switches off.
     */
    public static List<WorkGoal> tasks(String trade) {
        return all().stream().filter(g -> !g.leisure() && g.trades().contains(trade)).sorted(Comparator.comparing(WorkGoal::id)).toList();
    }

    /**
     * The district kinds a trade works: those its goals name, and its built-in one ({@link DistrictHand#TRADES}). A
     * mason paves roads and quarries pits; real work on any of them stands in for the trade's daily figure.
     */
    public static Set<DistrictKind> kinds(String trade) {
        Set<DistrictKind> out = java.util.EnumSet.noneOf(DistrictKind.class);
        for (WorkGoal g : tasks(trade)) g.districtKind().ifPresent(out::add);
        DistrictKind own = DistrictHand.TRADES.get(trade);
        if (own != null) out.add(own);
        return out;
    }

    /** Every station goal's fitting loaded (#2451), in goal id order. */
    public static List<Fitting> fittings() {
        return INSTANCE.fittings;
    }

    /** The item a goal's file names as its {@code icon}; empty when it names none or nothing by that id is loaded. */
    public static Optional<ItemStack> icon(WorkGoal goal) {
        return Optional.ofNullable(INSTANCE.icons.get(goal.id())).flatMap(BuiltInRegistries.ITEM::getOptional)
                .map(item -> new ItemStack(item));
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<WorkGoal> next = new ArrayList<>();
        Map<String, ResourceLocation> nextIcons = new HashMap<>();
        List<Fitting> nextFittings = new ArrayList<>();
        Map<String, List<String>> nextYields = new HashMap<>();
        files.forEach((rl, json) -> {
            try {
                JsonObject o = json.getAsJsonObject();
                WorkGoal g = parse(rl.getPath(), o);
                List<String> problems = g.problems();
                if (problems.isEmpty()) {
                    next.add(g);
                    if (o.has("icon")) nextIcons.put(g.id(), ResourceLocation.parse(o.get("icon").getAsString()));
                    if (o.has("yields")) {
                        List<String> goods = new ArrayList<>();
                        o.getAsJsonArray("yields").forEach(y -> goods.add(y.getAsString()));
                        nextYields.put(g.id(), List.copyOf(goods));
                    }
                    if (o.has("fitting") && g.handler().equals(WorkGoal.STATION)) {
                        JsonObject f = o.getAsJsonObject("fitting");
                        nextFittings.add(new Fitting(g.id(), Set.copyOf(trades(o)), ResourceLocation.parse(f.get("station").getAsString()),
                                ResourceLocation.parse(f.get("sample").getAsString()),
                                f.has("order") ? Optional.of(ResourceLocation.parse(f.get("order").getAsString())) : Optional.empty()));
                    }
                } else LOG.error("Work goal {} skipped: {}", rl, problems);
            } catch (RuntimeException ex) {
                LOG.error("Work goal {} skipped: {}", rl, ex.getMessage());
            }
        });
        goals = next.isEmpty() ? BUILT_IN : List.copyOf(next);
        icons = Map.copyOf(nextIcons);
        yields = Map.copyOf(nextYields);
        nextFittings.sort(Comparator.comparing(Fitting::goal));
        fittings = List.copyOf(nextFittings);
        com.cybersicilian.exile_command.role.growth.Fittings.forget();
    }

    private static Set<String> trades(JsonObject o) {
        Set<String> trades = new HashSet<>();
        if (o.has("trades")) o.getAsJsonArray("trades").forEach(t -> trades.add(t.getAsString()));
        return trades;
    }

    static WorkGoal parse(String id, JsonObject o) {
        Set<String> trades = trades(o);
        Map<String, Integer> limits = new HashMap<>();
        if (o.has("town_limits")) o.getAsJsonObject("town_limits").entrySet().forEach(e -> limits.put(e.getKey(), e.getValue().getAsInt()));
        WorkGoal.Hours hours = new WorkGoal.Hours(bool(o, "day", true), bool(o, "night", false), num(o, "from", -1), num(o, "to", -1));
        return new WorkGoal(id, o.get("handler").getAsString(), str(o, "place", ""), trades, num(o, "priority", 50),
                num(o, "priority_random", 10), num(o, "action_ticks", 0), num(o, "reoccur_ticks", 0),
                num(o, "stuck_ticks", WorkGoal.STUCK_TICKS), o.has("range") ? o.get("range").getAsDouble() : WorkGoal.RANGE, hours,
                limits, num(o, "max_per_place", 0), num(o, "max_in_town", 0), bool(o, "leisure", false),
                o.has("tool") ? Optional.of(o.get("tool").getAsString()) : Optional.empty(), num(o, "linger_ticks", 100));
    }

    private static int num(JsonObject o, String k, int d) {
        return o.has(k) ? o.get(k).getAsInt() : d;
    }

    private static boolean bool(JsonObject o, String k, boolean d) {
        return o.has(k) ? o.get(k).getAsBoolean() : d;
    }

    private static String str(JsonObject o, String k, String d) {
        return o.has(k) ? o.get(k).getAsString() : d;
    }

    private static List<WorkGoal> builtIn() {
        List<WorkGoal> out = new ArrayList<>();
        DistrictHand.TRADES.forEach((trade, kind) -> out.add(plain("built_in_" + kind.verb, kind.verb, "", Set.of(trade), 100)));
        out.add(plain("built_in_station", WorkGoal.STATION, WorkGoal.TRADE, Set.of(), 50));
        return List.copyOf(out);
    }

    private static WorkGoal plain(String id, String handler, String place, Set<String> trades, int priority) {
        return new WorkGoal(id, handler, place, trades, priority, 0, 0, 0, WorkGoal.STUCK_TICKS, WorkGoal.RANGE,
                WorkGoal.Hours.DAYTIME, Map.of(), 0, 0, false, Optional.empty(), 0);
    }

    /** Whether a stack is the item id or in the {@code #tag} a goal or tool entry names. */
    static boolean matches(ItemStack stack, String match) {
        if (match.startsWith("#")) return stack.is(ItemTags.create(ResourceLocation.parse(match.substring(1))));
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(match);
    }

    private static final net.minecraft.tags.TagKey<net.minecraft.world.item.Item> MODIFIABLE =
            ItemTags.create(ResourceLocation.fromNamespaceAndPath("tconstruct", "modifiable"));

    /** Tinkers keeps a broken tool at one displayed use. Its action hook consults the actual head. */
    static boolean usable(ItemStack tool, DistrictKind kind) {
        if (tool.isEmpty() || com.cybersicilian.exile_command.compat.CoreWork.broken(tool)
                || tool.isDamageableItem() && tool.getDamageValue() >= tool.getMaxDamage()) return false;
        if (!tool.is(MODIFIABLE)) return true;
        return switch (kind) {
            case WOODLOT -> tool.canPerformAction(net.neoforged.neoforge.common.ItemAbilities.AXE_DIG);
            case MINE -> tool.canPerformAction(net.neoforged.neoforge.common.ItemAbilities.PICKAXE_DIG);
            case FIELD -> tool.canPerformAction(net.neoforged.neoforge.common.ItemAbilities.HOE_DIG);
            default -> true;
        };
    }

    /** The tool a goal wants: its category when it names one, else the district kind's own tag. */
    static Predicate<ItemStack> tool(WorkGoal goal, DistrictKind kind) {
        return goal.tool().flatMap(TOOLS::category).<Predicate<ItemStack>>map(c -> s -> c.rank(m -> matches(s, m)).isPresent() && usable(s, kind))
                .orElseGet(() -> DistrictHand.tool(kind));
    }

    /** The goal's tool ranks best first, each as a test, so the best the toolbox holds is taken first. */
    static List<Predicate<ItemStack>> toolsBestFirst(WorkGoal goal, DistrictKind kind) {
        Optional<ToolCategory> c = goal.tool().flatMap(TOOLS::category);
        if (c.isEmpty()) return List.of(DistrictHand.tool(kind));
        List<Predicate<ItemStack>> out = new ArrayList<>();
        for (int rank : c.get().ranksBestFirst()) {
            List<ToolCategory.Entry> at = c.get().at(rank);
            out.add(s -> at.stream().anyMatch(e -> matches(s, e.match())) && usable(s, kind));
        }
        return out;
    }

    /**
     * Orders a goal's tools worst to best (#2517): by tier on the category's probe blocks, then entry rank, then speed
     * ({@link ToolCategory.Score}). Without a category every tool ties, so the first found is taken.
     */
    static Comparator<ItemStack> better(@Nullable WorkGoal goal) {
        Optional<ToolCategory> c = goal == null ? Optional.empty() : goal.tool().flatMap(TOOLS::category);
        if (c.isEmpty()) return (a, b) -> 0;
        ToolCategory cat = c.get();
        return Comparator.<ItemStack, ToolCategory.Score>comparing(s -> score(cat, s));
    }

    static ToolCategory.Score score(ToolCategory cat, ItemStack s) {
        int tier = cat.tier(p -> probe(p).map(s::isCorrectToolForDrops).orElse(false));
        int rank = cat.rank(m -> matches(s, m)).orElse(-1);
        float speed = cat.speedProbe().flatMap(WorkGoals::probe).map(s::getDestroySpeed).orElse(0f);
        return new ToolCategory.Score(tier, rank, speed);
    }

    /** A probe block, by id or {@code #tag} (its first block); empty when it names nothing loaded. */
    static Optional<BlockState> probe(String id) {
        if (id.startsWith("#")) {
            return BuiltInRegistries.BLOCK.getTag(TagKey.create(Registries.BLOCK, ResourceLocation.parse(id.substring(1))))
                    .flatMap(set -> set.stream().findFirst()).map(h -> h.value().defaultBlockState());
        }
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).map(Block::defaultBlockState);
    }

    /** The tool categories, {@code work_tools}. */
    static final class Tools extends SimpleJsonResourceReloadListener {
        private volatile Map<String, ToolCategory> byId = Map.of();

        private Tools() {
            super(new Gson(), "work_tools");
        }

        Optional<ToolCategory> category(String id) {
            return Optional.ofNullable(byId.get(id));
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
            Map<String, ToolCategory> next = new HashMap<>();
            files.forEach((rl, json) -> {
                try {
                    List<ToolCategory.Entry> entries = new ArrayList<>();
                    JsonObject o = json.getAsJsonObject();
                    o.getAsJsonArray("entries").forEach(el -> {
                        JsonObject e = el.getAsJsonObject();
                        String match = e.has("tag") ? "#" + e.get("tag").getAsString() : e.get("item").getAsString();
                        entries.add(new ToolCategory.Entry(match, e.has("rank") ? e.get("rank").getAsInt() : 0));
                    });
                    List<String> tiers = new ArrayList<>();
                    if (o.has("tiers")) o.getAsJsonArray("tiers").forEach(t -> tiers.add(t.getAsString()));
                    next.put(rl.getPath(), new ToolCategory(rl.getPath(), entries, tiers));
                } catch (RuntimeException ex) {
                    LOG.error("Work tools {} skipped: {}", rl, ex.getMessage());
                }
            });
            byId = Map.copyOf(next);
        }
    }
}
