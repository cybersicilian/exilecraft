package com.cybersicilian.exile.compat.manifold;

import com.cybersicilian.exile.rules.belt.BeltBody;
import com.cybersicilian.exile_core.compat.belt.BeltBodies;
import com.google.gson.Gson;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltHelper;
import com.simibubi.create.content.kinetics.belt.item.BeltConnectorItem;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import io.github.stainlessstasis.manifold.factory.FactoryNetwork;
import io.github.stainlessstasis.manifold.factory.LineHandOff;
import io.github.stainlessstasis.manifold.factory_component.container.Container;
import io.github.stainlessstasis.manifold.rules.FactoryBelt;
import io.github.stainlessstasis.manifold.rules.FactoryLine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

import java.util.Set;
import java.util.function.Consumer;

/**
 * The bodies of {@link ManifoldBeltsGameTest}; loaded only with Manifold, Exile Core and Create. A line of two
 * containers with a steel-mesh belt between them is handed to a keeper that holds it as the database would and gives
 * it back; the belt's stacks go out in the line's {@code belts} and come back where they stood.
 */
final class ManifoldBeltsChecks {
    private static final Gson GSON = new Gson();
    private static final ResourceLocation COBBLE = BuiltInRegistries.ITEM.getKey(Items.COBBLESTONE);

    private ManifoldBeltsChecks() {}

    /** Holds what it is handed; {@code empty} clears every lane, as the engine does for a lumen gone dark. */
    private static final class Keeper implements LineHandOff.Keeper {
        @Nullable FactoryLine line;
        String json = "";
        boolean empty;
        Set<String> only = Set.of(); // the server's own networks tick too: their lines are refused

        @Override
        public void hand(String lineId, long seq, GlobalPos at, FactoryLine l, Consumer<LineHandOff.Handed> done) {
            if (!only.contains(lineId)) {
                done.accept(LineHandOff.Handed.REFUSED);
                return;
            }
            line = l;
            json = GSON.toJson(l);
            done.accept(LineHandOff.Handed.HELD);
        }

        @Override
        public void take(String lineId, long seq, Consumer<LineHandOff.Taken> done) {
            if (line == null || !only.contains(lineId)) {
                done.accept(LineHandOff.Taken.ABSENT);
                return;
            }
            if (empty) for (FactoryBelt b : line.belts) for (FactoryBelt.Lane lane : b.lanes) lane.carried.clear();
            done.accept(new LineHandOff.Taken(line, false));
        }
    }

    /** A line's two containers and the belt between them, built and handed over. */
    private record Rig(BlockPos start, BlockPos end, BeltBlockEntity belt, FactoryNetwork network, Keeper keeper) {}

    private static Rig rig(GameTestHelper h, boolean empty) {
        ServerLevel level = h.getLevel();
        BlockPos start = h.absolutePos(new BlockPos(2, 1, 2)), end = start.east(3);
        BeltConnectorItem.createBelts(level, start, end);
        BeltBlockEntity belt = BeltHelper.getControllerBE(level, start);
        if (belt == null) throw new AssertionError("no belt was made");
        BeltBodies.fit(belt, BeltBody.STEEL_MESH);
        put(belt, 16, 2.5f);
        put(belt, 8, 0.5f);

        // a still belt runs from its controller (offset 0): the head container sits before it, the tail's past its end
        BlockPos first = BeltHelper.getPositionForOffset(belt, 0), last = BeltHelper.getPositionForOffset(belt, belt.beltLength - 1);
        Direction along = Direction.getNearest(last.getX() - first.getX(), 0, last.getZ() - first.getZ());
        FactoryNetwork n = FactoryNetwork.create();
        GlobalPos a = GlobalPos.of(level.dimension(), first.relative(along.getOpposite()));
        GlobalPos b = GlobalPos.of(level.dimension(), last.relative(along));
        Container head = n.getOrCreateContainer(a, () -> new Container(9));
        n.getOrCreateContainer(b, () -> new Container(9));
        n.linkContainerOutput(a, b, along); // one line
        head.put(COBBLE, 10);

        Keeper k = new Keeper();
        k.empty = empty;
        k.only = Set.copyOf(n.lineIds());
        ManifoldBelts.install();
        LineHandOff.setKeeper(k);
        ManifoldBelts.freeze(belt); // its chunk would be unloading
        n.tickHandOff(20, p -> false);
        return new Rig(start, end, belt, n, k);
    }

    private static void put(BeltBlockEntity belt, int count, float at) {
        TransportedItemStack t = new TransportedItemStack(new ItemStack(Items.COBBLESTONE, count));
        t.beltPosition = at;
        t.prevBeltPosition = at;
        belt.getInventory().getTransportedItems().add(t);
    }

    private static int carried(BeltBlockEntity belt) {
        return belt.getInventory().getTransportedItems().stream().mapToInt(t -> t.stack.getCount()).sum();
    }

    private static void tidy(GameTestHelper h, Rig r) {
        LineHandOff.setKeeper(null);
        for (BlockPos p : BlockPos.betweenClosed(r.start(), r.end())) h.getLevel().removeBlock(p, false);
    }

    static void keepsItsStacks(GameTestHelper h) {
        Rig r = rig(h, false);
        try {
            FactoryLine line = r.keeper().line;
            h.assertTrue(line != null && line.belts.size() == 1, "the belt goes with its line");
            FactoryBelt belt = line.belts.getFirst();
            FactoryBelt.Lane lane = belt.lanes.getFirst();
            h.assertTrue(belt.load() == 24, "it carries its 24 cobblestone (" + belt.load() + ")");
            h.assertTrue("steel_mesh".equals(belt.body) && "shaft".equals(belt.drive.kind), "a plain steel-mesh belt on its shaft");
            h.assertTrue(lane.stack == 64, "steel mesh takes whole stacks (" + lane.stack + ")");
            h.assertTrue(line.stores.get(lane.from).amount == 10 && line.stores.get(lane.to).amount == 0, "head and tail are the containers' stores");
            h.assertTrue(r.keeper().json.contains("\"belts\":[{") && r.keeper().json.contains("\"kind\":\"shaft\""), "the hand-over's JSON names its belt");
        } catch (RuntimeException e) {
            tidy(h, r);
            throw e;
        }
        r.belt().getInventory().getTransportedItems().clear(); // the world's copy is the keeper's now
        r.network().tickHandOff(40, p -> true); // a piece loads: taken back
        LineHandOff.setKeeper(null);
        h.succeedWhen(() -> {
            int now = carried(r.belt());
            if (now != 24) throw new AssertionError("24 cobblestone back on the belt, found " + now);
            boolean placed = r.belt().getInventory().getTransportedItems().stream()
                    .anyMatch(t -> t.stack.getCount() == 16 && Math.abs(t.beltPosition - 2.5f) < 1e-3);
            if (!placed) throw new AssertionError("the 16 came back 2.5 blocks from the head");
            tidy(h, r);
        });
    }

    static void comesBackEmpty(GameTestHelper h) {
        Rig r = rig(h, true);
        if (r.keeper().line == null || r.keeper().line.belts.isEmpty()) {
            tidy(h, r);
            throw new AssertionError("the belt went with its line");
        }
        r.network().tickHandOff(40, p -> true);
        LineHandOff.setKeeper(null);
        h.succeedWhen(() -> {
            int now = carried(r.belt());
            if (now != 0) throw new AssertionError("a belt the engine emptied comes back empty, found " + now);
            tidy(h, r);
        });
    }
}
