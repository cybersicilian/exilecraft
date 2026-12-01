package io.github.stainlessstasis.manifold;

import io.github.stainlessstasis.manifold.factory.FactoryNetwork;
import io.github.stainlessstasis.manifold.factory_component.Payload;
import io.github.stainlessstasis.manifold.factory_component.machine.Machine;
import io.github.stainlessstasis.manifold.factory_component.machine.MachinePace;
import io.github.stainlessstasis.manifold.recipe.MachineRecipe;
import io.github.stainlessstasis.manifold.recipe.RecipeIngredient;
import io.github.stainlessstasis.manifold.util.Scheduler;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** A machine's pace (#1266, Engineering's machine speed): a craft takes the recipe's time over {@code 1 + pace}. */
class MachinePaceTest {
    private static final ResourceLocation ORE = ResourceLocation.withDefaultNamespace("raw_iron");
    private static final ResourceLocation INGOT = ResourceLocation.withDefaultNamespace("iron_ingot");

    @Test
    void ticksShrinkByThePaceAndNeverReachZero() {
        assertEquals(100, MachinePace.ticks(100, 0));
        assertEquals(83, MachinePace.ticks(100, 0.2));
        assertEquals(50, MachinePace.ticks(100, 1));
        assertEquals(1, MachinePace.ticks(1, 0.2));
        assertEquals(100, MachinePace.ticks(100, -0.5), "a negative pace never slows a machine");
    }

    @Test
    void aPacedMachineFinishesItsCraftSooner() {
        assertEquals(100, finishTick(0));
        assertEquals(83, finishTick(0.2));
    }

    /** The tick a 100-tick craft started at tick 0 completes, at {@code pace}. */
    private static long finishTick(double pace) {
        Scheduler scheduler = new Scheduler();
        MachineRecipe smelt = new MachineRecipe(Manifold.id("test_smelt"), Manifold.id("test_machine"),
                List.of(new RecipeIngredient(ORE, 1)), List.of(new RecipeIngredient(INGOT, 1)), 100);
        Machine machine = new Machine(smelt, scheduler, List.of(FactoryNetwork.NO_OP_PORT));
        machine.setPace(pace);
        machine.inputPort(0).accept(new Payload(ORE, 1));
        for (long tick = 1; tick <= 200; tick++) {
            scheduler.tick(tick);
            if (machine.getOutputAmount(0) > 0) return tick;
        }
        return -1;
    }
}
