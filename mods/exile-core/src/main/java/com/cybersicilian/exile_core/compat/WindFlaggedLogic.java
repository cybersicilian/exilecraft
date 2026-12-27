package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.ExileCore;
import com.dtteam.dynamictrees.event.RegistryEvent;
import com.dtteam.dynamictrees.systems.growthlogic.ConiferLogic;
import com.dtteam.dynamictrees.systems.growthlogic.GrowthLogicKit;
import com.dtteam.dynamictrees.systems.growthlogic.GrowthLogicKitConfiguration;
import com.dtteam.dynamictrees.systems.growthlogic.context.DirectionManipulationContext;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;

/** A conifer whose branches stream east, the assumed prevailing Welkin wind (#3540). */
public final class WindFlaggedLogic extends ConiferLogic {
    private static final Direction LEEWARD = Direction.EAST;

    private WindFlaggedLogic() {
        super(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "wind_flagged"));
    }

    public static void setup(IEventBus bus) {
        bus.addListener(WindFlaggedLogic::registerGrowthKit);
    }

    private static void registerGrowthKit(RegistryEvent<?> event) {
        if (event.isEntryOfType(GrowthLogicKit.class)) {
            GrowthLogicKit.REGISTRY.register(new WindFlaggedLogic());
        }
    }

    @Override
    public int[] populateDirectionProbabilityMap(GrowthLogicKitConfiguration configuration,
                                                  DirectionManipulationContext context) {
        int[] weights = super.populateDirectionProbabilityMap(configuration, context);
        // Preserve conifer's no-branch steps and its prohibition on reversing the signal.
        int leeward = LEEWARD.ordinal();
        weights[leeward] *= 6;
        weights[LEEWARD.getOpposite().ordinal()] = 0;
        return weights;
    }
}
