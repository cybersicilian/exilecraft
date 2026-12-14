package com.cybersicilian.exile_wilderness.world.wayworks;

import static com.cybersicilian.exile_wilderness.world.wayworks.PieceFactory.*;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.random.SimpleWeightedRandomList;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationContext;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationStub;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;

/** Natural sites use volume sections, not a rectangular template on a pad.
 * Retain the registered piece codecs for block state providers and entities. */
final class TerrainPieces {
    private TerrainPieces() {}
    private static final String CAVES="com.github.alexmodguy.alexscaves.server.level.structure.piece.";

    static Optional<GenerationStub> layout(CustomLayouts.Profile p,GenerationContext ctx,Structure source) {
        return switch (p.string("type","").split(":")[0]) {
            case "spawn" -> island(ctx,source);
            case "tconstruct" -> slime(ctx,source);
            case "aether" -> clouds(p,ctx,source);
            case "ae2" -> meteor(ctx);
            case "iceandfire" -> lair(p,ctx,source);
            case "alexscaves" -> cave(p,ctx,source);
            default -> throw new IllegalArgumentException(p.id().toString());
        };
    }

    private static Optional<GenerationStub> island(GenerationContext ctx,Structure source) {
        int sea=ctx.chunkGenerator().getSeaLevel();
        var center=ctx.chunkPos().getMiddleBlockPosition(sea);
        int r=(int)call(source,"getRadius",ctx),height=(int)call(source,"getIslandHeight",ctx);
        int beach=r*3/2,range=(beach+15)/16;
        long seed=ctx.seed()^center.asLong();
        var biome=field(source,"biomeHolder");
        return Optional.of(new GenerationStub(center,builder->{
            for (int i=-range;i<=range;i++) for (int j=-range;j<=range;j++) {
                if ((i*i+j*j)*256>(beach+16)*(beach+16)) continue;
                int x=center.getX()-8+16*i,z=center.getZ()-8+16*j;
                var clip=new BoundingBox(x,ctx.chunkGenerator().getMinY(),z,x+15,sea+height,z+15);
                builder.addPiece((StructurePiece)call(source,"getPiece",center,clip,height,r,beach,seed,biome));
            }
        }));
    }

    private static Optional<GenerationStub> slime(GenerationContext ctx,Structure source) {
        var random=ctx.random();
        var template=((SimpleWeightedRandomList<?>)field(source,"templates")).getRandomValue(random);
        if (template.isEmpty()) return Optional.empty();
        var rotation=Rotation.getRandom(random);
        int y=(int)call(field(source,"placement"),"getHeight",ctx.chunkPos(),ctx.chunkGenerator(),
                ctx.heightAccessor(),rotation,random,ctx.randomState());
        var pos=ctx.chunkPos().getMiddleBlockPosition(y);
        var mirror=Mirror.values()[random.nextInt(Mirror.values().length)];
        var tree=((SimpleWeightedRandomList<?>)field(source,"trees")).getRandomValue(random);
        Object plant=tree.isPresent() ? ((Holder<?>)tree.get()).value() : null;
        return Optional.of(new GenerationStub(center(ctx),b->b.addPiece(piece(
                "slimeknights.tconstruct.world.worldgen.islands.IslandPiece",ctx.structureTemplateManager(),
                source,template.get(),pos,plant,rotation,mirror))));
    }

    private static Optional<GenerationStub> clouds(CustomLayouts.Profile p,GenerationContext ctx,Structure source) {
        int y=ctx.chunkGenerator().getSeaLevel()+32+ctx.random().nextInt(p.number("rangeY",32));
        var center=ctx.chunkPos().getMiddleBlockPosition(y);
        return Optional.of(new GenerationStub(center,b->{
            var random=ctx.random();
            var groups=new LinkedHashMap<ChunkPos,Set<BlockPos>>();
            for (int i=0;i<p.number("size",3);i++) {
                var cloud=center.offset(random.nextInt(25)-12,random.nextInt(5)-2,random.nextInt(25)-12);
                int radius=6+random.nextInt(6);
                for (int x=-radius;x<=radius;x++) for (int z=-radius;z<=radius;z++) for (int h=-2;h<=2;h++) {
                    if (x*x+z*z+h*h*16>radius*radius+random.nextInt(9)) continue;
                    var pos=cloud.offset(x,h,z);
                    groups.computeIfAbsent(new ChunkPos(pos),ignored->new LinkedHashSet<>()).add(pos);
                }
            }
            var wind=Direction.Plane.HORIZONTAL.getRandomDirection(random);
            groups.forEach((at,blocks)->b.addPiece(piece("com.aetherteam.aether.world.structurepiece.LargeAercloudChunk",
                    blocks,field(source,"blocks"),new BoundingBox(at.getMinBlockX(),y-16,at.getMinBlockZ(),
                    at.getMaxBlockX(),y+16,at.getMaxBlockZ()),wind)));
        }));
    }

