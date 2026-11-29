package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile.rules.FireRules;
import com.cybersicilian.exile_core.food.campfire.CampfireStage;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Campfire burn stages ({@link CampfireStage}): adds the {@code burn} property (0 to 6, default 0, laid) to vanilla's
 * campfire, and makes its light follow the stage: roaring 15, steady 13, low embers 10, dying 6. The light only ever
 * comes down from vanilla's (a soul campfire stays at most 10), so the chunk's light-source scan, which reads the
 * state's own light, still finds every lit fire. Common side: the property must exist on both sides.
 *
 * <p>The mixin extends {@link BaseEntityBlock} (CampfireBlock's superclass) so the light override is a plain
 * override of NeoForge's {@code IBlockExtension#getLightEmission(BlockState, BlockGetter, BlockPos)}, which
 * NeoForge's light engine calls.
 */
@Mixin(CampfireBlock.class)
abstract class CampfireStageMixin extends BaseEntityBlock {
    protected CampfireStageMixin(Properties properties) {
        super(properties);
    }

    @Inject(method = "createBlockStateDefinition", at = @At("TAIL"))
    private void exile$burnStage(StateDefinition.Builder<Block, BlockState> builder, CallbackInfo ci) {
        builder.add(CampfireStage.BURN);
    }

    @Override
    public int getLightEmission(BlockState state, BlockGetter level, BlockPos pos) {
        int base = state.getLightEmission();
        if (base <= 0 || !state.hasProperty(CampfireStage.BURN)) return base;
        int stage = state.getValue(CampfireStage.BURN);
        // A lit fire whose stage hasn't been set yet (lit this tick, or generated lit) keeps vanilla's light.
        if (!FireRules.isLitStage(stage)) return base;
        return Math.min(base, FireRules.stageLight(stage));
    }
}
