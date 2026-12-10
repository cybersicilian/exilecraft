package com.cybersicilian.exile_core.pollution;

import com.cybersicilian.exile.rules.world.AirMix.Compound;
import com.cybersicilian.exile.rules.world.AirMix.Mix;
import com.cybersicilian.exile.rules.chemistry.MakeupReadings;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.chemistry.MakeupData;
import com.cybersicilian.exile_core.fire.FuelTable;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;

/**
 * What each source's smoke is made of (#977), from the same {@code exile/pollution/*.json} files as
 * {@link PollutionTable}, in two maps of compound weights ({@code sulphur_dioxide}, {@code carbon_dioxide},
 * {@code soot}, {@code mercury}, {@code arsenic}; normalised, so only their ratio counts):
 * <pre>{ "mixes":  { "exile_core:roasting_hearth": { "carbon_dioxide": 1 }, "#minecraft:campfires": { ... } },
 *   "inputs": { "chemlib:mercury_sulfide_dust": { "mercury": 2, "sulphur_dioxide": 3 }, "#c:ores/coal": { ... } },
 *   "default_mix": { "carbon_dioxide": 0.7, "soot": 0.3 } }</pre>
 * An emitter block's smoke is its {@code mixes} row, else the default; a workshop recipe's smoke follows what it
 * works, its first ingredient's {@code inputs} row (roasting pyrite gives sulphur dioxide, cinnabar mercury), else
 * the default. A {@link Burner}'s smoke follows its fuel: the {@code inputs} rows of what it burns, blended by the heat
 * each gives, a fuel with no row counting as the block's own mix (#2640). A block or item id wins over a tag; among
 * tags the first listed wins. An item with no {@code inputs} row has its smoke read off its makeup (#3180,
 * {@link MakeupReadings#air}): sulphur as sulphur dioxide, mercury, arsenic, a fuel's carbon as the default smoke; a
 * hand row wins over that.
 * A file whose {@code "requires"} names a mod that isn't loaded is skipped whole.
 */
public final class AirMixes extends SimpleJsonResourceReloadListener {
    public static final AirMixes INSTANCE = new AirMixes();

    private volatile Map<ResourceLocation, Mix> byBlock = Map.of();
    private volatile List<Map.Entry<TagKey<Block>, Mix>> byBlockTag = List.of();
    private volatile Map<Item, Mix> byItem = Map.of();
    private volatile List<Map.Entry<TagKey<Item>, Mix>> byItemTag = List.of();
    private volatile Mix fallback = Mix.DEFAULT;

    private AirMixes() { super(new Gson(), "exile/pollution"); }

    /** The default mix: smoke from a source with no row. */
    public Mix fallback() { return fallback; }

