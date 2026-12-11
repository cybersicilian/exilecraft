package com.cybersicilian.exile.compat.manifold;

import com.cybersicilian.exile.rules.belt.Lumen;
import com.cybersicilian.exile_core.power.lumen.LumenCargo;
import com.cybersicilian.exile_core.power.lumen.LumenLensBlockEntity;
import com.cybersicilian.exile_core.power.lumen.LumenPath;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkEvent;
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
 * The Lumen in Manifold's lines, unattended (#3178, #2419, docs/plans/belt-power.md § The factory engine): a Lumen Lens
 * goes with a handed line as the engine's {@code lens} drive, a belt with no body, beside {@link ManifoldBelts}' Create
 * belts.
 *
 * <p>As its chunk unloads a lens is {@link #freeze frozen}: its cells' length, its mirror turns ({@code hops}), which way
 * it runs, the emitter its beam last came from, and the items it carries. It goes with a line when the store at its
 * sides and the store at its far end are both the line's, it carries one good of items (a lens carrying fluids or gases,
 * or mixed or marked items, stays as it stood), and the line has an energy store at its emitter, which pays the lens's
 * {@link Lumen#BEAM_FE_PER_TICK} unattended. When that store runs dry the engine loses the cargo after the flicker, the
 * same rule as loaded. Creatures ride only while loaded, so none goes. A handed lens holds still if its chunk loads on its
 * own ({@link LumenLensBlockEntity#holdWith}); at take-back the engine's cargo is put back on it. All of it is kept with
 * the world ({@link Data}).
 */
final class ManifoldLumens {
    /** A lens as its chunk left it; {@code carried} in the engine's terms (blocks from the head it runs from, tail first). */
    record Frozen(GlobalPos lens, Direction facing, int length, int hops, boolean reversed, @Nullable BlockPos end,
                  @Nullable BlockPos from, @Nullable Item good, boolean mixed, List<FactoryBelt.Parcel> carried, long dark) {}

    private static final String PREFIX = "lumen:";
    /** The engine's gap between two stacks on a lumen ({@code Drive::spacing}: a belt's block at the lumen's sprint). */
    static final double GAP = Lumen.SPEED_PER_TICK / (256.0 / 480.0);
    private static boolean installed;

    private ManifoldLumens() {}

    /** The chunk listeners that freeze lenses, and the hold; once, from {@link ManifoldBelts#install}. */
    static void install() {
        if (installed) return;
        installed = true;
        LumenLensBlockEntity.holdWith(be -> {
            Data d = data();
            return d != null && be.getLevel() != null && d.handed.containsKey(GlobalPos.of(be.getLevel().dimension(), be.getBlockPos()));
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
        Item good = null;
        boolean mixed = false;
        List<FactoryBelt.Parcel> carried = new ArrayList<>();
        for (LumenCargo c : lens.cargo()) {
            if (!c.isItem()) {
                mixed = true; // fluids and gases stay with the lens (#3178: items first)
                continue;
            }
            if (good == null) good = c.item().getItem();
            mixed |= c.item().getItem() != good || !c.item().getComponentsPatch().isEmpty();
            double fromLens = c.at(now, length, reversed);
            carried.add(new FactoryBelt.Parcel(c.item().getCount(), reversed ? length - fromLens : fromLens));
        }
        long dark = lens.phase() == Lumen.Phase.FLICKER ? Math.max(0, now - lens.lastLit()) : 0;
        d.frozen.put(at, new Frozen(at, lens.facing(), length, path.turns(), reversed, path.end(), lens.beamFrom(), good, mixed,
                ManifoldBelts.spaced(carried, length, GAP), dark));
        d.setDirty();
    }

    /** Adds the frozen lenses whose two ends are {@code dim}'s line's stores to {@code line}. */
    static void measure(String lineId, ResourceKey<Level> dim, FactoryLine line, LineBelts.Stores stores, Predicate<GlobalPos> loaded) {
        Data d = data();
        if (d == null) return;
        for (Frozen f : d.frozen.values()) {
            if (!f.lens().dimension().equals(dim) || loaded.test(f.lens()) || f.mixed() || f.end() == null || f.from() == null
                    || d.handed.containsKey(f.lens())) continue;
            GlobalPos end = GlobalPos.of(dim, f.end());
            List<GlobalPos> sides = sides(f);
            // an empty lens runs the good of the store it is fed from
            ResourceLocation good = f.good() != null ? BuiltInRegistries.ITEM.getKey(f.good())
                    : f.reversed() ? stores.good(end) : first(sides, stores::good);
            if (good == null || !BuiltInRegistries.ITEM.containsKey(good)) continue;
            // the lane runs from the store at the lens's sides to the one at its far end; the engine turns it when reversed
            Integer atLens = f.reversed() ? first(sides, p -> stores.to(p, good)) : first(sides, p -> stores.from(p, good));
            Integer atEnd = f.reversed() ? stores.from(end, good) : stores.to(end, good);
            if (atLens == null || atEnd == null || atLens.equals(atEnd)) continue;
            Integer power = stores.energy(GlobalPos.of(dim, f.from()));
            if (power == null) continue; // no store of the line pays its beam: it stays as it stood
            FactoryBelt belt = new FactoryBelt(id(f.lens()), f.length(), null,
                    FactoryBelt.Drive.lens(power, Lumen.BEAM_FE_PER_TICK, f.hops(), f.reversed()));
            belt.dark = f.dark();
            FactoryBelt.Lane lane = new FactoryBelt.Lane(atLens, atEnd, new ItemStack(BuiltInRegistries.ITEM.get(good)).getMaxStackSize());
            lane.carried.addAll(f.carried());
            belt.lanes.add(lane);
            line.belts.add(belt);
            d.handed.put(f.lens(), lineId);
            d.setDirty();
        }
    }

    static void release(String lineId) {
        Data d = data();
        if (d != null && d.handed.values().removeIf(lineId::equals)) d.setDirty();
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
        d.handed.remove(at); // it runs here again, and its next unload freezes it afresh
        d.frozen.remove(at);
        d.setDirty();
        if (!(level.getBlockEntity(at.pos()) instanceof LumenLensBlockEntity lens)) return;
        boolean reversed = Boolean.TRUE.equals(belt.drive.reversed);
        double length = lens.path().length() > 0 ? lens.path().length() : belt.length;
        long now = level.getGameTime();
        List<LumenCargo> back = new ArrayList<>();
        for (FactoryBelt.Lane lane : belt.lanes) {
            if (lane.carried == null || lane.from < 0 || lane.from >= taken.stores.size()) continue;
            ResourceLocation good = ResourceLocation.tryParse(taken.stores.get(lane.from).good);
            if (good == null || !BuiltInRegistries.ITEM.containsKey(good)) continue;
            Item item = BuiltInRegistries.ITEM.get(good);
            int max = new ItemStack(item).getMaxStackSize();
            for (FactoryBelt.Parcel p : lane.carried) {
                double fromLens = Math.clamp(reversed ? length - p.at : p.at, 0, length);
                for (int left = p.count; left > 0; left -= max) {
                    back.add(LumenCargo.ofItem(new ItemStack(item, Math.min(left, max)), fromLens, now));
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

    /** The lenses frozen and handed, kept with the world as {@code exile_manifold_lumens} on the overworld. */
    static final class Data extends SavedData {
        private static final String NAME = "exile_manifold_lumens";

        final Map<GlobalPos, Frozen> frozen = new LinkedHashMap<>();
        final Map<GlobalPos, String> handed = new LinkedHashMap<>();

        static Data get(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Data::new, Data::load, null), NAME);
        }

        static Data load(CompoundTag tag, HolderLookup.Provider registries) {
            Data d = new Data();
            for (Tag t : tag.getList("frozen", Tag.TAG_COMPOUND)) {
                Frozen f = read((CompoundTag) t);
                if (f != null) d.frozen.put(f.lens(), f);
            }
            for (Tag t : tag.getList("handed", Tag.TAG_COMPOUND)) {
                GlobalPos at = global((CompoundTag) t);
                if (at != null) d.handed.put(at, ((CompoundTag) t).getString("line"));
            }
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            ListTag fs = new ListTag();
            for (Frozen f : frozen.values()) fs.add(write(f));
            ListTag hs = new ListTag();
            handed.forEach((at, line) -> {
                CompoundTag c = global(at);
                c.putString("line", line);
                hs.add(c);
            });
            tag.put("frozen", fs);
            tag.put("handed", hs);
            return tag;
        }

        private static CompoundTag write(Frozen f) {
            CompoundTag c = global(f.lens());
            c.putString("facing", f.facing().getSerializedName());
            c.putInt("length", f.length());
            c.putInt("hops", f.hops());
            c.putBoolean("reversed", f.reversed());
            if (f.end() != null) c.put("end", NbtUtils.writeBlockPos(f.end()));
            if (f.from() != null) c.put("from", NbtUtils.writeBlockPos(f.from()));
            if (f.good() != null) c.putString("good", BuiltInRegistries.ITEM.getKey(f.good()).toString());
            c.putBoolean("mixed", f.mixed());
            ListTag parcels = new ListTag();
            for (FactoryBelt.Parcel p : f.carried()) {
                CompoundTag pc = new CompoundTag();
                pc.putInt("count", p.count);
                pc.putDouble("at", p.at);
                parcels.add(pc);
            }
            c.put("carried", parcels);
            c.putLong("dark", f.dark());
            return c;
        }

        private static @Nullable Frozen read(CompoundTag c) {
            GlobalPos at = global(c);
            Direction facing = Direction.byName(c.getString("facing"));
            if (at == null || facing == null) return null;
            Item good = null;
            if (c.contains("good")) {
                ResourceLocation id = ResourceLocation.tryParse(c.getString("good"));
                if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) return null; // its good is gone: it stays as it stood
                good = BuiltInRegistries.ITEM.get(id);
            }
            List<FactoryBelt.Parcel> carried = new ArrayList<>();
            for (Tag t : c.getList("carried", Tag.TAG_COMPOUND)) {
                CompoundTag pc = (CompoundTag) t;
                carried.add(new FactoryBelt.Parcel(pc.getInt("count"), pc.getDouble("at")));
            }
            return new Frozen(at, facing, c.getInt("length"), c.getInt("hops"), c.getBoolean("reversed"),
                    c.contains("end") ? pos(c, "end") : null, c.contains("from") ? pos(c, "from") : null, good,
                    c.getBoolean("mixed"), carried, c.getLong("dark"));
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
