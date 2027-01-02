package com.cybersicilian.exile_core.multiblock.service;

import com.cybersicilian.exile.rules.multiblock.upgrade.Upgrade;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeEffect;
import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

/** One profile per family or controller block. Optional mods need not exist at reload. */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class ServiceBook extends SimpleJsonResourceReloadListener {
    private static final ServiceBook INSTANCE = new ServiceBook();
    private ServiceBook() { super(new Gson(), "exile/machine_services"); }
    @SubscribeEvent public static void register(AddReloadListenerEvent e) { e.addListener(INSTANCE); }

    /** The two-argument constructor is the data-pack boundary. Only a resolved yard
     * may carry extra cadence or the last fraction of a temporary speed/efficiency lease. */
    record Tier(double scale, int units, int surplus, double remainder) {
        Tier(double scale, int units) { this(scale, units, 0, 0); }
        int totalUnits() { return units + surplus; }
        double totalScale() { return scale + remainder; }
        static final Tier BASE = new Tier(1, 1);
        Tier {
            if (!(scale >= 1 && scale <= 4) || units < 1 || units > 4
                    || surplus < 0 || surplus > 4 || surplus > 0 && units != 4
                    || !(remainder >= 0 && remainder <= .25) || remainder > 0 && scale != 4)
                throw new IllegalArgumentException("Invalid service tier");
        }
    }
    record Module(String name, Upgrade upgrade, Set<ResourceLocation> hosts) {
        Upgrade at(Tier tier) {
            if (tier.equals(Tier.BASE)) return upgrade;
            var e = upgrade.effect();
            double k = tier.scale();
            double leased = tier.totalScale();
            // Extra installed chambers shorten a pass. Neither a user-selected lane
            // limit nor insufficient power can turn an idle job into speed.
            double cadence = e.chambers() == 0 ? 0 : tier.surplus() * .10;
            return new Upgrade(upgrade.kind(), upgrade.act(), new UpgradeEffect(
                    e.speed()*leased + cadence, e.efficiency()*leased, e.capacity()*k, e.chambers()*tier.units(),
                    Math.min(1, e.yield()*k), false));
        }
    }
    record Table(Set<ResourceLocation> hosts, Map<ResourceLocation,Module> caps, Set<ResourceLocation> bridges,
                 Map<ResourceLocation,Tier> tiers) {
        Tier tier(ResourceLocation core) { return tiers.getOrDefault(core, Tier.BASE); }
        Module match(ResourceLocation host, ResourceLocation cap) {
            var m = caps.get(cap);
            return m != null && m.hosts.contains(host) ? m : null;
        }
    }
    private static volatile Table table = new Table(Set.of(), Map.of(), Set.of(), Map.of());
    static Table current() { return table; }

    /** Re-read the active host allowlist on use, including after datapack reload. */
    public static Upgrade forFrame(ResourceLocation host, ResourceLocation cap) {
        var module = table.match(host,cap);
        return module == null ? null : module.upgrade();
    }

    static Table parse(Map<ResourceLocation,JsonElement> files) {
        var hosts = new HashSet<ResourceLocation>();
        var caps = new HashMap<ResourceLocation,Module>();
        var bridges = new HashSet<ResourceLocation>();
        var tiers = new HashMap<ResourceLocation,Tier>();
        for (var file : new TreeMap<>(files).entrySet()) {
            var root = file.getValue().getAsJsonObject();
            if (root.has("tiers")) for (var entry : root.getAsJsonObject("tiers").entrySet()) {
                var id = ResourceLocation.parse(entry.getKey());
                var json = entry.getValue().getAsJsonObject();
                var tier = new Tier(GsonHelper.getAsDouble(json, "scale"), json.get("units").getAsBigDecimal().intValueExact());
                if (tiers.putIfAbsent(id, tier) != null) throw new IllegalArgumentException("Duplicate tier " + id);
            }
            if (root.has("bridges")) for (var b : root.getAsJsonArray("bridges")) bridges.add(ResourceLocation.parse(b.getAsString()));
            var groups = new HashMap<String,Set<ResourceLocation>>();
            for (var group : root.getAsJsonObject("groups").entrySet()) {
                var ids = new HashSet<ResourceLocation>();
                for (var entry : group.getValue().getAsJsonArray()) ids.add(ResourceLocation.parse(entry.getAsString()));
                if (ids.isEmpty()) throw new IllegalArgumentException("Empty host group " + group.getKey());
                groups.put(group.getKey(), ids);
                hosts.addAll(ids);
            }
            for (var entry : root.getAsJsonObject("assemblies").entrySet()) {
                var json = entry.getValue().getAsJsonObject();
                var targets = new HashSet<ResourceLocation>();
                for (var group : json.getAsJsonArray("groups")) {
                    var ids = groups.get(group.getAsString());
                    if (ids == null) throw new IllegalArgumentException("Unknown host group " + group);
                    targets.addAll(ids);
                }
                var kind = GsonHelper.getAsString(json, "kind");
                double v = GsonHelper.getAsDouble(json, "value");
                if (targets.isEmpty() || !(v > 0 && v <= 1)) throw new IllegalArgumentException("Invalid " + entry.getKey());
                var effect = switch (kind) {
                    case "speed" -> new UpgradeEffect(v, 0, 0, 0, 0, false);
                    case "efficiency" -> new UpgradeEffect(0, v, 0, 0, 0, false);
                    case "capacity" -> new UpgradeEffect(0, 0, v, 0, 0, false);
                    case "processing" -> {
                        if (v != 1) throw new IllegalArgumentException("A chamber adds one job");
                        yield new UpgradeEffect(0, 0, 0, 1, 0, false);
                    }
                    case "yield" -> new UpgradeEffect(0, 0, 0, 0, v, false);
                    default -> throw new IllegalArgumentException("Unknown effect " + kind);
                };
                var cap = ResourceLocation.parse(GsonHelper.getAsString(json, "cap"));
                var module = new Module(entry.getKey(), new Upgrade(kind, 0, effect), Set.copyOf(targets));
                if (caps.putIfAbsent(cap, module) != null) throw new IllegalArgumentException("Duplicate cap " + cap);
            }
        }
        if (bridges.stream().anyMatch(caps::containsKey)) throw new IllegalArgumentException("A bridge cannot also be a cap");
        return new Table(Set.copyOf(hosts), Map.copyOf(caps), Set.copyOf(bridges), Map.copyOf(tiers));
    }

    @Override protected void apply(Map<ResourceLocation,JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        try { table = parse(files); }
        catch (RuntimeException e) { ExileCore.LOGGER.error("Keeping previous machine services after invalid data", e); }
    }
}