    /** The mix of a block's smoke by its {@code mixes} row, else the default. */
    public Mix block(BlockState state) {
        Mix m = byBlock.get(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
        if (m == null) for (Map.Entry<TagKey<Block>, Mix> t : byBlockTag) if (state.is(t.getKey())) return t.getValue();
        return m != null ? m : fallback;
    }

    /**
     * The mix of a block entity's smoke: a {@link Burner}'s fuel blended by the heat each kind gives (a fuel with no
     * {@code inputs} row counts as the block's own mix), else the block's {@code mixes} row, else the default.
     */
    public Mix smoke(BlockEntity be) {
        Mix own = block(be.getBlockState());
        if (!(be instanceof Burner b)) return own;
        Map<Compound, Double> w = new EnumMap<>(Compound.class);
        double heat = 0;
        for (ItemStack s : b.burning()) {
            double e = (double) FuelTable.energy(s) * s.getCount();
            if (e <= 0) continue;
            Mix m = item(s);
            (m != null ? m : own).shares().forEach((c, v) -> w.merge(c, v * e, Double::sum));
            heat += e;
        }
        return heat > 0 ? Mix.of(w) : own;
    }

    /** The mix of smoke from working this item: its {@code inputs} row, else its makeup's smoke, else null. */
    @Nullable
    public Mix item(ItemStack stack) {
        if (stack.isEmpty()) return null;
        Mix m = byItem.get(stack.getItem());
        if (m == null) for (Map.Entry<TagKey<Item>, Mix> t : byItemTag) if (stack.is(t.getKey())) return t.getValue();
        return m != null ? m : MakeupReadings.air(MakeupData.of(stack)).orElse(null);
    }

    /** The mix of smoke from working these items: the first with an {@code inputs} row, else the default. */
    public Mix worked(List<ItemStack> items) {
        for (ItemStack s : items) {
            Mix m = item(s);
            if (m != null) return m;
        }
        return fallback;
    }

    /** Parses one {@code { "compound": weight }} object; unknown compounds are dropped. */
    static Mix parse(JsonObject o) {
        Map<Compound, Double> w = new EnumMap<>(Compound.class);
        for (Map.Entry<String, JsonElement> e : o.entrySet()) {
            Compound.byId(e.getKey()).ifPresentOrElse(c -> w.put(c, e.getValue().getAsDouble()),
                    () -> ExileCore.LOGGER.warn("Unknown air compound {}", e.getKey()));
        }
        return Mix.of(w);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<ResourceLocation, Mix> blocks = new HashMap<>();
        Map<TagKey<Block>, Mix> blockTags = new LinkedHashMap<>();
        Map<Item, Mix> items = new HashMap<>();
        Map<TagKey<Item>, Mix> itemTags = new LinkedHashMap<>();
        Mix[] def = {Mix.DEFAULT};
        files.forEach((file, json) -> {
            try {
                JsonObject root = json.getAsJsonObject();
                if (root.has("requires")) {
                    for (JsonElement mod : GsonHelper.getAsJsonArray(root, "requires")) if (!ModList.get().isLoaded(mod.getAsString())) return;
                }
                if (root.has("default_mix")) def[0] = parse(GsonHelper.getAsJsonObject(root, "default_mix"));
                if (root.has("mixes")) {
                    for (Map.Entry<String, JsonElement> e : GsonHelper.getAsJsonObject(root, "mixes").entrySet()) {
                        Mix m = parse(e.getValue().getAsJsonObject());
                        if (e.getKey().startsWith("#")) blockTags.put(TagKey.create(Registries.BLOCK, ResourceLocation.parse(e.getKey().substring(1))), m);
                        else blocks.put(ResourceLocation.parse(e.getKey()), m);
                    }
                }
                if (root.has("inputs")) {
                    for (Map.Entry<String, JsonElement> e : GsonHelper.getAsJsonObject(root, "inputs").entrySet()) {
                        Mix m = parse(e.getValue().getAsJsonObject());
                        if (e.getKey().startsWith("#")) itemTags.put(TagKey.create(Registries.ITEM, ResourceLocation.parse(e.getKey().substring(1))), m);
                        else BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(e.getKey())).ifPresent(i -> items.put(i, m));
                    }
                }
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad air mix in {}: {}", file, ex.getMessage());
            }
        });
        fallback = def[0];
        byBlock = Map.copyOf(blocks);
        byBlockTag = List.copyOf(new ArrayList<>(blockTags.entrySet()));
        byItem = Map.copyOf(items);
        byItemTag = List.copyOf(new ArrayList<>(itemTags.entrySet()));
        ExileCore.LOGGER.info("Exile Core: {} block air mixes, {} input mixes", byBlock.size() + byBlockTag.size(), byItem.size() + byItemTag.size());
    }

    /** The icon a compound is read by (ChemLib's item where there is one), for readouts. */
    public static ItemStack icon(Compound c) {
        String[] ids = switch (c) {
            case SULPHUR_DIOXIDE -> new String[]{"chemlib:sulfur_dioxide", "chemlib:sulfur", "minecraft:glowstone_dust"};
            case CARBON_DIOXIDE -> new String[]{"chemlib:carbon_dioxide", "minecraft:glass_bottle"};
            case SOOT -> new String[]{"chemlib:carbon_dust", "minecraft:charcoal"};
            case MERCURY -> new String[]{"chemlib:mercury", "minecraft:redstone"};
            case ARSENIC -> new String[]{"chemlib:arsenic_dust", "minecraft:bone_meal"};
        };
        for (String id : ids) {
            var item = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id));
            if (item.isPresent()) return new ItemStack(item.get());
        }
        return ItemStack.EMPTY;
    }
}
