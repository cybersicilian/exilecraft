package com.cybersicilian.exile_wilderness.world.wayworks;

import static com.cybersicilian.exile_wilderness.world.wayworks.PieceFactory.*;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationContext;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationStub;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool.Projection;
import net.minecraft.world.level.levelgen.structure.structures.NetherFortressPieces;
import net.minecraft.world.level.levelgen.structure.structures.NetherFossilPieces;
import net.minecraft.world.level.levelgen.structure.structures.ShipwreckPieces;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;

/** Standalone starts. Each template with data markers gets its own piece
 * type so the mod can still place the corresponding encounter. */
final class SitePieces {
    private SitePieces() {}
    private static final String SPECIES="com.ninni.species.server.structure.";
    private static final String MOWZIE="com.bobmowzie.mowziesmobs.server.world.feature.structure.";
    private static final String VAMPIRE="de.teamlapen.vampirism.world.gen.structure.";
    private static final String FISH="com.stevekung.fishofthieves.structure.";
    private static final List<String> DIG=List.of("bigger","crippler","extender","grinner","gripper","lilypadder",
            "loser","shimmer_shell","shimmer_tail","stroker","trampler","tremor","zipper");
    private static final List<String> WRECKS=List.of("with_mast","rightsideup_full","sideways_full","upsidedown_full",
            "rightsideup_backhalf","sideways_fronthalf","with_mast_degraded","rightsideup_full_degraded");

    static Optional<GenerationStub> layout(CustomLayouts.Profile p,GenerationContext ctx) {
        if (p.path().equals("bridge")) return bridge(ctx);
        var ground=center(ctx);
        int y=switch (p.path()) {
            case "seapost","shipwreck" -> ctx.chunkGenerator().getSeaLevel();
            case "nether_fossil","nether_horned_statue" -> cavern(ctx,ground,true);
            case "underground_horned_statue","wrought_chamber","spectralibur_chamber" -> cavern(ctx,ground,false);
            case "spider_dungeon" -> Math.min(ground.getY()-12,70+ctx.random().nextInt(2));
            case "fortress" -> 64;
            default -> ground.getY();
        };
        if (y<=ctx.heightAccessor().getMinBuildHeight() || y>=ctx.heightAccessor().getMaxBuildHeight()) return Optional.empty();
        var at=new BlockPos(ground.getX(),y,ground.getZ());
        return Optional.of(new GenerationStub(at,b->place(p,ctx,b,at)));
    }

    private static int cavern(GenerationContext ctx,BlockPos pos,boolean nether) {
        var column=ctx.chunkGenerator().getBaseColumn(pos.getX(),pos.getZ(),ctx.heightAccessor(),ctx.randomState());
        int min=ctx.heightAccessor().getMinBuildHeight(),low=nether ? ctx.chunkGenerator().getSeaLevel() : min+8;
        int high=nether ? Math.min(118,ctx.heightAccessor().getMaxBuildHeight()-6) : pos.getY()-12;
        for (int y=high;y>low;y--) {
            if (!column.getBlock(y-1).isSolid()) continue;
            boolean clear=true;
            for (int j=0;j<5;j++) if (!column.getBlock(y+j).isAir()) clear=false;
            if (clear) return y;
        }
        return min;
    }

