package com.cybersicilian.exile_wilderness.block.sea;

import static org.junit.jupiter.api.Assertions.assertEquals;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class DeepLineTraceTest {
    @Test void readsThroughSeamInOrder() {
        List<Integer> read = new ArrayList<>();
        var result = DeepLineTrace.scan(-18, -23, y -> { read.add(y); return DeepLineTrace.Cell.WATER; });
        assertEquals(List.of(-18, -19, -20, -21, -22, -23), read);
        assertEquals(new DeepLineTrace.Result(-23, DeepLineTrace.Cell.WATER), result);
    }

    @Test void solidStopsAboveFloor() {
        var result = DeepLineTrace.scan(0, -20, y -> y == -7 ? DeepLineTrace.Cell.SOLID : DeepLineTrace.Cell.WATER);
        assertEquals(new DeepLineTrace.Result(-6, DeepLineTrace.Cell.SOLID), result);
    }

    @Test void unloadedIsNotTreatedAsWaterOrFloor() {
        var result = DeepLineTrace.scan(-19, -25, y -> y == -21 ? DeepLineTrace.Cell.UNLOADED : DeepLineTrace.Cell.WATER);
        assertEquals(new DeepLineTrace.Result(-20, DeepLineTrace.Cell.UNLOADED), result);
    }

    @Test void blockedFirstCellKeepsPreviousEndpoint() {
        assertEquals(new DeepLineTrace.Result(0, DeepLineTrace.Cell.SOLID),
                DeepLineTrace.scan(-1, -5, y -> DeepLineTrace.Cell.SOLID));
    }
}
