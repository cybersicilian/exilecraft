package com.cybersicilian.exile_core.recipes;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.recipes.IdPatterns;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.crafting.RecipeSkills;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Learned patterns (#2570; the design bible's "Production lines and research", #22): a machine runs a crafting recipe
 * only once its owner has hand-crafted that recipe enough times to know its pattern, fewer with skill. Counted per
 * character ({@link Characters#id}) in the server's saved data, so a crafter whose owner is asleep or offline still
 * knows what it may make. Hand crafts are your own grid ({@code PlayerEvent.ItemCraftedEvent}, the recipe found again
 * from the grid) and the crafting stump and its stations ({@code CraftingStumpBlockEntity.craft}); each completed set
 * counts toward learning its pattern. Only {@link RecipeType#CRAFTING} recipes need a pattern: a machine's own recipe types (Create's
 * mechanical crafting, a press, a mill) are not made by hand and run as before. The gated machines (#2575): Create's
 * mechanical crafter, AE2's molecular assembler (fed by a pattern provider or holding its own pattern), and, by
 * {@link #machineMayMake}, Oritech's assembler where its recipe makes what a hand recipe makes. Callers go through
 * {@code compat.MachineRuns}.
 *
 * <p>How many crafts, from {@code data/<ns>/exile/patterns/*.json}:
 * <pre>{ "crafts": 6, "least": 2, "per_levels": 20, "skill": "construction", "recipes": ["minecraft:*"] }</pre>
 * {@code crafts} at skill level 0, one fewer per {@code per_levels} levels, never under {@code least}; {@code crafts: 0}
 * needs no pattern. The skill is the file's {@code skill}, else the one the hand craft trains (the station's, or the
 * {@code recipe_skills} rule's). The first file naming a recipe wins, in file-id order; a file with
 * {@code "default": true} (no {@code recipes}) covers the rest. With no files at all, {@link Rule#FALLBACK}.
 *
 * <p>A machine's output is base output: the stump's skill extras ({@code TierWork.extra}, material savings) are a hand
 * craft's and never reach a machine. Server thread only.
 */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class Patterns {
    /** Hint triggers: the first pattern a player learns, and the first time a machine of theirs is refused one. */
    public static final String LEARNED_HINT = "exile_core:pattern_learned", UNKNOWN_HINT = "exile_core:pattern_unknown";
    /** How near the crafter its owner must be to see the refusal's mark. */
    private static final double TELL_RANGE = 24;
    /** Ticks between two tells at one machine. */
    private static final long TELL_EVERY = 40;
    private static final Map<GlobalPos, Long> TOLD = new HashMap<>();
    private static RecipeManager handIndexed;
    private static Map<Item, List<ResourceLocation>> handByItem = Map.of();

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent e) {
        handIndexed = null;
        handByItem = Map.of();
        TOLD.clear();
    }

    /** One file's rule. */
    public record Rule(int crafts, int least, int perLevels, @Nullable Skill skill, IdPatterns recipes) {
        public static final Rule FALLBACK = new Rule(6, 2, 20, null, IdPatterns.NONE);

        /** Hand crafts needed at this skill level; 0 when the recipe needs no pattern. */
        public int needed(int level) {
            if (crafts <= 0) return 0;
            int fewer = perLevels > 0 ? Math.max(0, level) / perLevels : 0;
            return Math.max(Math.max(1, Math.min(least, crafts)), crafts - fewer);
        }
    }

    private static final Rules RULES = new Rules();

    private Patterns() {}

    /** The rule for {@code recipe}. */
    public static Rule rule(ResourceLocation recipe) { return RULES.rule(recipe); }

    /** Whether {@code character} knows {@code recipe}'s pattern (or it needs none). */
    public static boolean knows(MinecraftServer server, UUID character, ResourceLocation recipe) {
        if (rule(recipe).crafts() <= 0) return true;
        Data data = Data.get(server);
        String id = recipe.toString();
        return data.world.contains(id) || data.known(character).contains(id);
    }

    /**
     * Every character knows {@code recipe}'s pattern from now on: the world researched it (Manifold's research on the
     * engine, #1145, through exile-compat).
     */
    public static void learnWorld(MinecraftServer server, ResourceLocation recipe) {
        Data data = Data.get(server);
        if (data.world.add(recipe.toString())) data.setDirty();
    }

    /**
     * Whether {@code character} (null: world research only) knows an optional pattern {@code pattern}. Returns true when
     * {@code pattern} is null, or when the world or character knows it (#3326).
     */
    public static boolean knowsDish(@Nullable MinecraftServer server, @Nullable UUID character, @Nullable ResourceLocation pattern) {
        if (pattern == null || server == null) return true;
        if (rule(pattern).crafts() <= 0) return true;
        Data data = Data.get(server);
        String id = pattern.toString();
        return data.world.contains(id) || (character != null && !Util.NIL_UUID.equals(character) && data.known(character).contains(id));
    }

    /** Hand crafts {@code p} still needs for {@code recipe}'s pattern at their skill now; 0 once known. */
    public static int left(ServerPlayer p, ResourceLocation recipe, @Nullable Skill trains) {
        MinecraftServer server = p.getServer();
        UUID who = Characters.id(p);
        if (server == null || knows(server, who, recipe)) return 0;
        Rule rule = rule(recipe);
        return Math.max(0, rule.needed(level(p, rule, trains)) - Data.get(server).count(who, recipe.toString()));
    }

    /**
     * {@code p} made {@code recipe} by hand, training {@code trains} (null: no skill). Counts toward its pattern; when the
     * count reaches what their skill needs, they know it. Returns the crafts still needed, 0 once known.
     */
    public static int handCrafted(ServerPlayer p, ResourceLocation recipe, @Nullable Skill trains) {
        MinecraftServer server = p.getServer();
        if (server == null || p instanceof FakePlayer) return 0;
        UUID who = Characters.id(p);
        if (knows(server, who, recipe)) return 0;
        Rule rule = rule(recipe);
        Data data = Data.get(server);
        String id = recipe.toString();
        int made = data.count(who, id) + 1;
        int needed = rule.needed(level(p, rule, trains));
        if (made < needed) {
            data.counts.computeIfAbsent(who, k -> new HashMap<>()).put(id, made);
            data.setDirty();
            return needed - made;
        }
        learn(server, who, recipe);
        ExileHints.fire(p, LEARNED_HINT, id);
        return 0;
    }

    /** {@code character} knows {@code recipe}'s pattern from now on (also for tests and commands). */
    public static void learn(MinecraftServer server, UUID character, ResourceLocation recipe) {
        Data data = Data.get(server);
        String id = recipe.toString();
        data.known.computeIfAbsent(character, k -> new LinkedHashSet<>()).add(id);
        Map<String, Integer> counts = data.counts.get(character);
        if (counts != null) counts.remove(id);
        data.setDirty();
    }

    /**
     * Whether a machine at {@code at} owned by {@code owner} (null or nil: nobody, who knows nothing) may run
     * {@code holder}. A refused crafting recipe shows its owner, if awake and near, the skill mark on the machine, and
     * the first time the Ledger's Notes say why.
     */
    public static boolean machineMay(ServerLevel level, BlockPos at, @Nullable UUID owner, RecipeHolder<?> holder) {
        if (holder.value().getType() != RecipeType.CRAFTING) return true;
        if (rule(holder.id()).crafts() <= 0) return true;
        if (owner == null || Util.NIL_UUID.equals(owner)) return false;
        if (knows(level.getServer(), owner, holder.id())) return true;
        tell(level, at, owner, holder.id());
        return false;
    }

    /**
     * Whether a machine at {@code at} owned by {@code owner} may make {@code result} by a recipe of its own that mirrors
     * the grid (#2575; Oritech's assembler, "kept recipes run the grid's recipe faster"): when a crafting recipe that
     * needs a pattern also makes that item, the owner must know one such recipe's pattern. An item no hand recipe
     * makes (a motor, a processing unit) is the machine's own work and needs none. Refusals tell as
     * {@link #machineMay} does.
     */
    public static boolean machineMayMake(ServerLevel level, BlockPos at, @Nullable UUID owner, ItemStack result) {
        if (result.isEmpty()) return true;
        List<ResourceLocation> hand = handRecipes(level).getOrDefault(result.getItem(), List.of());
        ResourceLocation first = null;
        for (ResourceLocation id : hand) {
            if (rule(id).crafts() <= 0) continue;
            if (first == null) first = id;
            if (owner != null && !Util.NIL_UUID.equals(owner) && knows(level.getServer(), owner, id)) return true;
        }
        if (first == null) return true;
        if (owner != null && !Util.NIL_UUID.equals(owner)) tell(level, at, owner, first);
        return false;
    }

    /**
     * Whether a machine at {@code at} owned by {@code owner} may make what the pattern {@code pattern} names when its
     * work is no crafting recipe (#303: a forging pattern, {@code exile_tinkers:forge/...}, for a press). Known by
     * {@link #learn} or hand crafts like any pattern; a rule with {@code crafts: 0} needs none. A refusal tells as
     * {@link #machineMay} does, with {@code hint} (a hint trigger) in place of {@link #UNKNOWN_HINT}.
     */
    public static boolean machineKnows(ServerLevel level, BlockPos at, @Nullable UUID owner, ResourceLocation pattern,
                                       String hint) {
        if (rule(pattern).crafts() <= 0) return true;
        if (owner == null || Util.NIL_UUID.equals(owner)) return false;
        if (knows(level.getServer(), owner, pattern)) return true;
        tell(level, at, owner, pattern, hint);
        return false;
    }

    private static void tell(ServerLevel level, BlockPos at, UUID owner, ResourceLocation recipe) {
        tell(level, at, owner, recipe, UNKNOWN_HINT);
    }

    /**
     * The skill mark on the machine for its owner, if awake and near, and the first time the Ledger's Notes say why; at
     * most once per {@link #TELL_EVERY} ticks a machine, since a machine that retries every tick (Oritech, an AE2
     * pattern provider pushing) would otherwise knock every tick.
     */
    private static void tell(ServerLevel level, BlockPos at, UUID owner, ResourceLocation recipe, String hint) {
        ServerPlayer near = Characters.awake(level.getServer(), owner);
        if (near == null || near.level() != level || !near.blockPosition().closerThan(at, TELL_RANGE)) return;
        GlobalPos where = GlobalPos.of(level.dimension(), at.immutable());
        long now = level.getGameTime();
        Long last = TOLD.get(where);
        if (last != null && now >= last && now - last < TELL_EVERY) return;
        if (TOLD.size() >= 512) TOLD.clear();
        TOLD.put(where, now);
        Cue.no(near, at, Why.UNSKILLED);
        ExileHints.fire(near, hint, recipe.toString());
    }

    /** Candidate hand IDs for output-driven workers. Ownership stays local to the requesting machine. */
    public static List<ResourceLocation> forOutput(ServerLevel level, Item item) {
        return List.copyOf(handRecipes(level).getOrDefault(item, List.of()));
    }

    /** Crafting recipes by the item they make, indexed once per reload (the server's recipe manager changes). */
    private static Map<Item, List<ResourceLocation>> handRecipes(ServerLevel level) {
        RecipeManager manager = level.getRecipeManager();
        if (manager != handIndexed) {
            Map<Item, List<ResourceLocation>> byItem = new HashMap<>();
            for (RecipeHolder<CraftingRecipe> h : manager.getAllRecipesFor(RecipeType.CRAFTING)) {
                ItemStack made = h.value().getResultItem(level.registryAccess());
                if (!made.isEmpty()) byItem.computeIfAbsent(made.getItem(), k -> new ArrayList<>()).add(h.id());
            }
            handByItem = byItem;
            handIndexed = manager;
        }
        return handByItem;
    }

    private static int level(ServerPlayer p, Rule rule, @Nullable Skill trains) {
        Skill skill = rule.skill() != null ? rule.skill() : trains;
        return skill == null ? 0 : ExileXp.of(p).level(skill);
    }

    /** Your own grid (and any vanilla-style crafting result slot): the grid still holds the set when this fires. */
    @SubscribeEvent
    public static void onCrafted(PlayerEvent.ItemCraftedEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer) return;
        if (!(e.getInventory() instanceof CraftingContainer grid) || !(p.level() instanceof ServerLevel level)) return;
        level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid.asCraftInput(), level).ifPresent(h -> {
            RecipeSkills.Rule skilled = RecipeSkills.INSTANCE.rule(h.id());
            handCrafted(p, h.id(), skilled == null ? null : skilled.skill());
        });
    }

    @SubscribeEvent
    public static void onReload(AddReloadListenerEvent e) { e.addListener(RULES); }

    /** The pattern rules, from {@code data/<ns>/exile/patterns/*.json}. */
    static final class Rules extends SimpleJsonResourceReloadListener {
        private final List<Rule> named = new ArrayList<>();
        private Rule fallback = Rule.FALLBACK;

        Rules() { super(new Gson(), "exile/patterns"); }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
            named.clear();
            fallback = Rule.FALLBACK;
            new TreeMap<>(files).forEach((file, json) -> {
                try {
                    JsonObject o = json.getAsJsonObject();
                    List<String> ids = new ArrayList<>();
                    if (o.has("recipes")) o.getAsJsonArray("recipes").forEach(r -> ids.add(r.getAsString()));
                    Rule rule = new Rule(o.has("crafts") ? o.get("crafts").getAsInt() : Rule.FALLBACK.crafts(),
                            o.has("least") ? o.get("least").getAsInt() : Rule.FALLBACK.least(),
                            o.has("per_levels") ? o.get("per_levels").getAsInt() : Rule.FALLBACK.perLevels(),
                            o.has("skill") ? Skill.require(o.get("skill").getAsString()) : null, new IdPatterns(ids));
                    if (o.has("default") && o.get("default").getAsBoolean()) fallback = rule;
                    else named.add(rule);
                } catch (RuntimeException ex) {
                    ExileCore.LOGGER.error("Bad pattern file {}: {}", file, ex.getMessage());
                }
            });
            ExileCore.LOGGER.info("Exile Core: {} pattern rules", named.size() + 1);
        }

        Rule rule(ResourceLocation recipe) {
            String id = recipe.toString();
            for (Rule r : named) if (r.recipes().matches(id)) return r;
            return fallback;
        }
    }

    /** Per character: patterns known, and hand crafts so far toward the rest. */
    static final class Data extends SavedData {
        private static final String NAME = "exile_core_patterns";
        final Map<UUID, Set<String>> known = new HashMap<>();
        final Map<UUID, Map<String, Integer>> counts = new HashMap<>();
        /** Patterns the whole world knows, from research. */
        final Set<String> world = new LinkedHashSet<>();

        static Data get(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Data::new, Data::load, null), NAME);
        }

        Set<String> known(UUID character) { return known.getOrDefault(character, Set.of()); }

        int count(UUID character, String recipe) {
            Map<String, Integer> c = counts.get(character);
            return c == null ? 0 : c.getOrDefault(recipe, 0);
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            CompoundTag all = new CompoundTag();
            Set<UUID> who = new LinkedHashSet<>(known.keySet());
            who.addAll(counts.keySet());
            for (UUID id : who) {
                CompoundTag t = new CompoundTag();
                ListTag list = new ListTag();
                known(id).forEach(r -> list.add(StringTag.valueOf(r)));
                t.put("known", list);
                CompoundTag made = new CompoundTag();
                counts.getOrDefault(id, Map.of()).forEach(made::putInt);
                t.put("counts", made);
                all.put(id.toString(), t);
            }
            tag.put("characters", all);
            ListTag world = new ListTag();
            this.world.forEach(r -> world.add(StringTag.valueOf(r)));
            tag.put("world", world);
            return tag;
        }

        private static Data load(CompoundTag tag, HolderLookup.Provider registries) {
            Data d = new Data();
            tag.getList("world", Tag.TAG_STRING).forEach(s -> d.world.add(s.getAsString()));
            CompoundTag all = tag.getCompound("characters");
            for (String key : all.getAllKeys()) {
                UUID id = UUID.fromString(key);
                CompoundTag t = all.getCompound(key);
                Set<String> known = new LinkedHashSet<>();
                t.getList("known", Tag.TAG_STRING).forEach(s -> known.add(s.getAsString()));
                if (!known.isEmpty()) d.known.put(id, known);
                CompoundTag made = t.getCompound("counts");
                Map<String, Integer> counts = new HashMap<>();
                for (String r : made.getAllKeys()) counts.put(r, made.getInt(r));
                if (!counts.isEmpty()) d.counts.put(id, counts);
            }
            return d;
        }
    }
}
