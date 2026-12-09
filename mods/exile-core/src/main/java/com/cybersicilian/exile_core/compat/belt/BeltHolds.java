package com.cybersicilian.exile_core.compat.belt;

import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import java.util.function.Predicate;

/**
 * Belts that hold still (#2626): a Create belt whose cargo is elsewhere (handed with a Manifold line to the economy's
 * engine) neither moves nor takes items in while its chunk is loaded on its own, so nothing runs in two places and its
 * take-back replaces nothing that moved. Whoever hands belts installs the test ({@code ManifoldBelts} in Exile Compat);
 * the mixin on Create's belt inventory ({@code mixin/compat/create/BeltHoldMixin}) asks it. Server side only.
 */
public final class BeltHolds {
    private static volatile Predicate<BeltBlockEntity> held = b -> false;

    private BeltHolds() {}

    /** Installs the test of whether a belt's controller is held. */
    public static void install(Predicate<BeltBlockEntity> test) {
        held = test;
    }

    /** Whether {@code controller}'s belt holds still now; never on the client. */
    public static boolean held(BeltBlockEntity controller) {
        return controller.getLevel() != null && !controller.getLevel().isClientSide && held.test(controller);
    }
}
