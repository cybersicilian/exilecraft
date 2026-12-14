package com.cybersicilian.exile_wilderness.world.wayworks;

import static com.cybersicilian.exile_wilderness.world.wayworks.PieceFactory.*;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.FrontAndTop;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationContext;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationStub;
import net.minecraft.world.level.levelgen.structure.StructurePiece;

/** Retain Twilight's room pieces, conquest state and mob index. Wayworks
 * determines the anchor, constructs the root and expands its component tree. */
final class ForestPieces {
    private ForestPieces() {}
    private static final String LIB="twilightforest.world.components.structures.";

    static Optional<GenerationStub> layout(CustomLayouts.Profile p,GenerationContext ctx,Structure source) {
        var at=ctx.chunkPos();
        var rng=RandomSource.create(ctx.seed()+25117L*at.x+151121L*at.z);
        if (p.path().contains("hollow_tree") || p.path().equals("fallen_trunk"))
            return timber(ctx,source,p.path().equals("fallen_trunk"),rng);
        if (p.path().equals("camp")) {
            int x=at.getMinBlockX()+ctx.random().nextInt(16),z=at.getMinBlockZ()+ctx.random().nextInt(16);
            var pos=new BlockPos(x,surface(ctx,x,z,Heightmap.Types.WORLD_SURFACE_WG),z);
            var top=Rotation.getRandom(ctx.random()).rotate(Direction.SOUTH);
            var start=ResourceLocation.parse("twilightforest:camp/structure_start");
            return Optional.of(new GenerationStub(pos,builder->{
                var root=(StructurePiece)call(field(source,"structureTemplateDefinitions"),"initializeTemplateFromPool",
                        start,pos,FrontAndTop.fromFrontAndTop(Direction.UP,top),start.toString(),ctx,0,false);
                builder.addPiece(root);
                call(root,"addJigsaws",root,builder,ctx);
            }));
        }
        int shift=(boolean)field(source,"centerInChunk") ? 7 : 0;
        int x=at.getMinBlockX()+shift,z=at.getMinBlockZ()+shift;
        int y=(int)call(source,"adjustForTerrain",ctx,x,z);
        var root=(StructurePiece)call(source,"getFirstPiece",ctx,rng,at,x,y,z);
        if (root==null) return Optional.empty();
        return Optional.of(new GenerationStub(new BlockPos(x,y,z),builder->{
            builder.addPiece(root);
            if (type(LIB+"TwilightJigsawPiece").isInstance(root)) {
                call(root,"addJigsaws",root,builder,ctx);
                if (root.getClass().getSimpleName().equals("LichTowerFoyer"))
                    call(type(LIB+"lichtowerrevamp.LichYardBox"),"beginYard",root,ctx,builder);
            } else root.addChildren(root,builder,ctx.random());
        }));
    }

    private static Optional<GenerationStub> timber(GenerationContext ctx,Structure source,boolean fallen,RandomSource rng) {
        var at=ctx.chunkPos();
        if (fallen) rng=RandomSource.create(ctx.seed()+14413411L*at.x+43387781L*at.z);
        int x=at.getMinBlockX()+rng.nextInt(16),z=at.getMinBlockZ()+rng.nextInt(16);
        int y=surface(ctx,x,z,Heightmap.Types.WORLD_SURFACE_WG)-1;
        StructurePiece root;
        if (fallen) {
            var widths=(List<?>)field(source,"radiuses");
            int r=(int)widths.get(rng.nextInt(widths.size()));
            String key=r==(int)widths.getLast() ? "bigTrunkLength" : "length";
            int length=((IntProvider)field(source,key)).sample(rng);
            var direction=Direction.Plane.HORIZONTAL.getRandomDirection(rng);
            int diameter=2*r+1;
            var raw=BoundingBox.orientBox(x,y,z,0,0,0,diameter,diameter,length,direction);
            y=(int)call(source,"computeTargetY",ctx,raw,y,r);
            var box=BoundingBox.orientBox(x,y,z,0,0,0,diameter,diameter,length,direction);
            root=piece(LIB+"fallentrunk.FallenTrunkPiece",length,r,field(source,"log"),field(source,"chestLootTable"),
                    direction,box,rng.nextLong());
        } else {
            int h=Math.min(((IntProvider)field(source,"height")).sample(rng),ctx.heightAccessor().getMaxBuildHeight()-1-y);
            if (h<16 || (!(boolean)field(source,"allowInWater") && surface(ctx,x,z,Heightmap.Types.OCEAN_FLOOR_WG)<=y))
                return Optional.empty();
            int r=((IntProvider)field(source,"radius")).sample(rng);
            root=piece(LIB+"hollowtree.HollowTreeTrunk",h,r,bounds(new BlockPos(x,y,z),r+1,0,h),
                    field(source,"log"),field(source,"wood"),field(source,"root"),field(source,"leaves"),
                    field(source,"vine"),field(source,"bug"),field(source,"dungeonWood"),field(source,"dungeonAir"),
                    field(source,"dungeonLootBlock"),field(source,"dungeonLootTable"),field(source,"dungeonMonster"));
        }
        RandomSource branches=fallen ? rng : ctx.random();
        return Optional.of(new GenerationStub(new BlockPos(x,y,z),builder->{
            builder.addPiece(root);
            root.addChildren(root,builder,branches);
        }));
    }
}
