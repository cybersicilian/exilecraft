package io.github.stainlessstasis.manifold;

import io.github.stainlessstasis.manifold.factory_component.Payload;
import io.github.stainlessstasis.manifold.factory_component.Port;
import io.github.stainlessstasis.manifold.factory_component.producer.Producer;
import io.github.stainlessstasis.manifold.factory_power.GridEnergyBuffer;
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

    @Test
    void networksSumWattsAcrossProducersAndConsumers() {
        PowerGrid grid = new PowerGrid();
        GlobalPos burner = at(0), alternator = at(1), constructor = at(2), miner = at(3);
        grid.registerProducer(burner, 30_000);       // 30 kW
        grid.registerProducer(alternator, 60_000);   // 60 kW
        grid.registerConsumer(constructor, 40_000, null);
        grid.registerConsumer(miner, 50_000, null);  // 90 kW asked of 90 kW
        grid.addEdge(burner, alternator);
        grid.addEdge(alternator, constructor);
        grid.addEdge(constructor, miner);
        grid.tick();
        assertTrue(grid.isPowered(miner));

        grid.registerProducer(alternator, 59_999);
        grid.tick();
        assertFalse(grid.isPowered(miner), "one watt short unpowers the network");
    }

    @Test
    void feStorageCoversAShortfallAtTwoThousandWattsPerFePerTick() {
        PowerGrid grid = new PowerGrid();
        GridEnergyBuffer buffer = new GridEnergyBuffer(20_000, 1_000);
        GlobalPos edge = at(0), constructor = at(1);
        assertEquals(1_000, buffer.receiveEnergy(5_000, false), "FE in is capped per call");
        grid.registerStorage(edge, buffer);
        grid.registerConsumer(constructor, 40_000, null);
        grid.addEdge(edge, constructor);

        grid.tick();
        assertTrue(grid.isPowered(constructor));
        assertEquals(980, buffer.storedFe(), 1e-9, "40 kW for one tick is 20 FE");

        grid.tick(20);
        assertEquals(580, buffer.storedFe(), 1e-9, "a 20-tick step draws 400 FE");
    }

    @Test
    void anEmptyStoreCannotPowerAndASurplusFillsIt() {
        PowerGrid grid = new PowerGrid();
        GridEnergyBuffer buffer = new GridEnergyBuffer(20_000, 1_000);
        GlobalPos edge = at(0), generator = at(1), constructor = at(2);
        grid.registerStorage(edge, buffer);
        grid.registerConsumer(constructor, 40_000, null);
        grid.addEdge(edge, constructor);
        grid.tick();
        assertFalse(grid.isPowered(constructor));

        grid.registerProducer(generator, 100_000);
        grid.addEdge(generator, edge);
        grid.tick(20);
        assertTrue(grid.isPowered(constructor));
        assertEquals(600, buffer.storedFe(), 1e-9, "60 kW spare for a second is 600 FE");
        assertEquals(600, buffer.extractEnergy(5_000, false), "FE neighbours can pull it out");
    }

    @Test
    void twoStoresShareADrawByWhatEachHolds() {
        PowerGrid grid = new PowerGrid();
        GridEnergyBuffer full = new GridEnergyBuffer(20_000, 1_000), low = new GridEnergyBuffer(20_000, 1_000);
        full.setStoredFe(1_000);
        low.setStoredFe(10);
        GlobalPos a = at(0), b = at(1), load = at(2);
        grid.registerStorage(a, full);
        grid.registerStorage(b, low);
        grid.registerConsumer(load, 1_010_000, null); // 505 FE/t, half of what the two can give
        grid.addEdge(a, load);
        grid.addEdge(b, load);
        grid.tick();
        assertTrue(grid.isPowered(load));
        assertEquals(500, full.storedFe(), 1e-9);
        assertEquals(5, low.storedFe(), 1e-9);
    }
}
