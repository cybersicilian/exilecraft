package com.cybersicilian.exile_core.rockhound;

import com.cybersicilian.exile_core.ExileCore;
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
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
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
 * biome tag, {@code chance} the roll per block broken there, {@code xp} the Mining XP its first find pays, and
 * {@code dig} the item ability the breaking tool needs (default {@code pickaxe_dig}; {@code shovel_dig} for a find in
 * soft ground, as jet in a peat face, #1806).
 */
public final class SpecimenTable extends SimpleJsonResourceReloadListener {
    public static final SpecimenTable INSTANCE = new SpecimenTable();

    public record Row(ResourceLocation result, TagKey<Block> in, int minY, int maxY, @Nullable TagKey<Biome> biome,
                      double chance, double xp, ItemAbility dig) {
        boolean fits(BlockState state, BlockPos pos, Holder<Biome> at) {
            return state.is(in) && pos.getY() >= minY && pos.getY() <= maxY && (biome == null || at.is(biome));
        }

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
                    JsonObject o = e.getValue().getAsJsonObject();
                    String biome = GsonHelper.getAsString(o, "biome", null);
                    out.add(new Row(ResourceLocation.parse(e.getKey()), TagKey.create(Registries.BLOCK, tag(GsonHelper.getAsString(o, "in"))),
                            GsonHelper.getAsInt(o, "min_y", -64), GsonHelper.getAsInt(o, "max_y", 320),
                            biome == null ? null : TagKey.create(Registries.BIOME, tag(biome)),
                            GsonHelper.getAsDouble(o, "chance", 0), GsonHelper.getAsDouble(o, "xp", 0),
                            ItemAbility.get(GsonHelper.getAsString(o, "dig", ItemAbilities.PICKAXE_DIG.name()))));
                } catch (RuntimeException ex) {
                    ExileCore.LOGGER.error("Bad specimen {} in {}: {}", e.getKey(), file, ex.getMessage());
                }
            }
        });
        rows = List.copyOf(out);
    }

    private static ResourceLocation tag(String s) { return ResourceLocation.parse(s.startsWith("#") ? s.substring(1) : s); }

    public static List<Row> rows() { return INSTANCE.rows; }

    public static Optional<Row> row(ResourceLocation result) {
        return INSTANCE.rows.stream().filter(r -> r.result().equals(result)).findFirst();
    }
}
