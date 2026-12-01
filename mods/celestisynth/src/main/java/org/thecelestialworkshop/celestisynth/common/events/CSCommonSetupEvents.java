package org.thecelestialworkshop.celestisynth.common.events;

import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.brewing.BrewingRecipe;
import net.neoforged.neoforge.event.brewing.RegisterBrewingRecipesEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import org.thecelestialworkshop.celestisynth.common.entity.mob.misc.RainfallTurret;
import org.thecelestialworkshop.celestisynth.common.entity.mob.misc.StarMonolith;
import org.thecelestialworkshop.celestisynth.common.entity.mob.natural.Traverser;
import org.thecelestialworkshop.celestisynth.common.entity.mob.natural.Veilguard;
import org.thecelestialworkshop.celestisynth.common.registry.CSEntityTypes;
import org.thecelestialworkshop.celestisynth.common.registry.CSItems;

/**
 * Setup listeners. Upstream's datagen (gather-data providers and the worldgen bootstrap) is not ported: its output
 * ships as data under {@code src/main/resources}. Upstream's custom registries (visuals, player animations) are fixed
 * tables in the port.
 */
public class CSCommonSetupEvents {

    /** Game-bus setup listeners (none left; kept for upstream's structure). */
    public static class CSForgeSetupEvents {
        @SubscribeEvent
        public static void onRegisterBrewingRecipes(RegisterBrewingRecipesEvent event) {
            event.getBuilder().addRecipe(new BrewingRecipe(Ingredient.of(Items.PHANTOM_MEMBRANE), Ingredient.of(CSItems.LUNAR_SCRAP.get()), new ItemStack(CSItems.STARSTRUCK_SCRAP.get())));
            event.getBuilder().addRecipe(new BrewingRecipe(Ingredient.of(Items.PHANTOM_MEMBRANE), Ingredient.of(Items.FEATHER), new ItemStack(CSItems.STARSTRUCK_FEATHER.get())));
        }
    }

    public static class CSModSetupEvents {
        @SubscribeEvent
        public static void onSpawnPlacementRegisterEvent(RegisterSpawnPlacementsEvent event) {
            event.register(CSEntityTypes.STAR_MONOLITH.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    StarMonolith::canSpawn, RegisterSpawnPlacementsEvent.Operation.OR);
        }

        @SubscribeEvent
        public static void onEntityAttributeCreationEvent(EntityAttributeCreationEvent event) {
            event.put(CSEntityTypes.RAINFALL_TURRET.get(), RainfallTurret.createAttributes().build());
            event.put(CSEntityTypes.STAR_MONOLITH.get(), StarMonolith.createAttributes().build());
            event.put(CSEntityTypes.TRAVERSER.get(), Traverser.createAttributes().build());
            event.put(CSEntityTypes.VEILGUARD.get(), Veilguard.createAttributes().build());
        }
    }
}
