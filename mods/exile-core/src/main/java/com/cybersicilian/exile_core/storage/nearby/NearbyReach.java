package com.cybersicilian.exile_core.storage.nearby;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.crafting.StationAssignments;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * How far nearby storage reaches (#219). The base is the crafting stump's {@code reach} from its station file, so
 * crafting from nearby and the inventory's nearby sheet always agree. It grows along the storage ladder, from
 * {@code data/<ns>/exile/nearby_storage/*.json}:
 * <pre>{ "ladder": { "storagedrawers:controller": 8, "#some:tag": 12 } }</pre>
 * A ladder block standing within the base reach of the player stretches the reach to its number (the largest one
 * found wins): a drawer controller in the room links the room. Steps never shrink the reach below the base.
 */
public final class NearbyReach extends SimpleJsonResourceReloadListener {
    public static final NearbyReach INSTANCE = new NearbyReach();
    /** Never scan further than this, whatever a data pack says: a box this size is already 33 blocks across. */
    static final int MAX = 16;

    record Step(ResourceLocation block, TagKey<Block> tag, int reach) {
        boolean matches(BlockState s) {
            return tag != null ? s.is(tag) : BuiltInRegistries.BLOCK.getKey(s.getBlock()).equals(block);
        }
    }

    private volatile List<Step> ladder = List.of();

    private NearbyReach() { super(new Gson(), "exile/nearby_storage"); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<Step> steps = new ArrayList<>();
        files.forEach((file, json) -> {
            try {
                JsonObject root = json.getAsJsonObject();
                if (!root.has("ladder")) return;
                for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("ladder").entrySet()) {
                    int reach = Math.min(MAX, e.getValue().getAsInt());
                    String key = e.getKey();
                    steps.add(key.startsWith("#")
                            ? new Step(null, TagKey.create(Registries.BLOCK, ResourceLocation.parse(key.substring(1))), reach)
                            : new Step(ResourceLocation.parse(key), null, reach));
                }
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad nearby storage file {}: {}", file, ex.getMessage());
            }
        });
        ladder = List.copyOf(steps);
    }

    /** The stump's reach: nearby storage's reach with no ladder block around. */
    public static int base() {
        return Math.min(MAX, StationAssignments.INSTANCE.station(StationAssignments.STUMP).reach());
    }

    /** The reach around {@code at}: the base, or the largest ladder step standing within the base reach. */
    public int at(Level level, BlockPos at) {
        int base = base(), best = base;
        List<Step> steps = ladder;
        if (steps.isEmpty()) return base;
        for (BlockPos q : BlockPos.betweenClosed(at.offset(-base, -base, -base), at.offset(base, base, base))) {
            if (!level.isLoaded(q)) continue;
            BlockState s = level.getBlockState(q);
            if (s.isAir()) continue;
            for (Step step : steps) if (step.reach() > best && step.matches(s)) best = step.reach();
        }
        return best;
    }
}
