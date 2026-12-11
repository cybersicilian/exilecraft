package com.cybersicilian.exile.compat.manifold;

import com.cybersicilian.exile.rules.belt.BeltBody;
import com.cybersicilian.exile.rules.belt.BeltDrive;
import com.cybersicilian.exile_core.compat.belt.BeltBodies;
import com.cybersicilian.exile_core.compat.belt.BeltDrives;
import com.cybersicilian.exile_core.compat.belt.BeltHolds;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltHelper;
import com.simibubi.create.content.kinetics.belt.transport.BeltInventory;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import io.github.stainlessstasis.manifold.factory.LineBelts;
import io.github.stainlessstasis.manifold.rules.FactoryBelt;
import io.github.stainlessstasis.manifold.rules.FactoryLine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Create's belts in Manifold's lines run unattended (#2400, #2369, docs/plans/belt-power.md): the {@link LineBelts.Gauge}
 * that measures each belt touching a line as the line is handed to the economy's database, and puts the stacks the
 * engine left back on it at take-back.
 *
 * <p>A belt's chunk is gone by the time its line is handed, so each belt is {@link #freeze frozen} as its chunk unloads:
 * its length, body (#2392), its shaft's RPM (the engine does not run the stress network), which way it runs, and what
 * it carries. A belt goes with a line when both its ends touch the line (its head a store the line gives the good out
 * of, its tail one that takes it in) and it carries one good; otherwise it stays here as it stood, and nothing on it is
 * lost or doubled. Its id names its controller and its direction, so a take-back after a restart still finds it. A
 * belt run by a drive pulley (#2383) goes as the engine's {@code wire} drive (#2680): its setpoint, the pulley's draw at
 * full speed, and the line's energy store at the pulley (a wire's network touching it), from which it draws unattended;
 * with no energy store there it stays here, held as it stood. A belt run by the beam pulley (#2386) goes as its
 * {@code beam} drive, drawing from the line's energy store at the emitter its last shot came from; with none there (or
 * no shot seen) it stays here as it stood. A Lumen Lens goes as the engine's {@code lens} drive ({@link ManifoldLumens}, #3178).
 *
 * <p>#2626: every belt seen (loaded or frozen) is a {@link LineBelts.Link} between the places at its two ends, so the
 * lines a belt joins are one line and it goes with them; an empty belt goes with its head store's good; a handed belt
 * holds still ({@link BeltHolds}) if its chunk loads on its own while its line is away; and all of it is kept with the
 * world ({@link ManifoldBeltsData}), so a restart still hands and takes back what it froze.
 */
public final class ManifoldBelts implements LineBelts.Gauge {
    /**
     * A belt as its chunk left it: stacks as {count, blocks from the head}, nearest the tail first; {@code wire} its drive
     * pulley, when one runs it (#2680).
     */
    record Frozen(GlobalPos controller, int length, BeltBody body, double rpm, boolean forward, BlockPos head, BlockPos tail,
                  @Nullable Item good, boolean mixed, List<FactoryBelt.Parcel> carried, @Nullable Wire wire) {}

    /**
     * A drive pulley as its belt froze: its cell and its setpoint (0-15 of 256 RPM, the engine's {@code Drive::Wire}); with
     * a beam face ({@code beam}, #2386), the emitter its last shot came from ({@code from}, null when none was seen), and
     * the engine's {@code Drive::Beam}.
     */
    record Wire(BlockPos pulley, int setpoint, boolean beam, @Nullable BlockPos from) {}

    private static final String PREFIX = "belt:";
    private static boolean installed;

    private ManifoldBelts() {}

    /** Installs the gauge and the chunk listeners that freeze belts; once. */
    public static void install() {
        if (installed) return;
        installed = true;
        LineBelts.install(new ManifoldBelts());
        ManifoldLumens.install();
        BeltHolds.install(b -> {
            ManifoldBeltsData d = data();
            return d != null && b.getLevel() != null && d.handed.containsKey(GlobalPos.of(b.getLevel().dimension(), b.getBlockPos()));
        });
        NeoForge.EVENT_BUS.addListener((ChunkEvent.Unload e) -> {
            if (e.getChunk() instanceof LevelChunk c && c.getLevel() instanceof ServerLevel) {
                for (BlockEntity be : c.getBlockEntities().values()) if (be instanceof BeltBlockEntity b) freeze(b);
            }
        });
        NeoForge.EVENT_BUS.addListener((ChunkEvent.Load e) -> { // live again: its frozen state is stale, its ends still join
            if (!(e.getChunk() instanceof LevelChunk c) || !(c.getLevel() instanceof ServerLevel level)) return;
            ManifoldBeltsData d = data();
            if (d == null) return;
            for (BlockEntity be : c.getBlockEntities().values()) {
                if (!(be instanceof BeltBlockEntity b) || !b.isController() || b.beltLength <= 0) continue;
                GlobalPos at = GlobalPos.of(level.dimension(), b.getBlockPos());
                d.frozen.remove(at);
                d.ends.put(at, ends(b));
                d.setDirty();
            }
        });
    }

    /** The world's belt data; null with no server. */
    static @Nullable ManifoldBeltsData data() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        return server == null || server.overworld() == null ? null : ManifoldBeltsData.get(server); // none while worlds load
    }

    /** A controller's head and tail blocks, the way it runs now (still: forward). */
    private static ManifoldBeltsData.Ends ends(BeltBlockEntity b) {
        boolean forward = b.getDirectionAwareBeltMovementSpeed() >= 0;
        return new ManifoldBeltsData.Ends(BeltHelper.getPositionForOffset(b, forward ? 0 : b.beltLength - 1),
                BeltHelper.getPositionForOffset(b, forward ? b.beltLength - 1 : 0));
    }

    /** Keeps a belt controller's state as it stands (its chunk is unloading; GameTests call it directly). */
    static void freeze(BeltBlockEntity b) {
        if (!b.isController() || b.getLevel() == null || b.beltLength <= 0) return;
        ManifoldBeltsData d = data();
        GlobalPos controller = GlobalPos.of(b.getLevel().dimension(), b.getBlockPos());
        if (d == null || d.handed.containsKey(controller)) return; // its cargo is with the engine: the world's copy is stale
        int length = b.beltLength;
        boolean forward = b.getDirectionAwareBeltMovementSpeed() >= 0;
        BlockPos head = BeltHelper.getPositionForOffset(b, forward ? 0 : length - 1);
        BlockPos tail = BeltHelper.getPositionForOffset(b, forward ? length - 1 : 0);
        Item good = null;
        boolean mixed = false;
        List<FactoryBelt.Parcel> carried = new ArrayList<>();
        for (TransportedItemStack t : b.getInventory().getTransportedItems()) {
            if (t.stack.isEmpty()) continue;
            if (good == null) good = t.stack.getItem();
            mixed |= t.stack.getItem() != good || !t.stack.getComponentsPatch().isEmpty();
            double at = forward ? t.beltPosition : length - t.beltPosition;
            carried.add(new FactoryBelt.Parcel(t.stack.getCount(), Math.clamp(at, 0, length)));
        }
        Wire wire = BeltDrives.unattended(b).map(u -> new Wire(u.pulley(), u.setpoint(), u.beam(), u.from())).orElse(null);
        d.frozen.put(controller, new Frozen(controller, length, BeltBodies.of(b), Math.abs(b.getSpeed()), forward, head, tail, good, mixed,
                spaced(carried, length), wire));
        d.ends.put(controller, new ManifoldBeltsData.Ends(head, tail));
        d.setDirty();
    }

    /**
     * The engine's order: nearest the tail first, each a block behind the one ahead ({@code factory_belt.rs}'s
     * {@code SPACING}). A stack closer than that joins the one ahead, so the count is kept.
     */
    static List<FactoryBelt.Parcel> spaced(List<FactoryBelt.Parcel> carried, int length) {
        return spaced(carried, length, 1);
    }

    /** {@link #spaced} with the drive's own gap between stacks (a lumen's is shorter, {@code Drive::spacing}). */
    static List<FactoryBelt.Parcel> spaced(List<FactoryBelt.Parcel> carried, int length, double gap) {
        List<FactoryBelt.Parcel> sorted = new ArrayList<>(carried);
        sorted.sort(Comparator.comparingDouble((FactoryBelt.Parcel p) -> p.at).reversed());
        List<FactoryBelt.Parcel> out = new ArrayList<>();
        for (FactoryBelt.Parcel p : sorted) {
            FactoryBelt.Parcel ahead = out.isEmpty() ? null : out.getLast();
            double at = Math.min(p.at, length);
            if (ahead != null && at > ahead.at - gap) at = ahead.at - gap;
            if (ahead != null && at < 0) ahead.count += p.count;
            else out.add(new FactoryBelt.Parcel(p.count, at));
        }
        return out;
    }

    @Override
    public void measure(String lineId, List<GlobalPos> places, FactoryLine line, LineBelts.Stores stores, Predicate<GlobalPos> loaded) {
        ManifoldBeltsData d = data();
        if (places.isEmpty() || d == null) return;
        ResourceKey<Level> dim = places.getFirst().dimension();
        for (Frozen f : d.frozen.values()) {
            if (!f.controller().dimension().equals(dim) || loaded.test(f.controller()) || f.mixed() || d.handed.containsKey(f.controller())) continue;
            // an empty belt runs its head store's good (#2626)
            ResourceLocation good = f.good() != null ? BuiltInRegistries.ITEM.getKey(f.good()) : touching(dim, f.head(), stores::good);
            if (good == null || !BuiltInRegistries.ITEM.containsKey(good)) continue;
            Integer from = touching(dim, f.head(), p -> stores.from(p, good));
            Integer to = touching(dim, f.tail(), p -> stores.to(p, good));
            if (from == null || to == null || from.equals(to)) continue;
            FactoryBelt.Drive drive = drive(f, dim, stores);
            if (drive == null) continue; // a pulley with no energy store at it: it stays as it stood
            FactoryBelt belt = new FactoryBelt(id(f), f.length(), f.body().id(), drive);
            int stack = new ItemStack(BuiltInRegistries.ITEM.get(good)).getMaxStackSize();
            FactoryBelt.Lane lane = new FactoryBelt.Lane(from, to, f.body().takes(stack));
            lane.carried.addAll(f.carried());
            belt.lanes.add(lane);
            line.belts.add(belt);
            // the keeper's now, and it holds still if its chunk loads before take-back (#2626); its frozen state stays
            // true until then, so a refused hand-over loses nothing
            d.handed.put(f.controller(), lineId);
            d.setDirty();
        }
        ManifoldLumens.measure(lineId, dim, line, stores, loaded);
    }

    @Override
    public void release(String lineId) {
        ManifoldLumens.release(lineId);
        ManifoldBeltsData d = data();
        if (d != null && d.handed.values().removeIf(lineId::equals)) d.setDirty();
    }

    @Override
    public List<LineBelts.Link> links() {
        ManifoldBeltsData d = data();
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (d == null || server == null) return List.of();
        List<LineBelts.Link> out = new ArrayList<>();
        for (Iterator<Map.Entry<GlobalPos, ManifoldBeltsData.Ends>> it = d.ends.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<GlobalPos, ManifoldBeltsData.Ends> e = it.next();
            GlobalPos at = e.getKey();
            ServerLevel level = server.getLevel(at.dimension());
            if (level == null) continue;
            if (level.isLoaded(at.pos()) && !(level.getBlockEntity(at.pos()) instanceof BeltBlockEntity b && b.isController())) {
                it.remove(); // the belt was taken down
                d.frozen.remove(at);
                d.setDirty();
                continue;
            }
            out.add(new LineBelts.Link(beside(at.dimension(), e.getValue().head()), beside(at.dimension(), e.getValue().tail())));
        }
        out.addAll(ManifoldLumens.links());
        return out;
    }

    /** The places beside a belt's end, in the order {@link #touching} tries them. */
    private static List<GlobalPos> beside(ResourceKey<Level> dim, BlockPos end) {
        List<GlobalPos> out = new ArrayList<>(10);
        for (Direction d : Direction.values()) out.add(GlobalPos.of(dim, end.relative(d)));
        for (Direction d : Direction.Plane.HORIZONTAL) out.add(GlobalPos.of(dim, end.above().relative(d)));
        return out;
    }

    /** The first store a block beside {@code end} (or beside the block above it, a funnel's place) gives. */
    @Nullable
    private static <T> T touching(ResourceKey<Level> dim, BlockPos end, Function<GlobalPos, T> store) {
        for (GlobalPos p : beside(dim, end)) {
            T s = store.apply(p);
            if (s != null) return s;
        }
        return null;
    }

    /**
     * A frozen belt's drive for the engine: its shaft's RPM, or its drive pulley's setpoint and full-speed draw on the
     * line's energy store at the pulley (#2680), or for a beam pulley on the store at its emitter (#2386). Null for a
     * pulley no store of the line powers.
     */
    @Nullable
    private static FactoryBelt.Drive drive(Frozen f, ResourceKey<Level> dim, LineBelts.Stores stores) {
        if (f.wire() == null) return FactoryBelt.Drive.shaft(f.rpm());
        if (f.wire().beam()) {
            if (f.wire().from() == null) return null;
            Integer light = stores.energy(GlobalPos.of(dim, f.wire().from()));
            return light == null ? null : FactoryBelt.Drive.pulley(true, light, BeltDrive.beamFullDraw(), f.wire().setpoint());
        }
        Integer power = stores.energy(GlobalPos.of(dim, f.wire().pulley()));
        if (power == null) power = touching(dim, f.wire().pulley(), stores::energy);
        return power == null ? null : FactoryBelt.Drive.pulley(false, power, BeltDrive.fullDraw(), f.wire().setpoint());
    }

    private static String id(Frozen f) {
        BlockPos p = f.controller().pos();
        return PREFIX + f.controller().dimension().location() + "@" + p.getX() + "," + p.getY() + "," + p.getZ() + ":" + (f.forward() ? "+" : "-");
    }

    @Override
    public void restore(String lineId, FactoryLine taken) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        ManifoldBeltsData d = data();
        if (server == null || d == null) return;
        for (FactoryBelt belt : taken.belts) {
            if (belt.drive != null && belt.drive.isLens()) {
                ManifoldLumens.restore(belt, taken);
                continue;
            }
            if (belt.drive == null || belt.id == null || !belt.id.startsWith(PREFIX)) continue;
            int at = belt.id.lastIndexOf('@'), colon = belt.id.lastIndexOf(':');
            if (at < 0 || colon < at) continue;
            ResourceLocation dim = ResourceLocation.tryParse(belt.id.substring(PREFIX.length(), at));
            String[] xyz = belt.id.substring(at + 1, colon).split(",");
            if (dim == null || xyz.length != 3) continue;
            ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, dim));
            if (level == null) continue;
            BlockPos pos = new BlockPos(Integer.parseInt(xyz[0]), Integer.parseInt(xyz[1]), Integer.parseInt(xyz[2]));
            level.getChunkAt(pos); // its line's piece has loaded; the belt beside it is all but always loaded too
            GlobalPos here = GlobalPos.of(level.dimension(), pos);
            d.handed.remove(here); // it runs here again, and its next unload freezes it afresh
            d.frozen.remove(here);
            d.setDirty();
            if (level.getBlockEntity(pos) instanceof BeltBlockEntity b && b.isController()) put(b, belt, taken, belt.id.endsWith("+"));
        }
        release(lineId); // any of its belts the keeper did not send back runs on as it stood
    }

    /** Puts the belt's lanes back on Create's belt, at their places from the head. */
    static void put(BeltBlockEntity b, FactoryBelt belt, FactoryLine taken, boolean forward) {
        BeltInventory inv = b.getInventory();
        inv.getTransportedItems().clear();
        int length = b.beltLength;
        for (FactoryBelt.Lane lane : belt.lanes) {
            if (lane.carried == null || lane.from < 0 || lane.from >= taken.stores.size()) continue;
            ResourceLocation good = ResourceLocation.tryParse(taken.stores.get(lane.from).good);
            if (good == null || !BuiltInRegistries.ITEM.containsKey(good)) continue;
            Item item = BuiltInRegistries.ITEM.get(good);
            int max = new ItemStack(item).getMaxStackSize();
            for (FactoryBelt.Parcel p : lane.carried) {
                float place = (float) Math.clamp(forward ? p.at : length - p.at, 0, length);
                for (int left = p.count; left > 0; left -= max) {
                    TransportedItemStack t = new TransportedItemStack(new ItemStack(item, Math.min(left, max)));
                    t.beltPosition = place;
                    t.prevBeltPosition = place;
                    inv.addItem(t);
                }
            }
        }
        b.setChanged();
        b.sendData();
    }

    /** For the GameTest: what is frozen at a controller. */
    static @Nullable Frozen frozenAt(GlobalPos controller) {
        ManifoldBeltsData d = data();
        return d == null ? null : d.frozen.get(controller);
    }

    /** For the GameTests: forgets a test belt, frozen, joined or handed. */
    static void forget(GlobalPos controller) {
        ManifoldBeltsData d = data();
        if (d == null) return;
        d.frozen.remove(controller);
        d.ends.remove(controller);
        d.handed.remove(controller);
        d.setDirty();
    }

    /** For the GameTests: whether a belt's cargo is with the engine. */
    static boolean handed(GlobalPos controller) {
        ManifoldBeltsData d = data();
        return d != null && d.handed.containsKey(controller);
    }
}
