package com.cybersicilian.exile_core.dressing;

import com.cybersicilian.exile_core.chemistry.gaswash.GasWashPlant;
import com.cybersicilian.exile_core.multiblock.form.FormTable;
import com.cybersicilian.exile_core.pottery.KilnRecipes;
import com.cybersicilian.exile_core.viewer.ViewerTables;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

/** Shared by the server, the physical workstations and the remote Ledger. No saved item remaps. */
public final class OreFlows extends SimpleJsonResourceReloadListener {
    private static final String FOLDER = "exile/ore_processing";
    private static final OreFlows INSTANCE = new OreFlows();
    private static volatile List<Flow> flows = List.of();

    private OreFlows() { super(new Gson(), FOLDER); }

    private static final ResourceLocation SIFTER = ResourceLocation.parse("exile_core:gravel_riddle");
    private static volatile List<FormTable.Exchange> remoteSifter = List.of();
    public static List<FormTable.Exchange> sifting(boolean local) {
        return local ? FormTable.INSTANCE.exchanges(SIFTER) : remoteSifter;
    }

    private static volatile GasWashPlant.Charge remoteCharge;
    public static GasWashPlant.Charge remoteCharge() { return remoteCharge; }

    static void init() {
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(INSTANCE));
        ViewerTables.share(FOLDER, OreFlows::load);
        ViewerTables.shareOnly("exile/multiblocks", java.util.Set.of(GasWashPlant.ID, SIFTER), files -> {
            remoteSifter = FormTable.exchangesFrom(files.get(SIFTER));
            var plant = files.get(GasWashPlant.ID);
            remoteCharge = plant == null ? null : GasWashPlant.Charge.read(
                    plant.getAsJsonObject().getAsJsonObject("properties").getAsJsonObject("gas_wash"));
        });
    }

    public record Flow(String metal, ResourceLocation raw, ResourceLocation crushed,
                       ResourceLocation ingot, ResourceLocation washed, int count,
                       ResourceLocation crush, ResourceLocation wash, boolean gas) {
        boolean feed(ItemStack stack, boolean block) {
            if (crush == null || stack.isEmpty() || is(stack, crushed) || is(stack, washed) || is(stack, ingot)
                    || tagged(stack, "dusts") || tagged(stack, "storage_blocks") || tagged(stack, "ingots")
                    || tagged(stack, "nuggets") || stack.is(OreDressing.CRUSHED)) return false;
            if (!block && is(stack, raw)) return true;
            return tagged(stack, (block ? "ores/" : "raw_materials/") + metal);
        }

        public ItemStack breakOre(Level level, ItemStack input) {
            return feed(input, false) ? primary(level, input, crush, OreDressing.CRUSHING, crushed, 1) : ItemStack.EMPTY;
        }

        public ItemStack separate(Level level, ItemStack input) {
            return is(input, crushed) ? primary(level, input, wash, OreDressing.SPLASHING, washed, count) : ItemStack.EMPTY;
        }
    }

    public static List<Flow> all() { return flows; }

    public static boolean is(ItemStack stack, ResourceLocation id) {
        return !stack.isEmpty() && BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(id);
    }

    private static boolean tagged(ItemStack stack, String path) {
        return stack.is(TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", path)));
    }

    /** A multiplier belongs to a raw charge only. Require the furnace's own route and matching metal. */
    public static ItemStack gasMetal(Level level, ItemStack stack) {
        if (stack.isEmpty() || stack.is(OreDressing.CRUSHED)) return ItemStack.EMPTY;
        for (Flow f : flows) {
            if (!f.gas || !(f.feed(stack, false) || f.feed(stack, true))) continue;
            ItemStack hot = KilnRecipes.metal(level, stack.copyWithCount(1));
            if (hot.getCount() != 1 || !(is(hot, f.ingot) || tagged(hot, "ingots/" + f.metal))) continue;
            return BuiltInRegistries.ITEM.getOptional(f.ingot).map(ItemStack::new).orElse(ItemStack.EMPTY);
        }
        return ItemStack.EMPTY;
    }

    /** Resolve by id on each operation. A removed or changed recipe cannot spend an old charge after reload. */
    private static ItemStack primary(Level level, ItemStack input, ResourceLocation id, ResourceLocation type,
                                     ResourceLocation expected, int count) {
        var holder = level.getRecipeManager().byKey(id);
        if (holder.isEmpty() || !ModList.get().isLoaded("create")) return ItemStack.EMPTY;
        Recipe<?> recipe = holder.get().value();
        if (!type.equals(BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType()))
                || recipe.getIngredients().size() != 1 || !recipe.getIngredients().getFirst().test(input.copyWithCount(1)))
            return ItemStack.EMPTY;
        ItemStack result = CreateOutput.guaranteed(recipe);
        return is(result, expected) && result.getCount() == count ? result.copy() : ItemStack.EMPTY;
    }

    // Keep optional Create references out of the Core-only class loading path.
    private static final class CreateOutput {
        static ItemStack guaranteed(Recipe<?> recipe) {
            if (!(recipe instanceof com.simibubi.create.content.processing.recipe.ProcessingRecipe<?, ?> processing))
                return ItemStack.EMPTY;
            var outputs = processing.getRollableResults();
            if (outputs.isEmpty() || outputs.getFirst().getChance() != 1.0f) return ItemStack.EMPTY;
            return outputs.getFirst().getStack();
        }
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        load(files);
    }

    private static ResourceLocation id(JsonObject row, String key) {
        return ResourceLocation.parse(GsonHelper.getAsString(row, key));
    }

    static void load(Map<ResourceLocation, JsonElement> files) {
        Map<String, Flow> metals = new LinkedHashMap<>();
        var feeds = new java.util.HashSet<ResourceLocation>();
        for (JsonElement file : new TreeMap<>(files).values()) {
            for (var entry : file.getAsJsonObject().entrySet()) {
                JsonObject row = entry.getValue().getAsJsonObject();
                String name = entry.getKey();
                ResourceLocation crushed = id(row, "crushed");
                ResourceLocation raw = id(row, "raw");
                var f = new Flow(name, raw, crushed, id(row, "ingot"), id(row, "washed"),
                        GsonHelper.getAsInt(row, "count"), row.has("crush") ? id(row, "crush") : null,
                        id(row, "wash"), GsonHelper.getAsBoolean(row, "gas"));
                if (metals.putIfAbsent(name, f) != null || !feeds.add(crushed) || !feeds.add(raw)
                        || f.count < 1 || f.count > 9 || crushed.equals(f.washed) || f.gas && f.crush == null)
                    throw new IllegalArgumentException("Conflicting ore flow " + name);
            }
        }
        flows = List.copyOf(metals.values());
    }
}
