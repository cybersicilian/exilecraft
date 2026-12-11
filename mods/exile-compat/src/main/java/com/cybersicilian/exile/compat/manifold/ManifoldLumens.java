package com.cybersicilian.exile.compat.manifold;

import com.cybersicilian.exile.rules.belt.Lumen;
import com.cybersicilian.exile_core.power.lumen.LumenCargo;
import com.cybersicilian.exile_core.power.lumen.LumenLensBlockEntity;
import com.cybersicilian.exile_core.power.lumen.LumenPath;
import io.github.stainlessstasis.manifold.adapter.ForeignLines;
import io.github.stainlessstasis.manifold.factory.LineBelts;
import io.github.stainlessstasis.manifold.rules.FactoryBelt;
import io.github.stainlessstasis.manifold.rules.FactoryLine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * The Lumen in Manifold's lines, unattended (#3178, #3366, #2419, docs/plans/belt-power.md § The factory engine): a
 * Lumen Lens goes with a handed line as the engine's {@code lens} drive, a belt with no body, beside {@link ManifoldBelts}'
 * Create belts.
 *
 * <p>As its chunk unloads a lens is {@link #freeze frozen}: its cells' length, its mirror turns ({@code hops}), which way
 * it runs, the emitter its beam last came from, and what it carries as one lane per good: items by the stack, fluids and
 * gases by the mB. It goes with a line when, for every lane, the store at its sides and the store at its far end are the
 * line's (a fluid's are containers' tanks, Manifold's {@code tank:} stores), nothing it carries has components,
 * and the line has an energy store at its emitter, which pays the lens's {@link Lumen#BEAM_FE_PER_TICK} unattended. When
 * that store runs dry the engine loses the cargo after the flicker, the same rule as loaded. Creatures ride only while
 * loaded, so none goes.
 *
 * <p>A handed lens holds still if its chunk loads on its own ({@link LumenLensBlockEntity#holdWith}), and a tank a fluid
 * lane names is the keeper's while the line is away: adapted lines leave it be ({@link ForeignLines#holdTanks}). At
 * take-back the engine's cargo is put back on the lens. All of it is kept with the world ({@link Data}).
 */
final class ManifoldLumens {
    /** One good a frozen lens carries: an item or (fluid) a fluid or gas, in the engine's terms (tail first). */
    record Lane(boolean fluid, ResourceLocation good, List<FactoryBelt.Parcel> carried) {}

    /** A lens as its chunk left it; {@code mixed} when it carries something with components (it stays as it stood). */
    record Frozen(GlobalPos lens, Direction facing, int length, int hops, boolean reversed, @Nullable BlockPos end,
                  @Nullable BlockPos from, List<Lane> lanes, boolean mixed, long dark) {}

    private static final String PREFIX = "lumen:";
    /** The engine's gap between two stacks on a lumen ({@code Drive::spacing}: a belt's block at the lumen's sprint). */
    static final double GAP = Lumen.SPEED_PER_TICK / (256.0 / 480.0);
    private static boolean installed;

    private ManifoldLumens() {}

    /** The chunk listeners that freeze lenses, and the holds; once, from {@link ManifoldBelts#install}. */
    static void install() {
        if (installed) return;
        installed = true;
        LumenLensBlockEntity.holdWith(be -> {
            Data d = data();
            return d != null && be.getLevel() != null && d.handed.containsKey(GlobalPos.of(be.getLevel().dimension(), be.getBlockPos()));
        });
        ForeignLines.holdTanks(p -> {
            Data d = data();
            return d != null && d.tanks.containsKey(p);
        });
        NeoForge.EVENT_BUS.addListener((ChunkEvent.Unload e) -> {
            if (e.getChunk() instanceof LevelChunk c && c.getLevel() instanceof ServerLevel) {
                for (BlockEntity be : c.getBlockEntities().values()) if (be instanceof LumenLensBlockEntity lens) freeze(lens);
            }
        });
        NeoForge.EVENT_BUS.addListener((ChunkEvent.Load e) -> { // live again: its frozen state is stale
            if (!(e.getChunk() instanceof LevelChunk c) || !(c.getLevel() instanceof ServerLevel level)) return;
            Data d = data();
            if (d == null) return;
            for (BlockEntity be : c.getBlockEntities().values()) {
                if (!(be instanceof LumenLensBlockEntity) || d.handed.containsKey(GlobalPos.of(level.dimension(), be.getBlockPos()))) continue;
                if (d.frozen.remove(GlobalPos.of(level.dimension(), be.getBlockPos())) != null) d.setDirty();
            }
        });
    }

    static @Nullable Data data() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        return server == null || server.overworld() == null ? null : Data.get(server);
    }

    /** Keeps a lens's state as it stands (its chunk is unloading; a GameTest may call it directly). */
    static void freeze(LumenLensBlockEntity lens) {
        Level level = lens.getLevel();
        Data d = data();
        if (level == null || d == null) return;
        GlobalPos at = GlobalPos.of(level.dimension(), lens.getBlockPos());
        if (d.handed.containsKey(at)) return; // its cargo is with the engine: the world's copy is stale
        LumenPath path = lens.path();
        long now = level.getGameTime();
        if (path.isEmpty() || lens.phase() == Lumen.Phase.OUT) { // dark: nothing to run unattended
            if (d.frozen.remove(at) != null) d.setDirty();
            return;
        }
        int length = path.cells().size();
        boolean reversed = lens.reversed();
        boolean mixed = false;
        Map<String, List<FactoryBelt.Parcel>> byGood = new LinkedHashMap<>(); // "i|id" or "f|id"
        for (LumenCargo c : lens.cargo()) {
            boolean fluid = !c.isItem();
            ResourceLocation good = fluid ? BuiltInRegistries.FLUID.getKey(c.fluid().getFluid()) : BuiltInRegistries.ITEM.getKey(c.item().getItem());
            mixed |= fluid ? !c.fluid().getComponentsPatch().isEmpty() : !c.item().getComponentsPatch().isEmpty();
            double fromLens = c.at(now, length, reversed);
            int count = fluid ? c.fluid().getAmount() : c.item().getCount();
            byGood.computeIfAbsent((fluid ? "f|" : "i|") + good, k -> new ArrayList<>())
                    .add(new FactoryBelt.Parcel(count, reversed ? length - fromLens : fromLens));
        }
        List<Lane> lanes = new ArrayList<>();
        byGood.forEach((key, carried) -> lanes.add(new Lane(key.startsWith("f|"), ResourceLocation.parse(key.substring(2)),
                ManifoldBelts.spaced(carried, length, GAP))));
        long dark = lens.phase() == Lumen.Phase.FLICKER ? Math.max(0, now - lens.lastLit()) : 0;
        d.frozen.put(at, new Frozen(at, lens.facing(), length, path.turns(), reversed, path.end(), lens.beamFrom(), lanes, mixed, dark));
        d.setDirty();
    }

    /** A lane's two stores (at the lens's sides, at its far end) and, for a fluid, the places of their tanks. */
    private record Ends(int atLens, int atEnd, @Nullable GlobalPos lensTank, @Nullable GlobalPos endTank) {}

    /** Adds the frozen lenses whose lanes all run between {@code dim}'s line's stores to {@code line}. */
    static void measure(String lineId, ResourceKey<Level> dim, FactoryLine line, LineBelts.Stores stores, Predicate<GlobalPos> loaded) {
        Data d = data();
        if (d == null) return;
        for (Frozen f : d.frozen.values()) {
            if (!f.lens().dimension().equals(dim) || loaded.test(f.lens()) || f.mixed() || f.end() == null || f.from() == null
                    || d.handed.containsKey(f.lens())) continue;
            GlobalPos end = GlobalPos.of(dim, f.end());
            List<GlobalPos> sides = sides(f);
            List<Lane> lanes = f.lanes();
            if (lanes.isEmpty()) { // an empty lens runs the item good of the store it is fed from
                ResourceLocation good = f.reversed() ? stores.good(end) : first(sides, stores::good);
                if (good == null) continue;
                lanes = List.of(new Lane(false, good, List.of()));
            }
            Integer power = stores.energy(GlobalPos.of(dim, f.from()));
            if (power == null) continue; // no store of the line pays its beam: it stays as it stood
            FactoryBelt belt = new FactoryBelt(id(f.lens()), f.length(), null,
                    FactoryBelt.Drive.lens(power, Lumen.BEAM_FE_PER_TICK, f.hops(), f.reversed()));
            belt.dark = f.dark();
            List<GlobalPos> tanks = new ArrayList<>();
            boolean whole = true;
            for (Lane lane : lanes) {
                Ends ends = ends(lane, f.reversed(), sides, end, stores);
                if (ends == null || ends.atLens() == ends.atEnd()) {
                    whole = false;
                    break;
                }
                int stack = lane.fluid() ? Lumen.PARCEL_MB : maxStack(lane.good());
                if (stack <= 0) {
                    whole = false;
                    break;
                }
                // the lane runs from the store at the lens's sides to the one at its far end; the engine turns it when reversed
                FactoryBelt.Lane out = new FactoryBelt.Lane(ends.atLens(), ends.atEnd(), stack);
                out.carried.addAll(lane.carried());
                belt.lanes.add(out);
                if (ends.lensTank() != null) tanks.add(ends.lensTank());
                if (ends.endTank() != null) tanks.add(ends.endTank());
            }
            if (!whole) continue; // a good with no store of the line at one end: the lens stays as it stood
            line.belts.add(belt);
            d.handed.put(f.lens(), lineId);
            for (GlobalPos t : tanks) d.tanks.put(t, lineId);
            d.setDirty();
        }
    }

    /** A lane's stores on the line, or null when either end has none. */
    private static @Nullable Ends ends(Lane lane, boolean reversed, List<GlobalPos> sides, GlobalPos end, LineBelts.Stores stores) {
        ResourceLocation g = lane.good();
        if (!lane.fluid()) {
            if (!BuiltInRegistries.ITEM.containsKey(g)) return null;
            Integer atLens = reversed ? first(sides, p -> stores.to(p, g)) : first(sides, p -> stores.from(p, g));
            Integer atEnd = reversed ? stores.from(end, g) : stores.to(end, g);
            return atLens == null || atEnd == null ? null : new Ends(atLens, atEnd, null, null);
        }
        Function<GlobalPos, Integer> lensSide = reversed ? p -> stores.toFluid(p, g) : p -> stores.fromFluid(p, g);
        GlobalPos lensTank = firstPlace(sides, lensSide);
        Integer atEnd = reversed ? stores.fromFluid(end, g) : stores.toFluid(end, g);
        if (lensTank == null || atEnd == null) return null;
        return new Ends(lensSide.apply(lensTank), atEnd, lensTank, end);
    }

    private static int maxStack(ResourceLocation item) {
        return BuiltInRegistries.ITEM.containsKey(item) ? new ItemStack(BuiltInRegistries.ITEM.get(item)).getMaxStackSize() : 0;
    }

    static void release(String lineId) {
        Data d = data();
        if (d == null) return;
        boolean changed = d.handed.values().removeIf(lineId::equals);
        changed |= d.tanks.values().removeIf(lineId::equals);
        if (changed) d.setDirty();
    }

    /** Every lens known, loaded or not, as the stores at its sides joined to the one at its far end. */
    static List<LineBelts.Link> links() {
        Data d = data();
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (d == null || server == null) return List.of();
        List<LineBelts.Link> out = new ArrayList<>();
        for (Iterator<Map.Entry<GlobalPos, Frozen>> it = d.frozen.entrySet().iterator(); it.hasNext(); ) {
            Frozen f = it.next().getValue();
            ServerLevel level = server.getLevel(f.lens().dimension());
            if (level == null || f.end() == null) continue;
            if (level.isLoaded(f.lens().pos()) && !(level.getBlockEntity(f.lens().pos()) instanceof LumenLensBlockEntity)) {
                it.remove(); // the lens was taken down
                d.handed.remove(f.lens());
                d.setDirty();
                continue;
            }
            out.add(new LineBelts.Link(sides(f), List.of(GlobalPos.of(f.lens().dimension(), f.end()))));
        }
        return out;
    }

    /** Puts the engine's cargo for a lumen back on its lens (none, when it went dark unattended). */
    static void restore(FactoryBelt belt, FactoryLine taken) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        Data d = data();
        GlobalPos at = parse(belt.id);
        if (server == null || d == null || at == null) return;
        ServerLevel level = server.getLevel(at.dimension());
        if (level == null) return;
        level.getChunkAt(at.pos());
        String lineId = d.handed.remove(at); // it runs here again, and its next unload freezes it afresh
        if (lineId != null) d.tanks.values().removeIf(lineId::equals);
        d.frozen.remove(at);
        d.setDirty();
        if (!(level.getBlockEntity(at.pos()) instanceof LumenLensBlockEntity lens)) return;
        boolean reversed = Boolean.TRUE.equals(belt.drive.reversed);
        double length = lens.path().length() > 0 ? lens.path().length() : belt.length;
        long now = level.getGameTime();
        List<LumenCargo> back = new ArrayList<>();
        for (FactoryBelt.Lane lane : belt.lanes) {
            if (lane.carried == null || lane.from < 0 || lane.from >= taken.stores.size()) continue;
            String stored = taken.stores.get(lane.from).good;
            boolean fluid = stored.startsWith(LineBelts.FLUID);
            ResourceLocation good = ResourceLocation.tryParse(fluid ? stored.substring(LineBelts.FLUID.length()) : stored);
            if (good == null || !(fluid ? BuiltInRegistries.FLUID.containsKey(good) : BuiltInRegistries.ITEM.containsKey(good))) continue;
            int max = fluid ? Lumen.PARCEL_MB : maxStack(good);
            for (FactoryBelt.Parcel p : lane.carried) {
                double fromLens = Math.clamp(reversed ? length - p.at : p.at, 0, length);
                for (int left = p.count; left > 0; left -= max) {
                    int n = Math.min(left, max);
                    back.add(fluid ? LumenCargo.ofFluid(new FluidStack(BuiltInRegistries.FLUID.get(good), n), fromLens, now)
                            : LumenCargo.ofItem(new ItemStack(BuiltInRegistries.ITEM.get(good), n), fromLens, now));
                }
            }
        }
        lens.putBack(back);
    }

    /** The four places on the lens's sides that feed it (or, reversed, take from it); never its front or back. */
    private static List<GlobalPos> sides(Frozen f) {
        List<GlobalPos> out = new ArrayList<>(4);
        for (Direction d : Direction.values()) {
            if (d.getAxis() != f.facing().getAxis()) out.add(GlobalPos.of(f.lens().dimension(), f.lens().pos().relative(d)));
        }
        return out;
    }

    @Nullable
    private static <T> T first(List<GlobalPos> places, Function<GlobalPos, T> store) {
        for (GlobalPos p : places) {
            T s = store.apply(p);
            if (s != null) return s;
        }
        return null;
    }

    /** The first place that has a store. */
    private static @Nullable GlobalPos firstPlace(List<GlobalPos> places, Function<GlobalPos, ?> store) {
        for (GlobalPos p : places) if (store.apply(p) != null) return p;
        return null;
    }

    private static String id(GlobalPos lens) {
        BlockPos p = lens.pos();
        return PREFIX + lens.dimension().location() + "@" + p.getX() + "," + p.getY() + "," + p.getZ();
    }

    private static @Nullable GlobalPos parse(@Nullable String id) {
        if (id == null || !id.startsWith(PREFIX)) return null;
        int at = id.lastIndexOf('@');
        if (at < 0) return null;
        ResourceLocation dim = ResourceLocation.tryParse(id.substring(PREFIX.length(), at));
        String[] xyz = id.substring(at + 1).split(",");
        if (dim == null || xyz.length != 3) return null;
        try {
            return GlobalPos.of(ResourceKey.create(Registries.DIMENSION, dim),
                    new BlockPos(Integer.parseInt(xyz[0]), Integer.parseInt(xyz[1]), Integer.parseInt(xyz[2])));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** For the GameTests: what is frozen at a lens, and whether its cargo is with the engine. */
    static @Nullable Frozen frozenAt(GlobalPos lens) {
        Data d = data();
        return d == null ? null : d.frozen.get(lens);
    }

    static boolean handed(GlobalPos lens) {
        Data d = data();
        return d != null && d.handed.containsKey(lens);
    }

    /** The lenses frozen and handed, and the tanks held, kept with the world as {@code exile_manifold_lumens}. */
    static final class Data extends SavedData {
        private static final String NAME = "exile_manifold_lumens";

        final Map<GlobalPos, Frozen> frozen = new LinkedHashMap<>();
        final Map<GlobalPos, String> handed = new LinkedHashMap<>();
        /** Container tanks a handed lumen's fluid lane names, and the line they went with (#3366). */
        final Map<GlobalPos, String> tanks = new LinkedHashMap<>();

        static Data get(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Data::new, Data::load, null), NAME);
        }

        static Data load(CompoundTag tag, HolderLookup.Provider registries) {
            Data d = new Data();
            for (Tag t : tag.getList("frozen", Tag.TAG_COMPOUND)) {
                Frozen f = read((CompoundTag) t);
                if (f != null) d.frozen.put(f.lens(), f);
            }
            readLines(tag.getList("handed", Tag.TAG_COMPOUND), d.handed);
            readLines(tag.getList("tanks", Tag.TAG_COMPOUND), d.tanks);
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            ListTag fs = new ListTag();
            for (Frozen f : frozen.values()) fs.add(write(f));
            tag.put("frozen", fs);
            tag.put("handed", writeLines(handed));
            tag.put("tanks", writeLines(tanks));
            return tag;
        }

        private static ListTag writeLines(Map<GlobalPos, String> lines) {
            ListTag out = new ListTag();
            lines.forEach((at, line) -> {
                CompoundTag c = global(at);
                c.putString("line", line);
                out.add(c);
            });
            return out;
        }

        private static void readLines(ListTag list, Map<GlobalPos, String> into) {
            for (Tag t : list) {
                GlobalPos at = global((CompoundTag) t);
                if (at != null) into.put(at, ((CompoundTag) t).getString("line"));
            }
        }

        private static CompoundTag write(Frozen f) {
            CompoundTag c = global(f.lens());
            c.putString("facing", f.facing().getSerializedName());
            c.putInt("length", f.length());
            c.putInt("hops", f.hops());
            c.putBoolean("reversed", f.reversed());
            if (f.end() != null) c.put("end", NbtUtils.writeBlockPos(f.end()));
            if (f.from() != null) c.put("from", NbtUtils.writeBlockPos(f.from()));
            c.putBoolean("mixed", f.mixed());
            ListTag lanes = new ListTag();
            for (Lane lane : f.lanes()) {
                CompoundTag lc = new CompoundTag();
                lc.putString("good", lane.good().toString());
                if (lane.fluid()) lc.putBoolean("fluid", true);
                ListTag parcels = new ListTag();
                for (FactoryBelt.Parcel p : lane.carried()) {
                    CompoundTag pc = new CompoundTag();
                    pc.putInt("count", p.count);
                    pc.putDouble("at", p.at);
                    parcels.add(pc);
                }
                lc.put("carried", parcels);
                lanes.add(lc);
            }
            c.put("lanes", lanes);
            c.putLong("dark", f.dark());
            return c;
        }

        private static @Nullable Frozen read(CompoundTag c) {
            GlobalPos at = global(c);
            Direction facing = Direction.byName(c.getString("facing"));
            if (at == null || facing == null) return null;
            List<Lane> lanes = new ArrayList<>();
            for (Tag t : c.getList("lanes", Tag.TAG_COMPOUND)) {
                CompoundTag lc = (CompoundTag) t;
                ResourceLocation good = ResourceLocation.tryParse(lc.getString("good"));
                boolean fluid = lc.getBoolean("fluid");
                if (good == null || !(fluid ? BuiltInRegistries.FLUID.containsKey(good) : BuiltInRegistries.ITEM.containsKey(good))) {
                    return null; // a good since removed from the game: it stays as it stood
                }
                List<FactoryBelt.Parcel> carried = new ArrayList<>();
                for (Tag pt : lc.getList("carried", Tag.TAG_COMPOUND)) {
                    CompoundTag pc = (CompoundTag) pt;
                    carried.add(new FactoryBelt.Parcel(pc.getInt("count"), pc.getDouble("at")));
                }
                lanes.add(new Lane(fluid, good, carried));
            }
            return new Frozen(at, facing, c.getInt("length"), c.getInt("hops"), c.getBoolean("reversed"),
                    c.contains("end") ? pos(c, "end") : null, c.contains("from") ? pos(c, "from") : null, lanes,
                    c.getBoolean("mixed"), c.getLong("dark"));
        }

        private static CompoundTag global(GlobalPos at) {
            CompoundTag c = new CompoundTag();
            c.putString("dim", at.dimension().location().toString());
            c.put("pos", NbtUtils.writeBlockPos(at.pos()));
            return c;
        }

        private static @Nullable GlobalPos global(CompoundTag c) {
            ResourceLocation dim = ResourceLocation.tryParse(c.getString("dim"));
            return dim == null ? null : GlobalPos.of(ResourceKey.create(Registries.DIMENSION, dim), pos(c, "pos"));
        }

        private static BlockPos pos(CompoundTag c, String key) {
            return NbtUtils.readBlockPos(c, key).orElse(BlockPos.ZERO);
        }
    }
}
