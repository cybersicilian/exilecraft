package com.cybersicilian.exile_core.multiblock.service;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.form.BlockChoices;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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

    /** A frame-mounted coupler leaves the adjacent block clear for its mechanism.
     * Reuse the authored yard and its orientation one block beyond that clearance. */
    public static Installed atFace(ServerLevel level,BlockPos host,ResourceLocation family,BlockPos at,
                                   Direction side,String assembly) {
        var yard=plans.get(family);
        if (yard==null || !yard.assembly().equals(assembly) || !side.getAxis().isHorizontal()) return Installed.NONE;
        return yard.inspect(level,new ServiceLink(at.relative(side),host,side,family));
    }

    /** Include absent courses in the change index so adding a missing block wakes the rack. */
    public static void footprint(ServiceLink link,String assembly,java.util.function.Consumer<BlockPos> add) {
        var yard=plans.get(link.host());
        if (yard==null || !yard.assembly().equals(assembly) || !link.side().getAxis().isHorizontal()) return;
        for (var cell:yard.cells()) add.accept(cell.at(link));
        for (var course:yard.sections().courses()) for (var cell:course) add.accept(cell.at(link));
    }

    /** Loaded authored base cells of a completely built mounted yard, or no cells. */
    public static List<Cell> completeAtFace(ServerLevel level, BlockPos host, ResourceLocation family,
                                            BlockPos at, Direction side, String assembly) {
        var yard = plans.get(family);
        if (yard == null || !yard.assembly().equals(assembly) || !side.getAxis().isHorizontal()) return List.of();
        var link = new ServiceLink(at.relative(side), host, side, family);
        var built=yard.inspect(level,link);
        if (!built.built()) return List.of();
        if (built.sections()==0) return yard.cells();
        var actual=new java.util.ArrayList<>(yard.cells());
        for (int i=0;i<built.sections();i++) actual.addAll(yard.sections().courses().get(i));
        return List.copyOf(actual);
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

    // Only authored Create tank choices gain the two Create-compatible grades.
    // Copy the palette so reload inputs and other structure parsers remain untouched.
    static void expandTankPalette(JsonObject keys) {
        for (var entry : keys.entrySet()) {
            var value = entry.getValue();
            var choices = new JsonArray();
            if (value.isJsonArray()) {
                for (var choice : value.getAsJsonArray()) choices.add(choice.deepCopy());
            } else if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()) {
                choices.add(value.deepCopy());
            } else continue;
            boolean nativeTank = false, laminated = false, reinforced = false;
            for (var choice : choices) {
                if (!choice.isJsonPrimitive() || !choice.getAsJsonPrimitive().isString()) continue;
                switch (choice.getAsString()) {
                    case "create:fluid_tank" -> nativeTank = true;
                    case "exile_core:laminated_fluid_tank" -> laminated = true;
                    case "exile_core:reinforced_fluid_tank" -> reinforced = true;
                }
            }
            if (!nativeTank) continue;
            if (!laminated) choices.add("exile_core:laminated_fluid_tank");
            if (!reinforced) choices.add("exile_core:reinforced_fluid_tank");
            entry.setValue(choices);
        }
    }

    static Map<ResourceLocation, Plan> parse(Map<ResourceLocation, JsonElement> files) {
        var out = new HashMap<ResourceLocation, Plan>();
        for (var file : new TreeMap<>(files).values()) {
            for (var entry : file.getAsJsonObject().entrySet()) {
                var host = ResourceLocation.parse(entry.getKey());
                var obj = entry.getValue().getAsJsonObject().deepCopy();
                var keys = GsonHelper.getAsJsonObject(obj, "keys");
                expandTankPalette(keys);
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
