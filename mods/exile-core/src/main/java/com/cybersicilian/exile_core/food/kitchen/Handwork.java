package com.cybersicilian.exile_core.food.kitchen;

import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.work.Swing;
import com.cybersicilian.exile_core.work.Worker;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.crafting.CraftingStumpBlockEntity;
import com.cybersicilian.exile_core.crafting.StationAssignments;
import com.cybersicilian.exile_core.crafting.tier.StationTiers;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.food.Cooking;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The cook's hand tools at work (food tab: Intermediates; Ian 2026-11-29: kneading and rolling, grinding, made
 * diegetic). An ingredient lies on a place of the prep table's tray; using a tool on it is one stroke, and after the recipe's
 * strokes the ingredient turns into its worked form in place: dough under a rolling pin becomes crust or pasta, wheat
 * under a pestle becomes flour. Each finished piece spends calories, trains Cooking (stamped like any dish when it is
 * food) and wears the tool. Recipes are data, {@code data/<ns>/exile/handwork/*.json}, keyed by any id:
 * <pre>{ "exile_core:flour": { "tool": "exile_core:kitchen_tools/mortar", "input": { "tag": "c:crops/wheat" },
 *   "output": { "id": "create:wheat_flour", "count": 1 }, "strokes": 6, "calories": 4, "xp": 2 } }</pre>
 * {@code tool} is an item tag; {@code input} an {@code item} or {@code tag}; {@code xp} is Cooking XP for a non-food
 * output (a food output takes its tier's XP through {@link Cooking#dishCooked}). A recipe whose items are missing
 * (a mod not installed) is skipped.
 */
public final class Handwork extends SimpleJsonResourceReloadListener {
    public static final Handwork INSTANCE = new Handwork();
    /** Ticks between strokes at the body's own pace ({@link Swing}): a press of the dough, a pass of the knife. */
    private static final int TEMPO = 12;

    public record Recipe(ResourceLocation id, TagKey<Item> tool, @Nullable Item inputItem, @Nullable TagKey<Item> inputTag,
                         Item output, int count, int strokes, double calories, double xp) {
        boolean takes(ItemStack held, ItemStack on) {
            return held.is(tool) && (inputItem != null ? on.is(inputItem) : on.is(inputTag));
        }
    }

    /** A stroke in progress: who, where, which recipe, how many strokes so far. Lost on a restart, as a half-kneaded lump would be. */
    private record Progress(ResourceLocation recipe, int strokes) {}

    private final List<Recipe> recipes = new ArrayList<>();
    private final Map<UUID, Map<Long, Progress>> working = new HashMap<>();

    private Handwork() { super(new Gson(), "exile/handwork"); }

    public List<Recipe> all() { return List.copyOf(recipes); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        recipes.clear();
        working.clear();
        files.forEach((file, json) -> {
            for (Map.Entry<String, JsonElement> e : json.getAsJsonObject().entrySet()) {
                if (e.getKey().startsWith("_")) continue;
                try {
                    Recipe r = parse(ResourceLocation.parse(e.getKey()), e.getValue().getAsJsonObject());
                    if (r != null) recipes.add(r);
                } catch (RuntimeException ex) {
                    ExileCore.LOGGER.error("Bad handwork recipe {} in {}: {}", e.getKey(), file, ex.getMessage());
                }
            }
        });
        ExileCore.LOGGER.info("Exile Core: {} handwork recipes", recipes.size());
    }

    @Nullable
    private static Recipe parse(ResourceLocation id, JsonObject o) {
        TagKey<Item> tool = TagKey.create(Registries.ITEM, ResourceLocation.parse(GsonHelper.getAsString(o, "tool")));
        JsonObject in = GsonHelper.getAsJsonObject(o, "input");
        Item inputItem = null;
        TagKey<Item> inputTag = null;
        if (in.has("tag")) inputTag = TagKey.create(Registries.ITEM, ResourceLocation.parse(GsonHelper.getAsString(in, "tag")));
        else {
            ResourceLocation item = ResourceLocation.parse(GsonHelper.getAsString(in, "item"));
            if (!BuiltInRegistries.ITEM.containsKey(item)) return null;
            inputItem = BuiltInRegistries.ITEM.get(item);
        }
        JsonObject out = GsonHelper.getAsJsonObject(o, "output");
        ResourceLocation outId = ResourceLocation.parse(GsonHelper.getAsString(out, "id"));
        if (!BuiltInRegistries.ITEM.containsKey(outId)) return null;
        return new Recipe(id, tool, inputItem, inputTag, BuiltInRegistries.ITEM.get(outId), GsonHelper.getAsInt(out, "count", 1),
                Math.max(1, GsonHelper.getAsInt(o, "strokes", 5)), GsonHelper.getAsDouble(o, "calories", 4),
                GsonHelper.getAsDouble(o, "xp", 2));
    }

    @Nullable
    Recipe find(ItemStack held, ItemStack on) {
        if (held.isEmpty() || on.isEmpty()) return null;
        for (Recipe r : recipes) if (r.takes(held, on)) return r;
        return null;
    }

    /**
     * One stroke of {@code held} on the stump cell {@code (row, col)}. Returns false when no handwork recipe takes this
     * tool and the cell's item, so the click falls through to laying the held item down.
     */
    public static boolean work(ServerPlayer player, CraftingStumpBlockEntity station, ItemStack held, int row, int col) {
        if (!StationAssignments.PREP.equals(station.stationId())) return false;   // the kitchen's board, not a stump
        ItemStack on = station.at(row, col);
        Recipe r = INSTANCE.find(held, on);
        if (r == null) return false;
        ServerLevel level = player.serverLevel();
        BlockPos pos = station.getBlockPos();
        long key = pos.asLong() * 64 + (long) row * station.size() + col;   // a tray place (#2129) as a cell
        Map<Long, Progress> mine = INSTANCE.working.computeIfAbsent(player.getUUID(), k -> new HashMap<>());
        Progress p = mine.get(key);
        int done = (p != null && p.recipe().equals(r.id()) ? p.strokes() : 0)
                + Swing.stroke(Worker.of(player), pos, TEMPO, Skill.COOKING, beat(r), "kitchen");
        stroke(level, pos, on, r);
        if (done < r.strokes()) {
            mine.put(key, new Progress(r.id(), done));
            Cue.glance(player, pos, Cue.Gauge.PROGRESS, done / (double) r.strokes(), new ItemStack(r.output(), r.count()));
            return true;
        }
        mine.remove(key);
        if (!ExileXp.of(player).calories().trySpend(r.calories())) {
            Cue.spent(player);
            return true;
        }
        ItemStack made = new ItemStack(r.output(), r.count());
        com.cybersicilian.exile_core.contamination.LandContamination.carryFrom(made, java.util.List.of(on));   // a hot piece stays hot (#2797)
        if (FoodStacks.food(made) != null) {
            int cap = StationTiers.gradeCap(level, pos, station.station(), player, ExileFood.CFG.maxGrade());   // the kitchen's tier (#2129)
            int grade = Math.min(Cooking.withFlavor(Cooking.rollGrade(player), java.util.List.of(on.copyWithCount(1))), cap);   // a savoury crop (#1014)
            com.cybersicilian.exile_core.food.DishIngredients.record(made,java.util.List.of(on));
            Cooking.dishCooked(player, made, level, r.xp(), grade, Cooking.baseLevel(player));
        }
        else ExileXp.award(player, Skill.COOKING, r.xp());
        ItemStack rest = on.copy();
        rest.shrink(1);
        if (rest.isEmpty()) station.setAt(row, col, made);   // the worked piece stays on the board
        else {
            station.setAt(row, col, rest);
            if (!player.getInventory().add(made)) player.drop(made, false);
        }
        held.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        Cue.done(level, pos);
        return true;
    }

    /** What everyone nearby sees and hears of a stroke: the ingredient's crumbs and the tool's sound. */
    /** The motion a handwork tool makes (#2884): the pestle grinds, a blade cuts, a pin or bare hands knead. */
    static WorkBeat beat(Recipe r) {
        String tool = r.tool().location().getPath();
        if (tool.endsWith("mortar") || tool.contains("pestle")) return WorkBeat.GRIND;
        if (tool.contains("knife") || tool.contains("blade") || tool.contains("cleaver")) return WorkBeat.CUT;
        return WorkBeat.KNEAD;
    }

    private static void stroke(ServerLevel level, BlockPos pos, ItemStack on, Recipe r) {
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, on.copyWithCount(1)),
                pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 4, 0.15, 0.02, 0.15, 0.02);
        SoundEvent sound = r.tool().location().getPath().endsWith("mortar") ? SoundEvents.GRINDSTONE_USE : SoundEvents.WOOL_PLACE;
        level.playSound(null, pos, sound, SoundSource.BLOCKS, 0.5f, 0.9f + level.random.nextFloat() * 0.2f);
    }
}
