package com.cybersicilian.exile_core.defense;

import com.cybersicilian.exile_core.multiblock.form.SiteFrames;

import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern.Cell;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.MultiblockDefinition;
import com.cybersicilian.exile_core.multiblock.SavedMaterials;
import com.cybersicilian.exile_core.multiblock.MultiblockService;
import com.cybersicilian.exile_core.multiblock.service.BatchFuel;
import java.util.*;
import net.minecraft.core.BlockPos;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import com.cybersicilian.exile.rules.multiblock.BlockInfo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.level.block.state.BlockState;

/** Live structures: compile the same rotated cells as the Ledger once, then inspect
 * only commissioned sites. Never read a partial footprint as battle damage. */
@EventBusSubscriber(modid = ExileCore.MODID)
public record FortPlan(MultiblockDefinition definition, Job job, int range, int interval, Motion motion,
                       BatchFuel fuel, Map<Character, Socket> sockets, List<Map<String, BlockPos>> surfaces,
                       List<List<Cell>> rotations, List<com.cybersicilian.exile.rules.multiblock.MultiblockPattern.Bounds> bounds) {
    enum Job { VOLLEY, SALVO, GATE, WATCH, SEISMIC, BOLT, CANNON, FROST, GRAVE, STORM, FLAK, SHIELD, COMMAND }
    public enum Motion { BOW, SLIDE, WINCH, SCOPE, NEEDLE, TORSION, LIFT, CRYSTAL, BELL, COIL, RADAR, HALO, DISH }
    enum Effect { LENS, CAPACITOR, FOUNDATION, RUNE, COOLING, LINK, BARREL, MAGAZINE }
    record Socket(Effect effect, ResourceLocation block, List<BlockMatcher> equivalents) {}
    private static volatile Map<ResourceLocation, FortPlan> plans = Map.of();

    @SubscribeEvent public static void start(ServerStartedEvent event) { reload(); }
    @SubscribeEvent public static void sync(OnDatapackSyncEvent event) {
        if (event.getPlayer()==null) reload();
    }

    private static void reload() {
        var table=MultiblockTable.INSTANCE;
        var definitions=table.ids().stream().sorted().map(id -> table.get(id).orElseThrow()).toList();
        var result = new LinkedHashMap<ResourceLocation, FortPlan>();
        for (var def : definitions) {
            if (!def.properties().has("fortification")) continue;
            try { result.put(def.id(), parse(def)); }
            catch (RuntimeException error) { ExileCore.LOGGER.error("Invalid fortification {}", def.id(), error); }
        }
        plans = Collections.unmodifiableMap(result);
    }

    static Collection<FortPlan> all() { return plans.values(); }
    static FortPlan get(ResourceLocation id) { return id == null ? null : plans.get(id); }

    static FortPlan parse(MultiblockDefinition def) {
        var config = def.section("fortification");
        var job = Job.valueOf(GsonHelper.getAsString(config,"job").toUpperCase(Locale.ROOT));
        var motion = Motion.valueOf(GsonHelper.getAsString(config,"motion").toUpperCase(Locale.ROOT));
        int range = GsonHelper.getAsInt(config,"range"), interval = GsonHelper.getAsInt(config,"interval");
        if (range < 1 || range > 96 || interval < 4 || interval > 1200 || def.reach() > 48)
            throw new IllegalArgumentException("Invalid reach, scan radius or interval");
        var sockets = new HashMap<Character, Socket>();
        var pattern = def.pattern();
        for (var entry : GsonHelper.getAsJsonObject(config,"upgrades").entrySet()) {
            var detail = entry.getValue().getAsJsonObject();
            var type = Effect.valueOf(GsonHelper.getAsString(detail,"effect").toUpperCase(Locale.ROOT));
            var id = ResourceLocation.parse(GsonHelper.getAsString(detail,"block"));
            char key = entry.getKey().charAt(0);
            var options = new ArrayList<BlockMatcher>();
            options.add(BlockMatcher.parse(id.toString()));
            if (detail.has("also")) for (var value : GsonHelper.getAsJsonArray(detail,"also"))
                options.add(BlockMatcher.parse(value.getAsString()));
            var allowed = pattern.keys().get(key);
            if (entry.getKey().length()!=1 || pattern.cellsOf(key,0).size()!=1 || allowed==null ||
                    !allowed.containsAll(options) || options.contains(allowed.getFirst()) ||
                    options.contains(BlockMatcher.ANY) || options.contains(BlockMatcher.AIR))
                throw new IllegalArgumentException("Invalid socket " + key);
            sockets.put(key, new Socket(type,id,List.copyOf(options)));
        }
        var rotations = new ArrayList<List<Cell>>();
        for (int r=0;r<4;r++) rotations.add(List.copyOf(pattern.cells(r)));
        if (!pattern.keys().containsKey(pattern.controller()) || pattern.cellsOf('!',0).size()!=1
                || pattern.cellsOf('M',0).size()!=1 || !pattern.cellsOf('M',0).getFirst().equals(new Cell(0,-1,0,'M')))
            throw new IllegalArgumentException("Need one drive and one magazine below the controller");
        var fuel = BatchFuel.read(config);
        boolean powered = switch (job) {
            case FROST, GRAVE, STORM, SHIELD, COMMAND -> true;
            default -> false;
        };
        if (powered != (fuel != null)) throw new IllegalArgumentException("Check the fuel for " + job);
        // Pattern cells keep their drawing order through rotation. Bind sources once per reload.
        var surfaces = new ArrayList<Map<String,BlockPos>>();
        var sources = GsonHelper.getAsJsonObject(config,"surfaces");
        for (var rotation : rotations) {
            var offsets = new HashMap<String,BlockPos>();
            for (var entry : sources.entrySet()) {
                var xyz=entry.getValue().getAsJsonArray();
                if (xyz.size()!=3) throw new IllegalArgumentException("Expected a surface offset triple");
                int index=-1;
                for (var c : rotations.getFirst()) {
                    index++;
                    if (c.dx()==xyz.get(0).getAsInt() && c.dy()==xyz.get(1).getAsInt() && c.dz()==xyz.get(2).getAsInt()) {
                        var source=rotation.get(index);
                        offsets.put(entry.getKey(),new BlockPos(source.dx(),source.dy(),source.dz()));
                        break;
                    }
                }
                if (!offsets.containsKey(entry.getKey()))
                    throw new IllegalArgumentException("Missing surface source " + entry.getKey());
            }
            surfaces.add(Map.copyOf(offsets));
        }
        return new FortPlan(def,job,range,interval,motion,fuel,Map.copyOf(sockets),List.copyOf(surfaces),List.copyOf(rotations),
                java.util.stream.IntStream.range(0,4).mapToObj(pattern::bounds).toList());
    }

    boolean accepts(BlockState controller) {
        var p = definition.pattern();
        return BlockMatcher.anyMatches(p.keys().get(p.controller()), MultiblockService.info(controller));
    }

    record Survey(int missing, int total, Set<Character> broken, Set<Effect> effects, BlockPos firstFault) {
        boolean has(Effect type) { return effects.contains(type); }
        boolean works() {
            return !broken.contains('!') && !broken.contains('M') && !broken.contains('U')
                    && missing * (has(Effect.FOUNDATION) ? 3 : 5) <= total;
        }
        int range(int base) {
            return broken.contains('O') ? Math.max(4,base/2) : has(Effect.LENS) ? base+8 : base;
        }
        int interval(int base) {
            if (broken.contains('K')) base *= 2;
            if (has(Effect.CAPACITOR)) base = base*4/5;
            if (has(Effect.COOLING)) base = base*3/4;
            return Math.max(4,base);
        }
    }

    Survey scan(ServerLevel level, BlockPos at, int turn) {
        return scan(level, at, turn, null);
    }

    Survey scan(ServerLevel level, BlockPos at, int turn, FrameRepairs repairs) {
        return scan(level,at,turn,repairs,false);
    }

    Survey scan(ServerLevel level,BlockPos at,int turn,FrameRepairs repairs,boolean framed) {
        return scan(level,at,turn,repairs,framed,null,()->{});
    }

    MultiblockDefinition construction(boolean framed) {
        return framed ? SiteFrames.variant(definition.id()) : definition;
    }

    Survey scan(ServerLevel level,BlockPos at,int turn,FrameRepairs repairs,boolean framed,
                SavedMaterials installed, Runnable changed) {
        var layout=construction(framed);
        if (layout==null) return null;
        var bounds = bounds().get(turn);
        if (!level.hasChunksAt(at.offset(bounds.minX(),0,bounds.minZ()),at.offset(bounds.maxX(),0,bounds.maxZ()))) return null;
        if (framed && !SiteFrames.fits(level,at,definition.id(),turn)) return null;
        if (!framed && installed != null && installed.active() && installed.survey(level, at, definition, turn,
                cell -> MultiblockService.info(repairs.effective(cell,
                        level.getBlockState(at.offset(cell.dx(),cell.dy(),cell.dz())))))) changed.run();
        var seen = new IdentityHashMap<BlockState,BlockInfo>();
        var keys = layout.pattern().keys();
        return inspect(turn, keys, c -> {
            var state = level.getBlockState(at.offset(c.dx(), c.dy(), c.dz()));
            var effective = repairs == null ? state : repairs.effective(c, state);
            var info = seen.computeIfAbsent(effective, MultiblockService::info);
            if (repairs != null && !state.isAir() && BlockMatcher.anyMatches(keys.get(c.key()), info))
                repairs.observe(c, state.getBlock());
            return info;
        }, framed ? null : installed);
    }

    Survey inspect(int turn, java.util.function.Function<Cell,BlockInfo> read) {
        return inspect(turn,definition.pattern().keys(),read,null);
    }

    private Survey inspect(int turn,Map<Character,List<BlockMatcher>> keys,java.util.function.Function<Cell,BlockInfo> read,SavedMaterials installed) {
        int missing=0;
        BlockPos fault=null;
        var broken = new HashSet<Character>();
        var effects = EnumSet.noneOf(Effect.class);
        var cells = rotations.get(turn);
        for (Cell c : cells) {
            var info = read.apply(c);
            if (!BlockMatcher.anyMatches(keys.get(c.key()),info)
                    && (installed == null || !installed.allows(c, info))) {
                missing++;
                broken.add(c.key());
                if (fault==null) fault=new BlockPos(c.dx(),c.dy(),c.dz());
            } else {
                var socket=sockets.get(c.key());
                if (socket!=null && BlockMatcher.anyMatches(socket.equivalents(),info)) effects.add(socket.effect());
            }
        }
        return new Survey(missing,cells.size(),Set.copyOf(broken),Set.copyOf(effects),fault);
    }
}
