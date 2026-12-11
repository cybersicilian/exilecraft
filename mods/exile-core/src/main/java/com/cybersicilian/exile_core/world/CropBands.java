package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile.rules.CropBand;
import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.greenhouse.Greenhouses;
import com.cybersicilian.exile_core.soil.SoilTable;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.level.block.CropGrowEvent;

/**
 * Crop climate bands (#3006, from #21): a crop whose band ({@link CropBand}) the climate where it grows doesn't fit
 * keeps only a share of its growth chances. From {@code data/<ns>/exile/crop_bands/*.json}:
 * <pre>{ "outside": 0.5,
 *   "bands": { "hot-humid": { "warmth": ["warm", "hot"], "wetness": ["damp"] } },
 *   "crops": { "exile_core:mango_fruit": "hot-humid" } }</pre>
 * Later files add bands and crops and override earlier keys; a crop naming a band no file defines, or a block not in the
 * game, is skipped. An empty or missing {@code warmth} or {@code wetness} list means any.
 *
 * <p>Where the crop grows: the open air ({@link RoomClimates#outdoor}); a crop in a formed greenhouse (#2381) is
 * exempt, since holding a climate is that house's verb; a crop in another closed room (a heated glass room) reads the
 * room's climate, scanned only when the open air is out of band, as frost does ({@link FieldWater#frostHolds}).</p>
 *
 * <p>The ground under it ({@link CropBand.Ground}, #475): moist farmland, or a crop standing in water (paddy rice),
 * reads one wetness band wetter; a soil of the soil table ({@link SoilTable}) that holds water (drainage 0.5 or less,
 * clay) one wetter again, a sandy one (2 or more) one drier. Ground only ever helps. Every crop of the pack has a band,
 * generated into {@code crops.json} by {@code tools/progression/generators/nature/crop_bands.py}; a band that takes dry
 * air but not damp is drought-hardy, so {@link FieldWater} lets its crops go unwatered in a dry place
 * ({@link #droughtHardy}).</p>
 */
public final class CropBands extends SimpleJsonResourceReloadListener {
    public static final CropBands INSTANCE = new CropBands();

    private record Table(double outside, Map<String, CropBand> bands, Map<Block, CropBand> crops) {}

    private volatile Table table = new Table(CropBand.DEFAULT_OUTSIDE, Map.of(), Map.of());

    private CropBands() { super(new Gson(), "exile/crop_bands"); }

