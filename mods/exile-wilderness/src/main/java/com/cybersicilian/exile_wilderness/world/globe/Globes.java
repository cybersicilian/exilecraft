package com.cybersicilian.exile_wilderness.world.globe;

import com.cybersicilian.exile.rules.world.SurfaceMetric;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.rings.RingInstaller;
import com.cybersicilian.exile_wilderness.world.sea.BoundarySea;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Placing things on the ball (#1617, docs/globe.md § Generated on the sphere): which sphere each dimension's map
 * stands for, the {@code exile_wilderness:globe_density} placement modifier for counted features, the
 * {@code exile_wilderness:globe_spread} structure placement for sets on a spacing grid (and {@link GlobeThinned} for
 * sets on other mods' placement types), and the ground metric roads
 * and town links measure with ({@code ExileServices.surface}).
 */
public final class Globes {
    static final DeferredRegister<PlacementModifierType<?>> MODIFIERS =
            DeferredRegister.create(Registries.PLACEMENT_MODIFIER_TYPE, ExileWilderness.MODID);
    static final DeferredRegister<StructurePlacementType<?>> PLACEMENTS =
            DeferredRegister.create(Registries.STRUCTURE_PLACEMENT, ExileWilderness.MODID);

    public static final DeferredHolder<PlacementModifierType<?>, PlacementModifierType<GlobeDensityFilter>> DENSITY =
            MODIFIERS.register("globe_density", () -> () -> GlobeDensityFilter.CODEC);
    public static final DeferredHolder<StructurePlacementType<?>, StructurePlacementType<GlobeSpreadPlacement>> SPREAD =
            PLACEMENTS.register("globe_spread", () -> () -> GlobeSpreadPlacement.CODEC);

    private Globes() {
    }

    public static void register(IEventBus modBus) {
        MODIFIERS.register(modBus);
        PLACEMENTS.register(modBus);
        GlobeThinned.register(); // sets on other mods' placement types, thinned by the tag (#1628)
        ExileServices.installSurfaces(Globes::metric);
        // The globe's crossings past a dimension's own guard (MineTorio's biter world, the hive), heard last.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, EntityTravelToDimensionEvent.class,
                DeliberateTravel::onTravel);
    }

    /**
     * The radius of the sphere a dimension's map stands for, in blocks; 0 for flat ground. The overworld's is
     * {@code boundary_sea.sphere_radius} in rings/overworld.json (through {@link BoundarySea}), once the overworld has
     * loaded; the lower layers stay flat until they get spheres of their own (#1618).
     */
    public static double radius(ResourceKey<Level> dimension) {
        if (dimension != Level.OVERWORLD) {
            return 0;
        }
        BoundarySea sea = RingInstaller.sea();
        return sea.on() ? sea.sphere() : 0;
    }

    /** The ground a dimension's map stands for, by its id: the sphere's for the overworld, else flat. */
    static SurfaceMetric metric(String dimension) {
        double r = Level.OVERWORLD.location().toString().equals(dimension) ? radius(Level.OVERWORLD) : 0;
        return r > 0 ? new GlobeMetric(r) : SurfaceMetric.FLAT;
    }
}
