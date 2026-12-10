package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.pollution.GasAir;
import com.cybersicilian.exile_core.pollution.PollutionService;
import com.simibubi.create.api.effect.OpenPipeEffectHandler;
import net.minecraft.core.BlockPos;

/**
 * A gas pumped out of an open pipe's end goes into the region's air (#954): every gas ({@link GasAir#gas}) that has a
 * block gets Create's open-pipe effect, which hands each fill to {@link PollutionService#vent} at the pipe's mouth.
 * Gases with a block (ChemLib's) keep Create's own flow, the effect only watching what goes out; a gas with no block is
 * left to Create, since an effect would throttle its venting to a millibucket a fill. Venting raw costs more air than
 * burning the same gas in a flare stack ({@link FlareStackSmoke}).
 */
final class GasVentPipes {
    private static final OpenPipeEffectHandler VENT = (level, area, fluid) -> {
        if (!level.isClientSide()) PollutionService.INSTANCE.vent(level, BlockPos.containing(area.getCenter()), fluid);
    };

    private GasVentPipes() {}

    static void init() {
        OpenPipeEffectHandler.REGISTRY.registerProvider(fluid ->
                GasAir.INSTANCE.gas(fluid) && !fluid.defaultFluidState().createLegacyBlock().isAir() ? VENT : null);
    }
}