    static void init() {
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(INSTANCE));
        NeoForge.EVENT_BUS.addListener(CropBands::onPre);
    }

    /** The band of the crop {@code state}, or null when it has none (grows the same everywhere). */
    @Nullable
    public static CropBand band(BlockState state) { return INSTANCE.table.crops().get(state.getBlock()); }

    /** Whether the crop {@code state}'s band is of the dry places, so it needs no watering where the air is dry (#475). */
    public static boolean droughtHardy(BlockState state) {
        CropBand band = band(state);
        return band != null && band.droughtHardy();
    }

    /**
     * What a player looking at a crop sees (#3309): its band, growth percentage here, whether it fits, whether a formed
     * greenhouse covers it, whether the band is drought-hardy, and whether watering the ground would bring it into band.
     */
    public record Readout(CropBand band, int growthPct, boolean inBand, boolean greenhouse,
                          boolean droughtHardy, boolean waterHelps) {}

    /**
     * Full climate readout for the crop at {@code pos}, or null when {@code state} has no climate band (#3309).
     */
    @Nullable
    public static Readout readout(ServerLevel level, BlockPos pos, BlockState state) {
        Table t = INSTANCE.table;
        CropBand band = t.crops().get(state.getBlock());
        if (band == null) return null;
        boolean wet = watered(level, pos);
        double drain = drainage(level, pos);
        CropBand.Ground ground = CropBand.Ground.of(wet, drain);
        RoomClimate.Reading open = RoomClimate.read(RoomClimate.Effects.NONE, RoomClimates.outdoor(level, pos), RoomClimates.sunNow(level, pos));
        boolean gh = Greenhouses.climate(level, pos).isPresent();
        RoomClimate.Reading eff = open;
        double g;
        if (band.fits(open, ground) || gh) {
            g = 1.0;
        } else {
            RoomClimate.Reading room = RoomClimates.inRoom(level, pos);
            eff = room == null ? open : room;
            g = band.growth(eff, ground, t.outside());
        }
        boolean inBand = g >= 1.0;
        boolean waterHelps = !inBand && !wet && band.fits(eff, CropBand.Ground.of(true, drain));
        return new Readout(band, (int) Math.round(g * 100), inBand, gh, band.droughtHardy(), waterHelps);
    }

    /** Band ids (in table order) that fit {@code reading} on plain ground (#3309, Ledger climate line). */
    public static java.util.List<String> fitting(RoomClimate.Reading reading) {
        java.util.List<String> out = new java.util.ArrayList<>();
        for (CropBand band : INSTANCE.table.bands().values()) {
            if (band.fits(reading)) out.add(band.id());
        }
        return java.util.List.copyOf(out);
    }

    /**
     * The share of growth chances the crop at {@code pos} keeps: 1 with no band, in its band (on its {@link #ground}),
     * or in a formed greenhouse; else the data's {@code outside} share.
     */
    public static double growth(ServerLevel level, BlockPos pos, BlockState state) {
        Table t = INSTANCE.table;
        CropBand band = t.crops().get(state.getBlock());
        if (band == null) return 1.0;
        CropBand.Ground ground = ground(level, pos);
        RoomClimate.Reading open = RoomClimate.read(RoomClimate.Effects.NONE, RoomClimates.outdoor(level, pos), RoomClimates.sunNow(level, pos));
        if (band.fits(open, ground) || Greenhouses.climate(level, pos).isPresent()) return 1.0;
        RoomClimate.Reading room = RoomClimates.inRoom(level, pos);
        return band.growth(room == null ? open : room, ground, t.outside());
    }

    /** Whether the crop at {@code pos} stands in water or on moist farmland. */
    public static boolean watered(ServerLevel level, BlockPos pos) {
        BlockState soil = level.getBlockState(pos.below());
        return level.getFluidState(pos).is(FluidTags.WATER)
                || (soil.getBlock() instanceof FarmBlock && soil.getValue(FarmBlock.MOISTURE) > 0);
    }

    private static double drainage(ServerLevel level, BlockPos pos) {
        return SoilTable.INSTANCE.soil(level.getBlockState(pos.below())).map(SoilTable.Soil::drainage).orElse(1.0);
    }

    /** The ground under the crop at {@code pos}: watered (moist farmland, or the crop in water) and its soil's drainage. */
    public static CropBand.Ground ground(ServerLevel level, BlockPos pos) {
        return CropBand.Ground.of(watered(level, pos), drainage(level, pos));
    }

    private static void onPre(CropGrowEvent.Pre e) {
        if (!(e.getLevel() instanceof ServerLevel level) || e.getResult() == CropGrowEvent.Pre.Result.DO_NOT_GROW) return;
        if (INSTANCE.table.crops().isEmpty()) return;
        double g = growth(level, e.getPos(), e.getState());
        if (g < 1.0 && level.random.nextDouble() >= g) e.setResult(CropGrowEvent.Pre.Result.DO_NOT_GROW);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        double outside = CropBand.DEFAULT_OUTSIDE;
        Map<String, CropBand> bands = new java.util.LinkedHashMap<>();
        Map<ResourceLocation, String> named = new HashMap<>();
        for (Map.Entry<ResourceLocation, JsonElement> file : files.entrySet()) {
            try {
                JsonObject o = file.getValue().getAsJsonObject();
                outside = GsonHelper.getAsDouble(o, "outside", outside);
                for (Map.Entry<String, JsonElement> b : GsonHelper.getAsJsonObject(o, "bands", new JsonObject()).entrySet()) {
                    JsonObject spec = b.getValue().getAsJsonObject();
                    bands.put(b.getKey(), new CropBand(b.getKey(),
                            set(spec, "warmth", RoomClimate.Warmth.class, RoomClimate.Warmth::valueOf),
                            set(spec, "wetness", RoomClimate.Wetness.class, RoomClimate.Wetness::valueOf)));
                }
                for (Map.Entry<String, JsonElement> c : GsonHelper.getAsJsonObject(o, "crops", new JsonObject()).entrySet())
                    named.put(ResourceLocation.parse(c.getKey()), c.getValue().getAsString());
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad crop band file {}: {}", file.getKey(), ex.getMessage());
            }
        }
        Map<Block, CropBand> crops = new IdentityHashMap<>();
        named.forEach((id, bandId) -> {
            CropBand band = bands.get(bandId);
            if (band == null) {
                ExileCore.LOGGER.warn("Crop band {} for {} is not defined", bandId, id);
                return;
            }
            BuiltInRegistries.BLOCK.getOptional(id).ifPresent(block -> crops.put(block, band));
        });
        table = new Table(outside, java.util.Collections.unmodifiableMap(new java.util.LinkedHashMap<>(bands)), Map.copyOf(crops));
        ExileCore.LOGGER.info("Exile Core: {} crop climate bands over {} crops, x{} outside the band", bands.size(), crops.size(), outside);
    }

    private static <E extends Enum<E>> Set<E> set(JsonObject spec, String key, Class<E> kind, Function<String, E> parse) {
        Set<E> out = EnumSet.noneOf(kind);
        for (JsonElement v : GsonHelper.getAsJsonArray(spec, key, new JsonArray()))
            out.add(parse.apply(v.getAsString().toUpperCase(Locale.ROOT)));
        return out;
    }
}
