package com.cybersicilian.exile_commons.world;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class LiveCaravanMapTest {
    @Test
    void cargoInTransitIsDirectionalAndExpiresWithoutBeingCountedAsStock() {
        var a = UUID.randomUUID();
        var b = UUID.randomUUID();
        var moving = List.of(new Caravans.Caravan(1, a, b, "grain", 12.5, 100, 300),
                new Caravans.Caravan(2, b, a, "grain", 5, 100, 300),
                new Caravans.Caravan(3, a, b, "grain", 0.75, 100, 300),
                new Caravans.Caravan(4, a, b, "tools", Double.NaN, 100, 300));
        var traffic = Caravans.traffic(165, 150, 100, moving);
        assertTrue(traffic.linked());
        assertEquals(3, traffic.loads().size());
        assertEquals(java.util.Map.of("grain", 132), traffic.inboundTenths(b));
        assertEquals(java.util.Map.of("grain", 50), traffic.inboundTenths(a));
        assertTrue(Caravans.traffic(166, 150, 100, moving).loads().isEmpty());
        assertTrue(Caravans.traffic(165, 300, 100, moving).inboundTenths(b).isEmpty());
    }

    @Test
    void positionsFollowGameTimeAndExpire(@TempDir Path logs) throws Exception {
        var a = UUID.randomUUID();
        var b = UUID.randomUUID();
        var moving = List.of(new Caravans.Caravan(1, a, b, "grain", 12.5, 100, 300),
                new Caravans.Caravan(2, b, a, "tools", 0, 0, 1000));
        var frame = LiveCaravanMap.capture(140, 150, 100, moving);
        assertEquals(List.of(new LiveCaravanMap.Cart(1, a, b, "grain", 12.5, .25)), frame.carts());
        assertTrue(LiveCaravanMap.capture(140, 99, 100, moving).carts().isEmpty());
        assertTrue(LiveCaravanMap.capture(140, 300, 100, moving).carts().isEmpty());
        frame.write(logs);
        Path file = logs.resolve("exilecraft-caravans.json");
        assertTrue(Files.readString(file).contains("\"cargo\":12.5"));
        var stale = LiveCaravanMap.capture(166, 151, 100, moving);
        assertFalse(stale.linked());
        stale.write(logs);
        assertFalse(Files.readString(file).contains("grain"));
    }
}