    private static Optional<GenerationStub> meteor(GenerationContext ctx) {
        if (ctx.random().nextBoolean()) return Optional.empty();
        var pos=center(ctx);
        var biome=ctx.biomeSource().getNoiseBiome(QuartPos.fromBlock(pos.getX()),QuartPos.fromBlock(pos.getY()),
                QuartPos.fromBlock(pos.getZ()),ctx.randomState().sampler());
        String lib="appeng.worldgen.meteorite.";
        return Optional.of(new GenerationStub(pos,b->{
            float radius=3+ctx.random().nextFloat()*6;
            var hit=pos.below((int)(radius/2));
            var fallout=call(type(lib+"fallout.FalloutMode"),"fromBiome",biome);
            var crater=call(type(lib+"CraterType"),"valueOf","NORMAL");
            b.addPiece(piece(lib+"MeteoriteStructurePiece",hit,radius,crater,fallout,false,false));
        }));
    }

    private static Optional<GenerationStub> lair(CustomLayouts.Profile p,GenerationContext ctx,Structure source) {
        var pos=center(ctx).below();
        boolean dragon=p.path().contains("_dragon_");
        if (dragon && (ctx.random().nextDouble()>=(double)call(source,"getGenerateChance")
                || !(boolean)call(source,"isFarEnoughFromSpawn",pos))) return Optional.empty();
        if (!p.path().equals("siren_island")
                && surface(ctx,pos.getX(),pos.getZ(),Heightmap.Types.OCEAN_FLOOR_WG)<=pos.getY()) return Optional.empty();
        return Optional.of(new GenerationStub(pos,b->{
            if (p.path().endsWith("_dragon_cave")) {
                int y=Math.min(pos.getY()-18,ctx.heightAccessor().getMinBuildHeight()+40+ctx.random().nextInt(30));
                long seed=ctx.random().nextLong();
                boolean male=ctx.random().nextBoolean();
                for (int i=-32;i<=32;i+=32) for (int j=-32;j<=32;j+=32) {
                    int x=pos.getX()+i,z=pos.getZ()+j;
                    var bb=new BoundingBox(x,y-12,z,x,y+12,z);
                    b.addPiece((StructurePiece)call(source,"createPiece",bb,male,new BlockPos(i,0,j),y,seed));
                }
            } else if (dragon) {
                b.addPiece((StructurePiece)call(source,"createPiece",bounds(pos,0,0,0),ctx.random().nextBoolean()));
            } else {
                String kind=switch (p.path()) {
                    case "cyclops_cave" -> "CyclopsCave";
                    case "hydra_cave" -> "HydraCave";
                    case "siren_island" -> "SirenIsland";
                    case "pixie_village" -> "PixieVillage";
                    default -> throw new IllegalArgumentException(p.path());
                };
                b.addPiece(piece("com.iafenvoy.iceandfire.world.structure."+kind+"Structure$"+kind+"Piece",
                        0,bounds(pos,0,0,0)));
            }
        }));
    }

