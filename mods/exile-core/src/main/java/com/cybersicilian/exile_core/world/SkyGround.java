package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

/**
 * Sky crops grow only high up (docs/sky-life.md, "Where sky crops grow"). Each file under
 * {@code data/<ns>/exile/sky_ground/} names a block tag and the places it grows: a dimension and, optionally, the
 * lowest y there ({@code {"dimension": "minecraft:overworld", "min_y": 150}}). A plant in a tag grows only in one of
 * its places; elsewhere its growth is held ({@link #holds}, asked from {@code FieldWater.onPre} for every crop) and the
 * players near see the ghost of a feather, the sky it wants. Files are read in name order and the first whose tag
 * holds a plant decides. Other mods ask {@link #skyward} for their own plants (starmoss, stormbloom).
 */
public final class SkyGround extends SimpleJsonResourceReloadListener {
    public static final SkyGround INSTANCE = new SkyGround();
    /** The Welkin, or the overworld from the minor islands' height up: cloudcotton, stormbloom, starmoss. */
    public static final TagKey<Block> SKY_CROPS =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "crops/sky"));
    /** The Welkin only: sunmelon. */
    public static final TagKey<Block> WELKIN_CROPS =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "crops/welkin"));
    private static final double CUE_RANGE = 8.0;
    private static final ResourceKey<Level> WELKIN =
            ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("exile_wilderness", "welkin"));
    /** The lowest minor island's level (worldgen/structure/minor_sky_island.json, {@code level} 150 to 215). */
    private static final int MINOR_ISLAND_Y = 150;

    /** A dimension and the lowest y in it where the plant grows. */
    public record Place(ResourceKey<Level> dimension, int minY) {
        boolean holds(Level level, BlockPos pos) {
            return level.dimension().equals(dimension) && pos.getY() >= minY;
        }
    }

    private record Rule(TagKey<Block> tag, List<Place> places) {}

    private volatile List<Rule> rules = List.of(
            new Rule(WELKIN_CROPS, List.of(new Place(WELKIN, Integer.MIN_VALUE))),
            new Rule(SKY_CROPS, List.of(new Place(WELKIN, Integer.MIN_VALUE), new Place(Level.OVERWORLD, MINOR_ISLAND_Y))));
    private volatile Item shows = Items.FEATHER;

    private SkyGround() { super(new Gson(), "exile/sky_ground"); }

    /** Called once from {@code FieldWater.init}. */
    static void init() {
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(INSTANCE));
    }

    /** The places {@code plant} grows, when it is a sky crop. */
    public static Optional<List<Place>> placesFor(BlockState plant) {
        for (Rule r : INSTANCE.rules) {
            if (plant.is(r.tag)) return Optional.of(r.places);
        }
        return Optional.empty();
    }

    /** Is {@code pos} high enough for the sky crops ({@link #SKY_CROPS}' places)? Starmoss asks this to spread. */
    public static boolean skyward(Level level, BlockPos pos) {
        return placesFor(SKY_CROPS).map(ps -> inAny(ps, level, pos)).orElse(false);
    }

    /** Does the plant at {@code pos} stand in one of its places (true for a plant with none)? */
    public static boolean skywardHere(Level level, BlockPos pos, BlockState plant) {
        return placesFor(plant).map(ps -> inAny(ps, level, pos)).orElse(true);
    }

    /**
     * Holds back a sky crop out of its places. The players near see a feather, once per refusal: the sky it wants.
     */
    public static boolean holds(ServerLevel level, BlockPos crop, BlockState state) {
        if (skywardHere(level, crop, state)) return false;
        ItemStack ghost = new ItemStack(INSTANCE.shows);
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(crop.getCenter()) <= CUE_RANGE * CUE_RANGE) Cue.want(p, crop, ghost);
        }
        return true;
    }

    private static Optional<List<Place>> placesFor(TagKey<Block> tag) {
        for (Rule r : INSTANCE.rules) {
            if (r.tag.equals(tag)) return Optional.of(r.places);
        }
        return Optional.empty();
    }

    private static boolean inAny(List<Place> places, Level level, BlockPos pos) {
        for (Place p : places) {
            if (p.holds(level, pos)) return true;
        }
        return false;
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<Rule> read = new ArrayList<>();
        new TreeMap<>(files).forEach((file, json) -> {
            try {
                JsonObject o = json.getAsJsonObject();
                if (o.has("shows")) shows = BuiltInRegistries.ITEM.get(ResourceLocation.parse(GsonHelper.getAsString(o, "shows")));
                TagKey<Block> tag = TagKey.create(Registries.BLOCK, ResourceLocation.parse(GsonHelper.getAsString(o, "tag")));
                List<Place> places = new ArrayList<>();
                for (JsonElement e : GsonHelper.getAsJsonArray(o, "places")) {
                    JsonObject p = e.getAsJsonObject();
                    places.add(new Place(ResourceKey.create(Registries.DIMENSION,
                            ResourceLocation.parse(GsonHelper.getAsString(p, "dimension"))),
                            GsonHelper.getAsInt(p, "min_y", Integer.MIN_VALUE)));
                }
                read.add(new Rule(tag, List.copyOf(places)));
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad sky ground file {}: {}", file, ex.getMessage());
            }
        });
        if (!read.isEmpty()) rules = List.copyOf(read);
    }
}
