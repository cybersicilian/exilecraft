package com.cybersicilian.exile_core.compat.bees;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.ByName;
import java.lang.invoke.MethodHandle;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Bee;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Vanilla bees join the genome (#811), against the real Complicated Bees ({@code -PwithBees}): a scooped vanilla bee
 * comes away as a princess and a drone of the common species, with genes, and is gone from the world (a catch).
 * Registered by {@link BeeRooms#tests}.
 */
@PrefixGameTestTemplate(false)
public final class WildBeesGameTest {
    private static final MethodHandle SPECIES_LOC = ByName.method("com.accbdd.complicated_bees.bees.GeneticHelper",
            "getSpeciesLoc", true, ResourceLocation.class, ItemStack.class);

    private WildBeesGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "exile_bees", timeoutTicks = 100)
    public static void aScoopedBeeIsAPrincessAndADrone(GameTestHelper h) {
        Bee bee = h.spawn(EntityType.BEE, new BlockPos(1, 2, 1));
        List<ItemStack> caught = WildBees.scoop(bee);
        if (caught.size() != 2) { h.fail("A scooped bee should give a princess and a drone, gave " + caught); return; }
        String[] kinds = {"princess", "drone"};
        for (int i = 0; i < 2; i++) {
            ItemStack s = caught.get(i);
            ResourceLocation item = BuiltInRegistries.ITEM.getKey(s.getItem());
            ResourceLocation species;
            try {
                species = (ResourceLocation) SPECIES_LOC.invoke(s);
            } catch (Throwable t) {
                h.fail("No species read from " + s + ": " + t);
                return;
            }
            if (!item.getPath().equals(kinds[i])) { h.fail("Expected a " + kinds[i] + ", got " + item); return; }
            if (!WildBees.SPECIES.equals(species)) { h.fail(kinds[i] + " should carry the common species' genes, has " + species); return; }
        }
        if (bee.isAlive()) h.fail("The scooped bee should be taken from the world");
        else h.succeed();
    }
}