    private static Optional<GenerationStub> cave(CustomLayouts.Profile p,GenerationContext ctx,Structure source) {
        var random=ctx.random();
        int x=ctx.chunkPos().getMinBlockX(),z=ctx.chunkPos().getMinBlockZ();
        int y=switch (p.path()) {
            case "acid_pit","cake_cave","dino_bowl","ferrocave","forlorn_canyon","ocean_trench" ->
                    (int)call(source,"getGenerateYHeight",random,x,z);
            case "abyssal_ruins" -> surface(ctx,x,z,Heightmap.Types.OCEAN_FLOOR_WG);
            case "volcano" -> -34;
            case "donut_arch","soda_bottle","gingerbread_town","licowitch_tower" -> -30;
            default -> -10;
        };
        var pos=new BlockPos(x,y,z);
        return Optional.of(new GenerationStub(pos,b->{
            switch (p.path()) {
                case "acid_pit","cake_cave","dino_bowl","ferrocave","forlorn_canyon","ocean_trench" ->
                        volume(ctx,source,pos,b);
                case "volcano" -> {
                    int r=30+random.nextInt(15),h=r+8+random.nextInt(5),n=(r+15)/16;
                    for (int i=-n;i<=n;i++) for (int j=-n;j<=n;j++)
                        b.addPiece(piece(CAVES+"VolcanoStructurePiece",pos,pos.offset(i*16,0,j*16),r,h));
                }
                case "donut_arch" -> {
                    var dir=Direction.Plane.HORIZONTAL.getRandomDirection(random);
                    int flavor=random.nextInt(3);
                    for (int i=-2;i<=2;i++) for (int j=-2;j<=2;j++)
                        b.addPiece(piece(CAVES+"DonutArchStructurePiece",pos,pos.relative(dir,16*i).above(16*j),
                                dir,32.0,flavor));
                }
                case "forlorn_bridge" -> {
                    var dir=Direction.Plane.HORIZONTAL.getRandomDirection(random);
                    int span=(int)field(source,"BRIDGE_SECTION_LENGTH");
                    for (int i=0;i<=4;i++) b.addPiece(piece(CAVES+"ForlornBridgeStructurePiece",
                            pos.relative(dir,span*(i-2)-span/2),i,4,dir));
                }
                default -> interiors(p,ctx,b,pos);
            }
        }));
    }

    private static void volume(GenerationContext ctx,Structure source,BlockPos pos,StructurePiecesBuilder b) {
        int height=(int)call(source,"getHeightRadius",ctx.random(),ctx.chunkGenerator().getSeaLevel());
        int width=(int)call(source,"getWidthRadius",ctx.random());
        int up=extent(ctx,source,pos,Direction.UP,height)+(int)call(source,"getYExpandUp");
        int down=extent(ctx,source,pos,Direction.DOWN,height)+(int)call(source,"getYExpandDown");
        int diameter=0;
        for (var dir : Direction.Plane.HORIZONTAL) diameter+=extent(ctx,source,pos.below(down-2),dir,width);
        diameter/=4;
        int h=(up+down)/2;
        int side=(diameter+47)/32+2,vertical=(int)call(source,"getHeightOverride",(h+47)/32);
        for (int x=-side;x<=side;x++) for (int z=-side;z<=side;z++) for (int y=-vertical;y<=vertical;y++) {
            var section=pos.offset(16*x,16*y,16*z);
            if (ctx.heightAccessor().isOutsideBuildHeight(section)) continue;
            b.addPiece((StructurePiece)call(source,"createPiece",section,pos,h,diameter,ctx.randomState()));
        }
    }

    private static int extent(GenerationContext ctx,Structure source,BlockPos pos,Direction dir,int range) {
        return (int)call(source,"biomeContinuesInDirectionFor",ctx.biomeSource(),ctx.randomState(),dir,pos,range);
    }

    private static void interiors(CustomLayouts.Profile p,GenerationContext ctx,StructurePiecesBuilder b,BlockPos at) {
        var random=ctx.random();
        var manager=ctx.structureTemplateManager();
        if (p.path().equals("gingerbread_town")) {
            b.addPiece(piece(CAVES+"GingerbreadHousePiece",manager,
                    ResourceLocation.parse("alexscaves:gingerbread_town_center"),at,Rotation.NONE));
            for (var dir : Direction.Plane.HORIZONTAL) {
                b.addPiece(piece(CAVES+"GingerbreadRoadPiece",manager,at.relative(dir,6),0,16,dir));
                var home=ResourceLocation.parse("alexscaves:gingerbread_house_"+random.nextInt(10));
                b.addPiece(piece(CAVES+"GingerbreadHousePiece",manager,home,at.relative(dir,23),Rotation.getRandom(random)));
            }
            return;
        }
        String kind=switch(p.path()) {
            case "abyssal_ruins" -> "AbyssalRuins";
            case "soda_bottle" -> "SodaBottle";
            case "licowitch_tower" -> "LicowitchTower";
            case "underground_cabin" -> "UndergroundCabin";
            default -> throw new IllegalArgumentException(p.path());
        };
        String suffix=switch(p.path()) {
            case "abyssal_ruins" -> "_"+random.nextInt(4);
            case "underground_cabin" -> "_"+random.nextInt(7);
            case "soda_bottle" -> random.nextBoolean() ? "_side" : "";
            default -> "";
        };
        b.addPiece(piece(CAVES+kind+"StructurePiece",manager,ResourceLocation.parse(p.id()+suffix),at,Rotation.getRandom(random)));
    }
}
