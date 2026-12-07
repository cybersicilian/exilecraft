package com.cybersicilian.exile.compat.manifold;

import com.cybersicilian.exile.rules.belt.BeltBody;
import com.cybersicilian.exile_core.compat.belt.BeltBodies;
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
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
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
 * lost or doubled. Its id names its controller and its direction, so a take-back after a restart still finds it. The
 * drive pulley (#2383), the beam pulley (#2386) and the Lumen add their drives here when their blocks land.
 */
public final class ManifoldBelts implements LineBelts.Gauge {
    /** A belt as its chunk left it: stacks as {count, blocks from the head}, nearest the tail first. */
    record Frozen(GlobalPos controller, int length, BeltBody body, double rpm, boolean forward, BlockPos head, BlockPos tail,
                  @Nullable Item good, boolean mixed, List<FactoryBelt.Parcel> carried) {}

    private static final String PREFIX = "belt:";
    private static final Map<GlobalPos, Frozen> FROZEN = new LinkedHashMap<>();
    private static boolean installed;

    private ManifoldBelts() {}

    /** Installs the gauge and the chunk listeners that freeze belts; once. */
    public static void install() {
        if (installed) return;
        installed = true;
        LineBelts.install(new ManifoldBelts());
        NeoForge.EVENT_BUS.addListener((ChunkEvent.Unload e) -> {
            if (e.getChunk() instanceof LevelChunk c && c.getLevel() instanceof ServerLevel) {
                for (BlockEntity be : c.getBlockEntities().values()) if (be instanceof BeltBlockEntity b) freeze(b);
            }
        });
        NeoForge.EVENT_BUS.addListener((ChunkEvent.Load e) -> { // live again: its frozen state is stale
            if (e.getChunk() instanceof LevelChunk c && c.getLevel() instanceof ServerLevel level) {
                for (BlockPos p : c.getBlockEntitiesPos()) FROZEN.remove(GlobalPos.of(level.dimension(), p));
            }
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> FROZEN.clear());
    }

    /** Keeps a belt controller's state as it stands (its chunk is unloading; GameTests call it directly). */
    static void freeze(BeltBlockEntity b) {
        if (!b.isController() || b.getLevel() == null || b.beltLength <= 0) return;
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
        GlobalPos at = GlobalPos.of(b.getLevel().dimension(), b.getBlockPos());
        FROZEN.put(at, new Frozen(at, length, BeltBodies.of(b), Math.abs(b.getSpeed()), forward, head, tail, good, mixed, spaced(carried, length)));
    }

    /**
     * The engine's order: nearest the tail first, each a block behind the one ahead ({@code factory_belt.rs}'s
     * {@code SPACING}). A stack closer than that joins the one ahead, so the count is kept.
     */
    static List<FactoryBelt.Parcel> spaced(List<FactoryBelt.Parcel> carried, int length) {
        List<FactoryBelt.Parcel> sorted = new ArrayList<>(carried);
        sorted.sort(Comparator.comparingDouble((FactoryBelt.Parcel p) -> p.at).reversed());
        List<FactoryBelt.Parcel> out = new ArrayList<>();
        for (FactoryBelt.Parcel p : sorted) {
            FactoryBelt.Parcel ahead = out.isEmpty() ? null : out.getLast();
            double at = Math.min(p.at, length);
            if (ahead != null && at > ahead.at - 1) at = ahead.at - 1;
            if (ahead != null && at < 0) ahead.count += p.count;
            else out.add(new FactoryBelt.Parcel(p.count, at));
        }
        return out;
    }

    @Override
    public void measure(String lineId, List<GlobalPos> places, FactoryLine line, LineBelts.Stores stores, Predicate<GlobalPos> loaded) {
        if (places.isEmpty()) return;
        ResourceKey<Level> dim = places.getFirst().dimension();
        for (Iterator<Frozen> it = FROZEN.values().iterator(); it.hasNext(); ) {
            Frozen f = it.next();
            if (!f.controller().dimension().equals(dim) || loaded.test(f.controller()) || f.mixed() || f.good() == null) continue;
            ResourceLocation good = BuiltInRegistries.ITEM.getKey(f.good());
            Integer from = touching(dim, f.head(), p -> stores.from(p, good));
            Integer to = touching(dim, f.tail(), p -> stores.to(p, good));
            if (from == null || to == null || from.equals(to)) continue;
            FactoryBelt belt = new FactoryBelt(id(f), f.length(), f.body().id(), FactoryBelt.Drive.shaft(f.rpm()));
            FactoryBelt.Lane lane = new FactoryBelt.Lane(from, to, f.body().takes(new ItemStack(f.good()).getMaxStackSize()));
            lane.carried.addAll(f.carried());
            belt.lanes.add(lane);
            line.belts.add(belt);
            it.remove(); // the keeper's now; the next unload after take-back freezes it afresh
        }
    }

    /** The first store a block beside {@code end} (or beside the block above it, a funnel's place) gives. */
    private static @Nullable Integer touching(ResourceKey<Level> dim, BlockPos end, Function<GlobalPos, Integer> store) {
        for (Direction d : Direction.values()) {
            Integer s = store.apply(GlobalPos.of(dim, end.relative(d)));
            if (s != null) return s;
        }
        for (Direction d : Direction.Plane.HORIZONTAL) {
            Integer s = store.apply(GlobalPos.of(dim, end.above().relative(d)));
            if (s != null) return s;
        }
        return null;
    }

    private static String id(Frozen f) {
        BlockPos p = f.controller().pos();
        return PREFIX + f.controller().dimension().location() + "@" + p.getX() + "," + p.getY() + "," + p.getZ() + ":" + (f.forward() ? "+" : "-");
    }

    @Override
    public void restore(String lineId, FactoryLine taken) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        for (FactoryBelt belt : taken.belts) {
            if (belt.drive == null || belt.drive.isLens() || belt.id == null || !belt.id.startsWith(PREFIX)) continue;
            int at = belt.id.lastIndexOf('@'), colon = belt.id.lastIndexOf(':');
            if (at < 0 || colon < at) continue;
            ResourceLocation dim = ResourceLocation.tryParse(belt.id.substring(PREFIX.length(), at));
            String[] xyz = belt.id.substring(at + 1, colon).split(",");
            if (dim == null || xyz.length != 3) continue;
            ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, dim));
            if (level == null) continue;
            BlockPos pos = new BlockPos(Integer.parseInt(xyz[0]), Integer.parseInt(xyz[1]), Integer.parseInt(xyz[2]));
            level.getChunkAt(pos); // its line's piece has loaded; the belt beside it is all but always loaded too
            if (level.getBlockEntity(pos) instanceof BeltBlockEntity b && b.isController()) put(b, belt, taken, belt.id.endsWith("+"));
        }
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
        return FROZEN.get(controller);
    }
}
