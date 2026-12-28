package com.cybersicilian.exile_core.client.motion;

import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.Nullable;

/**
 * A panel block's model that gives the chunk mesh no quads while the block is swinging, so only
 * {@link SwingRenderer}'s turning copy shows. The mesh builders (vanilla's and Sodium's) ask
 * {@link #getModelData(BlockAndTintGetter, BlockPos, BlockState, ModelData)} per block with its position, which is
 * where the swing is looked up. Everything else is the wrapped model's, and {@link ModelData#EMPTY} (what the swing
 * renderer passes) always gets the real quads.
 */
final class HiddenWhileSwinging extends BakedModelWrapper<BakedModel> {
    static final ModelProperty<Boolean> HIDDEN = new ModelProperty<>();
    private static final ModelData HIDDEN_ONLY = ModelData.EMPTY.derive().with(HIDDEN, true).build();

    private HiddenWhileSwinging(BakedModel original) {
        super(original);
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        ModelData base = super.getModelData(level, pos, state, data);
        if (!Swings.hides(pos, state)) return base;
        return base == ModelData.EMPTY ? HIDDEN_ONLY : base.derive().with(HIDDEN, true).build();
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand, ModelData data,
            @Nullable RenderType renderType) {
        if (Boolean.TRUE.equals(data.get(HIDDEN))) return List.of();
        return super.getQuads(state, side, rand, data, renderType);
    }

    /** Swings could move this block, so its models are wrapped (block entities animate themselves). */
    static boolean canSwing(Block block) {
        return (block instanceof DoorBlock || block instanceof TrapDoorBlock || block instanceof FenceGateBlock)
                && !(block instanceof EntityBlock);
    }

    /**
     * One model as it is baked: wrapped when its block can swing, else returned as it is. The lazy path, for ModernFix's
     * dynamic resources ({@link SwingModelsOnDemand}); {@link #wrap} is the eager path for a game that bakes everything.
     */
    static BakedModel wrapIfSwinging(ModelResourceLocation key, BakedModel model) {
        if (model == null || model instanceof HiddenWhileSwinging || ModelResourceLocation.INVENTORY_VARIANT.equals(key.variant())) return model;
        Block block = BuiltInRegistries.BLOCK.getOptional(key.id()).orElse(null);
        return block != null && canSwing(block) ? new HiddenWhileSwinging(model) : model;
    }

    /**
     * Wraps every state model of every block that can swing; tags are not loaded yet, so the tag is checked later.
     * Skipped under ModernFix's dynamic resources, whose event map bakes and pins each model it is asked for: with every
     * door, trapdoor and gate of every wood at 32 to 64 states, that pinned a few hundred thousand models (#1047). There
     * {@link SwingModelsOnDemand} wraps each one as it is baked instead.
     */
    static void wrap(ModelEvent.ModifyBakingResult e) {
        Map<ModelResourceLocation, BakedModel> models = e.getModels();
        if (models.getClass().getName().startsWith("org.embeddedt.modernfix.")) return;
        for (Block block : BuiltInRegistries.BLOCK) {
            if (!canSwing(block)) continue;
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                ModelResourceLocation key = BlockModelShaper.stateToModelLocation(state);
                BakedModel model = models.get(key);
                if (model != null && !(model instanceof HiddenWhileSwinging)) models.put(key, new HiddenWhileSwinging(model));
            }
        }
    }
}
