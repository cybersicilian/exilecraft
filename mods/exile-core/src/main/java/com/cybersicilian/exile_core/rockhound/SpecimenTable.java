package com.cybersicilian.exile_core.rockhound;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.bestiary.GemStacks;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;

/**
 * Mineral specimens (#315), from {@code data/<ns>/exile/specimens/*.json}, one row per specimen:
 * <pre>{ "exile_core:pyrite_cube": { "in": "#minecraft:base_stone_overworld", "min_y": -32, "max_y": 64,
 *     "biome": "#c:is_mountain", "chance": 0.004, "xp": 20 } }</pre>
 * {@code in} is the block tag it is found in, {@code min_y}..{@code max_y} its depth band, {@code biome} an optional
 * biome tag ({@code #c:is_mountain}) or one biome ({@code exile_wilderness:heathmoor}), {@code ring} an optional globe
 * ring ({@code hardlands}, Exile Core's {@code ExileServices.ring}), {@code chance} the roll per block broken there,
 * {@code xp} the Mining XP its first find pays, and {@code dig} the item ability the breaking tool needs (default
 * {@code pickaxe_dig}; {@code shovel_dig} for a find in soft ground, as jet in a peat face, #1806).
 *
 * <p>Gem finds (#1512, docs/gemstones.md § Finds): a row with {@code gem} (an Apotheosis gem id) finds that gem uncut,
 * at a purity rolled where it was found ({@link GemFinds}), never below {@code min_purity} (the gem's own floor in
 * Apotheosis). Its key then only names the find, for the first-find XP. A row with {@code "heart": n} is a Heartstone
 * find (Gemcutting 90): it rolls only for a holder of the perk breaking a vein's heart, an ore block with at least
 * {@code n} faces on the same ore (the vein's size sets it: 2 for emerald's small veins, 4 for coal's big ones), one
 * purity up.
 *
 * <p>A row with {@code "itself": true} is a find that is the block itself (an ore geode's crystal, #3072): its key is
 * that block, it matches only that block (within {@code in}), and breaking it pays the first-find XP without adding a
 * specimen to the drops, which are the block's own.
 */
public final class SpecimenTable extends SimpleJsonResourceReloadListener {
    public static final SpecimenTable INSTANCE = new SpecimenTable();

    public record Row(ResourceLocation result, TagKey<Block> in, int minY, int maxY, @Nullable TagKey<Biome> biome,
                      @Nullable ResourceKey<Biome> biomeKey, @Nullable String ring, double chance, double xp, ItemAbility dig,
                      @Nullable String gem, int minPurity, int heart, boolean itself) {
        public boolean fits(BlockState state, BlockPos pos, Holder<Biome> at) {
            return state.is(in) && pos.getY() >= minY && pos.getY() <= maxY && (biome == null || at.is(biome))
                    && (biomeKey == null || at.is(biomeKey))
                    && (!itself || state.is(BuiltInRegistries.BLOCK.get(result)));
        }

        /** Whether the place stands in the row's ring (always, for a row without one). */
        public boolean inRing(ServerLevel level, BlockPos pos) { return ring == null || ring.equals(ExileServices.ring(level, pos)); }

        /** The find at its plainest: the gem uncut at the row's floor purity, or the row's item; empty for one this game hasn't got. */
        public ItemStack plainFind() {
            return gem != null ? GemStacks.stack(gem, GemStacks.PURITIES.get(minPurity))
                    : BuiltInRegistries.ITEM.getOptional(result).map(ItemStack::new).orElse(ItemStack.EMPTY);
        }

        /** Whether the row is found anywhere its block is: no biome, biome tag or ring narrows it. */
        public boolean everywhere() { return biome == null && biomeKey == null && ring == null; }

        /** Whether this tool is the one the find is dug with (a pick for rock, a shovel for peat). */
        boolean dugWith(ItemStack tool) { return tool.canPerformAction(dig); }
    }

    private volatile List<Row> rows = List.of();

    private SpecimenTable() { super(new Gson(), "exile/specimens"); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<Row> out = new ArrayList<>();
        files.forEach((file, json) -> {
            for (Map.Entry<String, JsonElement> e : json.getAsJsonObject().entrySet()) {
                if (e.getKey().startsWith("_")) continue;
                try {
                    out.add(parse(ResourceLocation.parse(e.getKey()), e.getValue().getAsJsonObject()));
                } catch (RuntimeException ex) {
                    ExileCore.LOGGER.error("Bad specimen {} in {}: {}", e.getKey(), file, ex.getMessage());
                }
            }
        });
        rows = List.copyOf(out);
    }

    /**
     * One row from its JSON (the class note's fields), its key already read as {@code result}. Public so other tables
     * that place a thing by rock, depth, biome and ring (the gem critters' homes, #1514) read the same fields the same
     * way. Throws on a malformed row.
     */
    public static Row parse(ResourceLocation result, JsonObject o) {
        String biome = GsonHelper.getAsString(o, "biome", null);
        boolean biomeTag = biome != null && biome.startsWith("#");
        String gem = GsonHelper.getAsString(o, "gem", null);
        int floor = GemStacks.PURITIES.indexOf(GsonHelper.getAsString(o, "min_purity", GemStacks.PURITIES.get(0)));
        if (floor < 0) throw new IllegalArgumentException("unknown min_purity, not one of " + GemStacks.PURITIES);
        return new Row(result, TagKey.create(Registries.BLOCK, tag(GsonHelper.getAsString(o, "in"))),
                GsonHelper.getAsInt(o, "min_y", -64), GsonHelper.getAsInt(o, "max_y", 320),
                biomeTag ? TagKey.create(Registries.BIOME, tag(biome)) : null,
                biome != null && !biomeTag ? ResourceKey.create(Registries.BIOME, ResourceLocation.parse(biome)) : null,
                GsonHelper.getAsString(o, "ring", null),
                GsonHelper.getAsDouble(o, "chance", o.has("heart") ? 1 : 0),
                GsonHelper.getAsDouble(o, "xp", 0),
                ItemAbility.get(GsonHelper.getAsString(o, "dig", ItemAbilities.PICKAXE_DIG.name())),
                gem, floor, GsonHelper.getAsInt(o, "heart", 0), GsonHelper.getAsBoolean(o, "itself", false));
    }

    private static ResourceLocation tag(String s) { return ResourceLocation.parse(s.startsWith("#") ? s.substring(1) : s); }

    public static List<Row> rows() { return INSTANCE.rows; }

    public static Optional<Row> row(ResourceLocation result) {
        return INSTANCE.rows.stream().filter(r -> r.result().equals(result)).findFirst();
    }
}
