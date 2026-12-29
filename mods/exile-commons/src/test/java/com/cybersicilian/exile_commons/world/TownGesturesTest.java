package com.cybersicilian.exile_commons.world;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_commons.town.Profession;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class TownGesturesTest {
    @Test void workIllustratesTheJobWithAvailableGoods() {
        var cook = Profession.defaults().get("cook");
        var meal = TownGestures.sample(cook, Optional::of, id -> fail("Tool instead of materials")).orElseThrow();
        assertEquals(List.of("grain", "meat"), meal.inputs());
        assertEquals("meals", meal.product());
        var limited = Map.of("meat", "pork", "meals", "stew");
        var example = TownGestures.sample(cook, id -> Optional.ofNullable(limited.get(id)), Optional::of).orElseThrow();
        assertEquals(List.of("pork"), example.inputs());
        assertEquals("stew", example.product());
    }

    @Test void aToolCanShowAJobWithoutInputsButCannotInventAProduct() {
        var farmer = Profession.defaults().get("farmer");
        var harvest = TownGestures.sample(farmer, Optional::of, id -> Optional.of(id + " tool")).orElseThrow();
        assertEquals(List.of("farmer tool"), harvest.inputs());
        assertEquals("grain", harvest.product());
        assertTrue(TownGestures.sample(farmer, id -> Optional.empty(), Optional::of).isEmpty());
        assertTrue(TownGestures.sample(null, Optional::of, Optional::of).isEmpty());
    }

    @Test void pointAtFeetToPassAndHandsForWorkEvenOnUnevenGround() {
        var body = new AABB(-0.3, 5, -0.3, 0.3, 6.8, 0.3);
        var eye = new Vec3(2, 6.3, 0);
        assertTrue(TownGestures.pointsLow(eye, new Vec3(0, 5.1, 0), body));
        assertFalse(TownGestures.pointsLow(eye, new Vec3(0, 6, 0), body));
        assertFalse(TownGestures.pointsLow(eye, new Vec3(0, 5.1, 2), body));
    }

    @Test void preferEitherSideThenAwayAndNeverBackThroughTheVisitor() {
        for (var dir : Direction.Plane.HORIZONTAL) {
            var steps = TownGestures.steps(dir.getStepX(), dir.getStepZ());
            assertEquals(3, steps.size());
            assertNotEquals(dir.getAxis(), steps.getFirst().getAxis());
            assertEquals(steps.getFirst().getOpposite(), steps.get(1));
            assertEquals(dir, steps.getLast());
        }
        assertTrue(TownGestures.steps(0, 0).isEmpty());
    }
}
