package io.github.stainlessstasis.manifold;

import io.github.stainlessstasis.manifold.factory_component.Payload;
import io.github.stainlessstasis.manifold.factory_component.Port;
import io.github.stainlessstasis.manifold.factory_component.producer.Producer;
import io.github.stainlessstasis.manifold.factory_power.network.PowerGrid;
import io.github.stainlessstasis.manifold.util.Scheduler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PowerGridTest {
    private static GlobalPos at(int x) {
        return GlobalPos.of(Level.OVERWORLD, new BlockPos(x, 64, 0));
    }

    @Test
    void deficitUnpowersConsumersAndSurplusPowersThem() {
        PowerGrid grid = new PowerGrid();
        GlobalPos generator = at(0), pole = at(1), machine = at(2);
        List<Boolean> machineStates = new ArrayList<>();

        grid.registerProducer(generator, 10);
        grid.registerConsumer(machine, 20, machineStates::add);
        assertTrue(grid.addEdge(generator, pole));
        assertTrue(grid.addEdge(pole, machine));

        grid.tick();
        assertFalse(grid.isPowered(machine));
        assertEquals(0.5, grid.getSatisfaction(machine), 1e-9);

        grid.registerProducer(generator, 30);
        grid.tick();
        assertTrue(grid.isPowered(machine));
        assertEquals(List.of(false, true), machineStates);
    }

    @Test
    void cuttingTheCableSplitsTheNetwork() {
        PowerGrid grid = new PowerGrid();
        GlobalPos generator = at(0), machine = at(1);
        grid.registerProducer(generator, 100);
        grid.registerConsumer(machine, 5, null);
        grid.addEdge(generator, machine);
        grid.tick();
        assertTrue(grid.isPowered(machine));
        assertEquals(1, grid.getNetworks().size());

        grid.removeEdge(generator, machine);
        grid.tick();
        assertEquals(2, grid.getNetworks().size());
        assertFalse(grid.isPowered(machine));
    }

    @Test
    void anUnpoweredProducerStopsProducingAndResumesWhereItPaused() {
        PowerGrid grid = new PowerGrid();
        Scheduler scheduler = new Scheduler();
        List<Payload> out = new ArrayList<>();
        Port sink = new Port() {
            @Override public boolean canAccept(Payload payload) { return true; }
            @Override public void accept(Payload payload) { out.add(payload); }
        };
        Producer producer = new Producer(ResourceLocation.withDefaultNamespace("raw_copper"), 10, sink, scheduler);
        GlobalPos generator = at(0), miner = at(1);
        grid.registerProducer(generator, 1);
        grid.registerConsumer(miner, 4, producer::setPowered);
        grid.addEdge(generator, miner);

        for (long tick = 1; tick <= 100; tick++) {
            grid.tick();
            scheduler.tick(tick);
            producer.tick(tick);
        }
        assertTrue(out.isEmpty(), "a producer on a grid in deficit makes nothing");
        assertFalse(producer.isActivelyWorking());

        grid.registerProducer(generator, 4);
        for (long tick = 101; tick <= 200; tick++) {
            grid.tick();
            scheduler.tick(tick);
            producer.tick(tick);
        }
        assertEquals(10, out.size(), "every 10 ticks once the grid is satisfied");
    }
}