    private static void place(CustomLayouts.Profile p,GenerationContext ctx,StructurePiecesBuilder b,BlockPos pos) {
        var tm=ctx.structureTemplateManager();
        var random=ctx.random();
        var rot=Rotation.getRandom(random);
        switch (p.path()) {
            case "fortress" -> {
                var root=new NetherFortressPieces.StartPiece(random,pos.getX()-6,pos.getZ()-6);
                b.addPiece(root);
                root.addChildren(root,b,random);
                while (!root.pendingChildren.isEmpty())
                    root.pendingChildren.remove(random.nextInt(root.pendingChildren.size())).addChildren(root,b,random);
                b.moveInsideHeights(random,48,70);
            }
            case "nether_fossil" -> b.addPiece(new NetherFossilPieces.NetherFossilPiece(tm,
                    ResourceLocation.withDefaultNamespace("nether_fossils/fossil_"+(1+random.nextInt(14))),pos,rot));
            case "shipwreck" -> b.addPiece(new ShipwreckPieces.ShipwreckPiece(tm,
                    ResourceLocation.withDefaultNamespace("shipwreck/"+WRECKS.get(random.nextInt(WRECKS.size()))),pos,rot,
                    p.flag("is_beached")));
            case "spider_dungeon" -> {
                var root=piece("com.yungnickyoung.minecraft.betterdungeons.world.structure.spider_dungeon.piece.SpiderDungeonBigTunnelPiece",pos);
                b.addPiece(root);
                root.addChildren(root,b,random);
            }
            case "guardian_fruit_tree" -> b.addPiece(piece(FISH+"GuardianFruitTreePiece",tm,pos,
                    ResourceLocation.parse(p.id()+"_"+(random.nextInt(5)+1)),rot,Mirror.NONE,BlockPos.ZERO,
                    p.data().get("fruit_chance").getAsFloat()));
            case "seapost" -> {
                String post=FISH+"SeapostPieces$SeapostPiece";
                b.addPiece(piece(post,tm,p.id(),pos,rot,8));
                b.addPiece(piece(post,tm,ResourceLocation.parse(p.id()+"_base"),pos.below(),rot,0));
            }
            case "weapon_shop" -> b.addPiece(piece("willatendo.fossilslegacy.server.structure.piece.WeaponShopPieces$WeaponShopPiece",
                    tm,p.id(),pos,rot));
            case "ectoplasmic_melon_field" -> b.addPiece(piece("net.v_black_cat.goetydelight.structures.EctoplasmicMelonFieldPiece",
                    tm,pos,random.nextInt(4)));
            case "frostmaw_spawn" -> b.addPiece(piece(MOWZIE+"FrostmawPieces$FrostmawPiece",tm,p.id(),pos,rot));
            case "wrought_chamber" -> b.addPiece(piece(MOWZIE+"WroughtnautChamberPieces$Piece",tm,
                    ResourceLocation.parse("mowziesmobs:wroughtnaut_chamber"),pos,rot));
            case "umvuthana_grove" -> {
                String grove=MOWZIE+"UmvuthanaGrovePieces$";
                b.addPiece(piece(grove+"FirepitPiece",tm,rot,pos));
                for (int i=0;i<4;i++) {
                    var turn=rot.getRotated(Rotation.values()[i]);
                    var point=pos.relative(turn.rotate(Direction.NORTH),13);
                    String name=i==0 ? "umvuthi_throne" : "umvuthana_platform_"+(1+random.nextInt(2));
                    var loc=ResourceLocation.parse("mowziesmobs:umvuthana/"+name);
                    b.addPiece(piece(grove+"Piece",tm,loc,turn,point));
                }
            }
            case "libra" -> b.addPiece(piece(SPECIES+"LibraGenerator$Piece",tm,p.id(),pos,rot));
            case "paleontology_dig_site" -> b.addPiece(piece(SPECIES+"PaleontologyDigSiteGenerator$Piece",tm,
                    ResourceLocation.parse(p.id()+"/dig_site_"+DIG.get(random.nextInt(DIG.size()))),pos,rot));
            case "wraptor_coop" -> b.addPiece(piece(SPECIES+"WraptorCoopGenerator$Piece",tm,
                    ResourceLocation.parse(p.id()+"/coop"+(1+random.nextInt(5))),pos,rot));
            case "spectralibur_chamber" -> b.addPiece(piece(SPECIES+"SpectraliburChamberGenerator$Piece",tm,p.id(),pos));
            case "vampire_altar" -> b.addPiece(piece(VAMPIRE+"vampirealtar.VampireAltarPieces$VampireAltarPiece",tm,
                    ResourceLocation.parse("vampirism:altar_"+(random.nextBoolean() ? "big" : "small")
                            +(random.nextBoolean() ? "_old" : "")),pos));
            case "vampire_hut" -> b.addPiece(piece(VAMPIRE+"vampirehut.VampireHutPieces$VampireHutPiece",tm,p.id(),pos,rot));
            case "mother" -> b.addPiece(piece(VAMPIRE+"mother.MotherPiece",random,pos.getX(),pos.getZ()));
            case "hunter_camp" -> {
                String camp=VAMPIRE+"huntercamp.HunterCampPieces$";
                b.addPiece(piece(camp+"Fireplace",random,pos));
                for (var dir : Direction.Plane.HORIZONTAL) {
                    var pt=pos.relative(dir,7);
                    int floor=surface(ctx,pt.getX(),pt.getZ(),Heightmap.Types.WORLD_SURFACE_WG);
                    if (Math.abs(floor-pos.getY())<=3)
                        b.addPiece(piece(camp+"Tent",new BlockPos(pt.getX(),floor,pt.getZ()),dir.getOpposite(),random.nextBoolean()));
                }
            }
            case "tarrey_town_goddess_statue","nether_horned_statue","underground_horned_statue" -> {
                String key=switch (p.path()) {
                    case "tarrey_town_goddess_statue" -> "tarreyTownGoddessStatuePiece";
                    case "nether_horned_statue" -> "netherHornedStatuePiece";
                    default -> "undergroundHornedStatuePiece";
                };
                var contents=call(type("tictim.paraglider.contents.Contents"),"get");
                var statue=piece("tictim.paraglider.contents.worldgen.BaseHornedStatuePiece",call(contents,key),tm,p.id(),pos);
                var size=tm.getOrCreate(p.id()).getSize();
                var pivot=new BlockPos(size.getX()/2,0,size.getZ()/2);
                b.addPiece((net.minecraft.world.level.levelgen.structure.StructurePiece)call(statue,"rot",pivot,rot,false));
            }
            case "wrecked_mansion" -> mansion(ctx,b,pos);
            default -> throw new IllegalArgumentException(p.id().toString());
        }
    }

