package com.cybersicilian.exile_wilderness.entity;

import com.cybersicilian.exile_core.rockhound.SpecimenTable;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

/**
 * Where each gem's crystalback lives and what it carries (#1514, docs/gemstones.md § Gem critters), from
 * {@code data/<ns>/exile/gem_critters/*.json}, one row per gem of the roster (docs/progression/gems.json):
 * <pre>{ "ruby": { "colour": "C2152B", "find": "quark:red_corundum_cluster",
 *     "in": "#minecraft:base_stone_overworld", "biome": "#c:is_badlands", "min_y": 0, "max_y": 48 } }</pre>
 * The key is the gem's roster id; {@code colour} its six hex digits, the tint of the crystal on the critter's back
 * (tools/progression/check_gems.py holds it to the roster's). The place is a rockhounding row's
 * ({@link SpecimenTable#parse}: {@code in} the block it stands on, {@code min_y}..{@code max_y}, {@code biome},
 * {@code ring}), and so is the find: {@code gem} (an Apotheosis gem, dropped uncut at {@code min_purity}) or
 * {@code find}, the rough item. A gem with neither a rough nor an Apotheosis gem yet (the new kinds, #1509) has no row.
 */
public final class GemCritterHomes extends SimpleJsonResourceReloadListener {
    public static final GemCritterHomes INSTANCE = new GemCritterHomes();

    /** A gem's critter: its roster id, crystal colour (0xRRGGBB) and home, whose find is what a hunter takes. */
    public record Home(String gem, int colour, SpecimenTable.Row place) {}

    private volatile Map<String, Home> homes = Map.of();

    private GemCritterHomes() { super(new Gson(), "exile/gem_critters"); }

    public static void register() {
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(INSTANCE));
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<String, Home> out = new LinkedHashMap<>();
        files.forEach((file, json) -> {
            for (Map.Entry<String, JsonElement> e : json.getAsJsonObject().entrySet()) {
                if (e.getKey().startsWith("_")) continue;
                try {
                    JsonObject o = e.getValue().getAsJsonObject();
                    ResourceLocation find = ResourceLocation.parse(GsonHelper.getAsString(o, "find", "apotheosis:gem"));
                    int colour = Integer.parseInt(GsonHelper.getAsString(o, "colour"), 16);
                    out.put(e.getKey(), new Home(e.getKey(), colour, SpecimenTable.parse(find, o)));
                } catch (RuntimeException ex) {
                    ExileWilderness.LOGGER.error("Bad gem critter {} in {}: {}", e.getKey(), file, ex.getMessage());
                }
            }
        });
        homes = Map.copyOf(out);
    }

    public static Map<String, Home> all() { return INSTANCE.homes; }

    public static Optional<Home> of(String gem) { return Optional.ofNullable(INSTANCE.homes.get(gem)); }

    /**
     * A gem whose home this is: the block under {@code pos}, its depth, biome and ring. A narrow home (one biome or
     * ring) wins over a gem found in any stone, so rock crystal doesn't crowd out the Badlands' ruby; among equals,
     * one at random. Empty where no gem lives.
     */
    public static Optional<Home> at(ServerLevelAccessor level, BlockPos pos, RandomSource random) {
        BlockState floor = level.getBlockState(pos.below());
        var biome = level.getBiome(pos);
        ServerLevel server = level.getLevel();
        List<Home> narrow = new ArrayList<>(), wide = new ArrayList<>();
        for (Home h : INSTANCE.homes.values()) {
            SpecimenTable.Row r = h.place();
            if (!r.fits(floor, pos.below(), biome) || !r.inRing(server, pos)) continue;
            (r.everywhere() ? wide : narrow).add(h);
        }
        List<Home> pick = narrow.isEmpty() ? wide : narrow;
        return pick.isEmpty() ? Optional.empty() : Optional.of(pick.get(random.nextInt(pick.size())));
    }

    /** Any gem at random, for a critter that came from an egg or a command somewhere no gem lives. */
    static Optional<Home> any(RandomSource random) {
        List<Home> all = List.copyOf(INSTANCE.homes.values());
        return all.isEmpty() ? Optional.empty() : Optional.of(all.get(random.nextInt(all.size())));
    }
}
