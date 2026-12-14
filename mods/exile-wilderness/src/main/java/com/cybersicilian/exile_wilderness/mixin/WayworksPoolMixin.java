package com.cybersicilian.exile_wilderness.mixin;

import com.cybersicilian.exile_wilderness.world.wayworks.StructureStarts;
import com.cybersicilian.exile_wilderness.world.wayworks.ConnectedPlan;
import net.minecraft.world.level.levelgen.structure.pools.DimensionPadding;
import com.cybersicilian.exile_wilderness.world.wayworks.DirectPlan;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.heightproviders.HeightProvider;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.pools.alias.PoolAliasBinding;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Replace just the layout step. Generation, prediction and locate all pass
 * here, with the original structure and its biome and start vetoes intact. */
@Mixin(JigsawStructure.class)
public abstract class WayworksPoolMixin implements DirectPlan.Source {
    @Shadow @Final private Holder<StructureTemplatePool> startPool;
    @Shadow @Final private Optional<ResourceLocation> startJigsawName;
    @Shadow @Final private int maxDepth;
    @Shadow @Final private HeightProvider startHeight;
    @Shadow @Final private Optional<Heightmap.Types> projectStartToHeightmap;
    @Shadow @Final private List<PoolAliasBinding> poolAliases;
    @Shadow @Final private LiquidSettings liquidSettings;
    @Shadow @Final private boolean useExpansionHack;
    @Shadow @Final private int maxDistanceFromCenter;
    @Shadow @Final private DimensionPadding dimensionPadding;

    @Override
    public boolean wayworks$direct(StructureTemplateManager manager) {
        return maxDepth>0 && startJigsawName.isEmpty() && poolAliases.isEmpty()
                && !Boolean.getBoolean("exile.wayworks.nativePools")
                && DirectPlan.supported(startPool.value(),manager);
    }

    @Inject(method="findGenerationPoint",at=@At("HEAD"),cancellable=true)
    private void wayworks$start(Structure.GenerationContext ctx,
            CallbackInfoReturnable<Optional<Structure.GenerationStub>> result) {
        if (!StructureStarts.enabled(ctx.chunkGenerator(),ctx.structureTemplateManager())
                || Boolean.getBoolean("exile.wayworks.nativePools")) return;
        if (wayworks$direct(ctx.structureTemplateManager())) {
            result.setReturnValue(DirectPlan.start(ctx,startPool.value(),startHeight,projectStartToHeightmap,liquidSettings));
        } else {
            var plan=new ConnectedPlan(startPool,startJigsawName,maxDepth,startHeight,projectStartToHeightmap,
                    useExpansionHack,maxDistanceFromCenter,poolAliases,dimensionPadding,liquidSettings);
            result.setReturnValue(plan.start(ctx));
        }
    }
}