    private static void mansion(GenerationContext ctx,StructurePiecesBuilder b,BlockPos pos) {
        String room="com.Polarice3.Goety.common.world.structures.WreckedMansionPieces$MansionPiece";
        var tm=ctx.structureTemplateManager();
        var random=ctx.random();
        int depth=3+random.nextInt(3);
        b.addPiece(piece(room,tm,"entrance",pos.offset(-9,0,-15),Rotation.NONE));
        for (int i=0;i<depth;i++) {
            var hall=pos.offset(0,0,i*8);
            b.addPiece(piece(room,tm,"corridor_floor",hall,Rotation.NONE));
            for (int side : new int[]{-1,1}) {
                var origin=hall.offset(side<0 ? -1 : 8,0,side<0 ? 7 : 0);
                String name="1x1_a"+(1+random.nextInt(5));
                b.addPiece(piece(room,tm,name,origin,side<0 ? Rotation.CLOCKWISE_180 : Rotation.NONE));
                b.addPiece(piece(room,tm,"wall_window",hall.offset(side<0 ? -8 : 15,0,side<0 ? 7 : 0),
                        side<0 ? Rotation.CLOCKWISE_180 : Rotation.NONE));
            }
            for (int j=-1;j<=1;j++) b.addPiece(piece(room,tm,"roof",hall.offset(j*8,8,0),Rotation.NONE));
        }
        b.addPiece(piece(room,tm,"wall_flat",pos.offset(7,0,depth*8-1),Rotation.CLOCKWISE_90));
    }

    private static Optional<GenerationStub> bridge(GenerationContext ctx) {
        var start=center(ctx);
        int sea=ctx.chunkGenerator().getSeaLevel();
        if (Math.abs(start.getY()-sea)>3) return Optional.empty();
        var tm=ctx.structureTemplateManager();
        var edgeSize=tm.getOrCreate(ResourceLocation.parse("abridged:oak/basic/edge")).getSize();
        var spanSize=tm.getOrCreate(ResourceLocation.parse("abridged:oak/basic/base")).getSize();
        if (edgeSize.getX()==0 || spanSize.getX()==0 || edgeSize.getZ()!=spanSize.getZ()) return Optional.empty();
        int half=edgeSize.getZ()/2;
        int left=-(spanSize.getX()/2), right=left+spanSize.getX()-1;
        int first=left-edgeSize.getX(), last=right+edgeSize.getX();
        for (var dir : List.of(Direction.EAST,Direction.SOUTH)) {
            int low=Integer.MAX_VALUE, high=Integer.MIN_VALUE;
            for (int end : new int[]{first-1,last+1}) {
                var edge=start.relative(dir,end);
                int y=surface(ctx,edge.getX(),edge.getZ(),Heightmap.Types.OCEAN_FLOOR_WG);
                low=Math.min(low,y);
                high=Math.max(high,y);
            }
            if (low<sea || high>sea+4 || high-low>1 || surface(ctx,start.getX(),start.getZ(),Heightmap.Types.OCEAN_FLOOR_WG)>=sea) continue;
            var deck=start.atY(low);
            var processors=ctx.registryAccess().registryOrThrow(Registries.PROCESSOR_LIST).getHolderOrThrow(
                    ResourceKey.create(Registries.PROCESSOR_LIST,ResourceLocation.parse("abridged:oak")));
            var turn=dir==Direction.EAST ? Rotation.NONE : Rotation.CLOCKWISE_90;
            return Optional.of(new GenerationStub(deck,b->{
                for (int i=-1;i<=1;i++) {
                    var element=StructurePoolElement.single("abridged:oak/basic/"+(i==0 ? "base" : "edge"),processors)
                            .apply(Projection.RIGID);
                    var rotation=i>0 ? turn.getRotated(Rotation.CLOCKWISE_180) : turn;
                    // Turning the last piece reverses both axes. Keep its middle
                    // on the same line, including for a replacement template.
                    int along=i<0 ? first : i>0 ? last : left;
                    int across=i>0 ? edgeSize.getZ()-1-half : -half;
                    var origin=deck.relative(dir,along).relative(dir.getClockWise(),across);
                    var box=element.getBoundingBox(tm,origin,rotation);
                    b.addPiece(new PoolElementStructurePiece(tm,element,origin,element.getGroundLevelDelta(),rotation,
                            box,LiquidSettings.IGNORE_WATERLOGGING));
                }
            }));
        }
        return Optional.empty();
    }
}
