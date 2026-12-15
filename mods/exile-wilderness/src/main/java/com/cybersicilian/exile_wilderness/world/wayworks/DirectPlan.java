package com.cybersicilian.exile_wilderness.world.wayworks;

import com.cybersicilian.exile_core.mixin.world.TemplateAccess;
import com.cybersicilian.exile_wilderness.mixin.PoolAccess;
import com.cybersicilian.exile_wilderness.mixin.SingleTemplateAccess;
import com.google.common.collect.MapMaker;
import java.util.Optional;
import java.util.concurrent.ConcurrentMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldGenerationContext;
import net.minecraft.world.level.levelgen.heightproviders.HeightProvider;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationContext;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationStub;
import net.minecraft.world.level.levelgen.structure.pools.EmptyPoolElement;
import net.minecraft.world.level.levelgen.structure.pools.LegacySinglePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/** Import a weighted pool as an atomic Wayworks plan only when every possible
 * draw has no children. Leave connector graphs and custom element behavior
 * intact. Eligibility must consume none of the start's random stream. */
public final class DirectPlan {
    public interface Source {
        boolean wayworks$direct(StructureTemplateManager manager);
    }

    private static final ConcurrentMap<StructureTemplate,Boolean> TERMINAL = new MapMaker().weakKeys().makeMap();
    private DirectPlan() {}

    public static boolean supported(StructureTemplatePool pool, StructureTemplateManager manager) {
        if (pool.getClass()!=StructureTemplatePool.class || pool.size()==0 || pool.size()>64) return false;
        StructurePoolElement previous=null;
        for (var element : ((PoolAccess)pool).wayworks$weighted()) {
            if (element==previous || element==EmptyPoolElement.INSTANCE) continue;
            previous=element;
            if (element.getClass()!=SinglePoolElement.class && element.getClass()!=LegacySinglePoolElement.class) return false;
            // Resolve resource-backed templates on each check. Reload replaces
            // their identities. Never cache the answer by pool name alone.
            var name=((SingleTemplateAccess)element).wayworks$template().left();
            if (name.isEmpty()) return false;
            var template=manager.get(name.get()).orElse(null);
            if (template==null || !TERMINAL.computeIfAbsent(template,DirectPlan::terminal)) return false;
        }
        return previous!=null;
    }

    private static boolean terminal(StructureTemplate template) {
        var palettes=((TemplateAccess)template).exileCore$palettes();
        if (palettes.isEmpty()) return false;
        for (var palette : palettes) {
            if (palette.blocks().isEmpty()) return false;
            for (var cell : palette.blocks()) if (cell.state().is(Blocks.JIGSAW)) return false;
        }
        return true;
    }

    /** Keep height, rotation and weight draws in codec order. Returning the
     * original piece type preserves processors, fluids, data markers, finds
     * and save compatibility. No connector queue or voxel subtraction. */
    public static Optional<GenerationStub> start(GenerationContext ctx, StructureTemplatePool pool,
            HeightProvider height, Optional<Heightmap.Types> projection, LiquidSettings liquid) {
        var generator=ctx.chunkGenerator();
        int y=height.sample(ctx.random(),new WorldGenerationContext(generator,ctx.heightAccessor()));
        var rotation=Rotation.getRandom(ctx.random());
        var element=pool.getRandomTemplate(ctx.random());
        if (element==EmptyPoolElement.INSTANCE) return Optional.empty();
        var anchor=new BlockPos(ctx.chunkPos().getMinBlockX(),y,ctx.chunkPos().getMinBlockZ());
        var manager=ctx.structureTemplateManager();
        var bounds=element.getBoundingBox(manager,anchor,rotation);
        // Jigsaw centres truncate toward zero, including west of the origin.
        int x=(bounds.minX()+bounds.maxX())/2;
        int z=(bounds.minZ()+bounds.maxZ())/2;
        if (projection.isPresent()) y+=generator.getFirstFreeHeight(x,z,projection.get(),ctx.heightAccessor(),ctx.randomState());
        var piece=new PoolElementStructurePiece(manager,element,anchor,element.getGroundLevelDelta(),rotation,bounds,liquid);
        piece.move(0,y-bounds.minY()-piece.getGroundLevelDelta(),0);
        return Optional.of(new GenerationStub(new BlockPos(x,y,z),builder->builder.addPiece(piece)));
    }
}
