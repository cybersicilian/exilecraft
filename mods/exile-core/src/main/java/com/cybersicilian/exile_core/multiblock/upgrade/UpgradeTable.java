package com.cybersicilian.exile_core.multiblock.upgrade;

import com.cybersicilian.exile.rules.multiblock.upgrade.Upgrade;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeEffect;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeSearch;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.world.rewrite.BlockMatch;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The pack's one table of machine upgrades and machine cores (Oritech's addon and core blocks made pack-wide;
 * docs/plans/multiblock-upgrades.md), loaded from {@code data/<ns>/exile/machine_upgrades/*.json}, merged in file
 * order (a later entry for the same block wins):
 * <pre>{
 *   "upgrades": [ { "blocks": "oritech:machine_speed_addon", "kind": "speed", "act": 7,
 *                   "speed": 0.5, "efficiency": -0.25, "capacity": 0, "chambers": 0, "yield": 0, "extender": false } ],
 *   "cores":    [ { "blocks": "oritech:machine_core_1", "quality": 1 } ]
 * }</pre>
 * {@code blocks} is one id or tag ({@code "#ns:tag"}) or a list. An upgrade stands against a machine from outside; a
 * core is a frame block whose quality (Oritech's core quality; {@code "act"} instead gives the act's default, see
 * {@code UpgradeSearch.quality}) sets how far the machine's extenders reach, averaged over its cores.
 */
public final class UpgradeTable extends SimpleJsonResourceReloadListener {
    public static final UpgradeTable INSTANCE = new UpgradeTable();

    private record Entry<T>(BlockMatch blocks, T value) {}

    private volatile List<Entry<Upgrade>> upgrades = List.of();
    private volatile List<Entry<Integer>> cores = List.of();
    /** Per block, filled on first use (tags are bound only after the reload), cleared by the next reload. */
    private final Map<Block, Optional<Upgrade>> upgradeCache = new ConcurrentHashMap<>();
    private final Map<Block, OptionalInt> coreCache = new ConcurrentHashMap<>();

    private UpgradeTable() { super(new Gson(), "exile/machine_upgrades"); }

    /** The upgrade a block is, if it is one. */
    public Optional<Upgrade> upgrade(BlockState state) {
        if (state.isAir()) return Optional.empty();
        return upgradeCache.computeIfAbsent(state.getBlock(), b -> last(upgrades, state));
    }

    /** The quality of a core block, if it is one. */
    public OptionalInt coreQuality(BlockState state) {
        if (state.isAir()) return OptionalInt.empty();
        return coreCache.computeIfAbsent(state.getBlock(), b -> last(cores, state).map(OptionalInt::of).orElseGet(OptionalInt::empty));
    }

    private static <T> Optional<T> last(List<Entry<T>> entries, BlockState state) {
        for (int i = entries.size() - 1; i >= 0; i--) if (entries.get(i).blocks().test(state)) return Optional.of(entries.get(i).value());
        return Optional.empty();
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<Entry<Upgrade>> ups = new ArrayList<>();
        List<Entry<Integer>> cs = new ArrayList<>();
        new TreeMap<>(files).forEach((file, json) -> {
            try {
                JsonObject o = json.getAsJsonObject();
                if (o.has("upgrades")) for (JsonElement e : GsonHelper.getAsJsonArray(o, "upgrades")) ups.add(upgrade(e.getAsJsonObject()));
                if (o.has("cores")) for (JsonElement e : GsonHelper.getAsJsonArray(o, "cores")) {
                    JsonObject c = e.getAsJsonObject();
                    int quality = c.has("quality") ? GsonHelper.getAsInt(c, "quality") : UpgradeSearch.quality(GsonHelper.getAsInt(c, "act"));
                    cs.add(new Entry<>(BlockMatch.parse(c.get("blocks")), Math.max(1, quality)));
                }
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad machine-upgrade file {}: {}", file, ex.getMessage());
            }
        });
        upgrades = List.copyOf(ups);
        cores = List.copyOf(cs);
        upgradeCache.clear();
        coreCache.clear();
        ExileCore.LOGGER.info("Exile Core: {} machine upgrade entries, {} core entries", ups.size(), cs.size());
    }

    private static Entry<Upgrade> upgrade(JsonObject o) {
        UpgradeEffect effect = new UpgradeEffect(GsonHelper.getAsDouble(o, "speed", 0), GsonHelper.getAsDouble(o, "efficiency", 0),
                GsonHelper.getAsDouble(o, "capacity", 0), GsonHelper.getAsInt(o, "chambers", 0), GsonHelper.getAsDouble(o, "yield", 0),
                GsonHelper.getAsBoolean(o, "extender", false));
        return new Entry<>(BlockMatch.parse(o.get("blocks")), new Upgrade(GsonHelper.getAsString(o, "kind"), GsonHelper.getAsInt(o, "act"), effect));
    }
}
