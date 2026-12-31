package com.cybersicilian.exile_core.multiblock.service;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.form.BlockChoices;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

/** Optional backing structures. The first row touches the far side of the core.
 * Coordinates face away from the host. No block replacement, tickets, or saved bonus. */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class ServiceYards extends SimpleJsonResourceReloadListener {
    private static final ServiceYards INSTANCE = new ServiceYards();
    private static volatile Map<ResourceLocation, Plan> plans = Map.of();

    private ServiceYards() { super(new Gson(), "exile/service_yards"); }
    @SubscribeEvent public static void register(AddReloadListenerEvent event) { event.addListener(INSTANCE); }

    public record Cell(int right, int up, int out, BlockChoices choices, String key) {
        ResourceLocation block() { return choices.options().getFirst(); }
        public BlockPos at(ServiceLink link) {
            return link.core().relative(link.side(), out).relative(link.side().getClockWise(), right).above(up);
        }
    }

    public record Installed(boolean built, int sections, int maximum, boolean upgraded,
                            double scaleBonus, int unitBonus, Cell next) {
        static final Installed NONE = new Installed(false, 0, 0, false, 0, 0, null);
    }

    /** Inspect the same loaded positions used by the server's tier calculation. */
    public static Installed installed(ServerLevel level, ServiceLink link) {
        var actual = ServiceLink.from(level, link.core(), link.side());
        if (!link.equals(actual)) return Installed.NONE;
        var module = link.module(level);
        var yard = module == null ? null : plan(link, module);
        return yard == null ? Installed.NONE : yard.inspect(level, link);
    }

    record Plan(String name, String assembly, List<Cell> cells, List<Cell> crest, YardSections sections) {
        Installed inspect(ServerLevel level, ServiceLink link) {
            return sections.inspect(cells, c -> {
                var at = c.at(link);
                return level.isLoaded(at) ? ServiceLink.id(level.getBlockState(at)) : null;
            });
        }

        // A traveling light along the top course indicates a complete connection.
        void signal(ServerLevel level, ServiceLink link, long phase) {
            if (missing(level, link) != null) return;
            var pos = crest.get(Math.floorMod(phase, crest.size())).at(link);
            var particle = switch (assembly) {
                case "condenser", "air_handler" -> ParticleTypes.CLOUD;
                case "pressure_vessel", "auxiliary_chamber" -> ParticleTypes.END_ROD;
                default -> ParticleTypes.ELECTRIC_SPARK;
            };
            level.sendParticles(particle, pos.getX() + .5, pos.getY() + 1.08, pos.getZ() + .5, 3, .12, .04, .12, .015);
        }

        Cell missing(ServerLevel level, ServiceLink link) {
            for (Cell cell : cells) {
                var pos = cell.at(link);
                if (!level.isLoaded(pos) || !cell.choices().accepts(ServiceLink.id(level.getBlockState(pos)))) return cell;
            }
            return null;
        }
    }

    /** Guide data only. A host without a loaded definition has no plan. */
    static Plan definition(ResourceLocation host) {
        return plans.get(host);
    }

    static Plan plan(ServiceLink link, ServiceBook.Module module) {
        var yard = plans.get(link.host());
        return yard != null && yard.assembly.equals(module.name()) ? yard : null;
    }

    static Map<ResourceLocation, Plan> parse(Map<ResourceLocation, JsonElement> files) {
        var out = new HashMap<ResourceLocation, Plan>();
        for (var file : new TreeMap<>(files).values()) {
            for (var entry : file.getAsJsonObject().entrySet()) {
                var host = ResourceLocation.parse(entry.getKey());
                var obj = entry.getValue().getAsJsonObject();
                var keys = GsonHelper.getAsJsonObject(obj, "keys");
                var cells = new ArrayList<Cell>();
                int width = 0, depth = 0, y = 0;
                for (var layer : GsonHelper.getAsJsonArray(obj, "layers")) {
                    int z = 0;
                    for (var row : layer.getAsJsonArray()) {
                        var text = row.getAsString();
                        if (width == 0) width = text.length();
                        z++;
                        if (width != text.length() || width % 2 == 0 || width > 49 || z > 49)
                            throw new IllegalArgumentException("Invalid yard row for " + host);
                        for (int x = 0; x < width; x++) {
                            if (text.charAt(x) == ' ') continue;
                            var block = BlockChoices.parse(keys.get(text.substring(x, x + 1)));
                            cells.add(new Cell(x - width / 2, y, z, block, text.substring(x, x + 1)));
                        }
                    }
                    if (depth == 0) depth = z;
                    if (z == 0 || z != depth || ++y > 48) throw new IllegalArgumentException("Invalid yard layer " + host);
                }
                if (cells.isEmpty() || cells.size() > 2048 || cells.stream().noneMatch(c -> c.out == 1 && c.right == 0 && c.up == 0))
                    throw new IllegalArgumentException("Invalid yard anchor or size " + host);
                // Probe the anchor before any distant cell. Most installations have only a core.
                cells.sort(java.util.Comparator.comparingInt(c -> c.out + Math.abs(c.right) + c.up));
                int top = cells.stream().mapToInt(Cell::up).max().orElseThrow();
                var crest = cells.stream().filter(c -> c.up == top)
                        .sorted(java.util.Comparator.comparingInt(Cell::out).thenComparingInt(Cell::right)).toList();
                var plan = new Plan(GsonHelper.getAsString(obj, "name"), GsonHelper.getAsString(obj, "assembly"),
                        List.copyOf(cells), crest, YardSections.parse(obj, cells, depth, GsonHelper.getAsString(obj, "assembly")));
                if (out.putIfAbsent(host, plan) != null) throw new IllegalArgumentException("Duplicate yard " + host);
            }
        }
        return Map.copyOf(out);
    }

    @Override protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        try { plans = parse(files); }
        catch (RuntimeException e) { ExileCore.LOGGER.error("Keeping previous service yards after invalid data", e); }
    }
}
