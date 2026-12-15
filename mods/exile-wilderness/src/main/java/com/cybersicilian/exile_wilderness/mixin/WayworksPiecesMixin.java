package com.cybersicilian.exile_wilderness.mixin;

import com.cybersicilian.exile_wilderness.world.wayworks.PiecePlan;
import com.cybersicilian.exile_wilderness.world.wayworks.StructureStarts;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.Iterator;
import java.util.List;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(StructureStart.class)
public abstract class WayworksPiecesMixin {
    @Unique private volatile PiecePlan<StructurePiece> wayworks$pieces;

    @WrapOperation(method="placeInChunk",at=@At(value="INVOKE",target="Ljava/util/List;iterator()Ljava/util/Iterator;"))
    private Iterator<StructurePiece> wayworks$localPieces(List<StructurePiece> pieces,
            Operation<Iterator<StructurePiece>> original, @Local(argsOnly=true) WorldGenLevel level,
            @Local(argsOnly=true) ChunkGenerator generator, @Local(argsOnly=true) BoundingBox clip) {
        int x=clip.minX()>>4, z=clip.minZ()>>4;
        if (pieces.size()<8 || x!=(clip.maxX()>>4) || z!=(clip.maxZ()>>4)
                || !StructureStarts.enabled(generator,level.getLevel().getServer().getStructureManager()))
            return original.call(pieces);
        var plan=wayworks$pieces;
        if (plan==null) {
            wayworks$pieces=plan=new PiecePlan<>(pieces,piece->{
                // Pool pieces finish moving during layout. Modded subclasses and
                // non-pool pieces can still adjust themselves in postProcess.
                if (piece.getClass()!=PoolElementStructurePiece.class) return null;
                var b=piece.getBoundingBox();
                return new PiecePlan.Footprint(b.minX()>>4,b.minZ()>>4,b.maxX()>>4,b.maxZ()>>4);
            });
        }
        return original.call(plan.at(x,z));
    }
}
