package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile_core.lumber.CuredWood;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;

/** Shared scenery is immutable. No player's progress ever opens or closes another player's route. */
final class HouseStages {
    private HouseStages() {}
    static BlockPos base(int q, boolean deep) { return new BlockPos(128 + q*64, deep ? 12 : 64, -128); }
    static BlockPos base(Docket d) { return base(d.q,d.deep()); }
    static BlockPos desk(BlockPos base) { return base.offset(0,1,14); }
    static BlockPos at(BlockPos base, Motions.Stop s) { return base.offset(s.x(),1,s.z()); }
    static boolean inside(Docket d, BlockPos pos) {
        if (d.done() || d.farm()) return false;
        var r = pos.subtract(base(d));
        return Math.abs(r.getX()) <= 11 && Math.abs(r.getZ()) <= 16 && r.getY() >= 0 && r.getY() <= 9;
    }

    static void build(ServerLevel level, Docket d) {
        BlockPos base = base(d);
        if (level.getBlockState(desk(base)).is(HouseFitting.DIRECTORY.block())) return;
        HouseRooms.hall(level,base,11,16);
        var brass = FrontierRegistries.BELLBRONZE_BLOCK.get();
        var stone = FrontierRegistries.CHISELED_FOUNDRY_STONE.get();
        var wood = CuredWood.PLANKS.get();
        var lamp = HouseFitting.LAMP.block();
        var pillar = FrontierRegistries.FOUNDRY_PILLAR.get();
        if (d.deep()) {
            for (int x=-4;x<=4;x++) for (int z=-10;z<=-5;z++) {
                for (int y=1;y<=(z == -10 ? 8-Math.abs(x)/2 : Math.abs(x)==4 ? 4 : 2);y++)
                    put(level,base,x,y,z,y==2 || z==-10 && Math.abs(x)==3 ? brass : stone);
            }
            for (int x=-3;x<=3;x++) put(level,base,x,1,-4,stone);
        } else {
            switch (d.q) {
                case 0 -> {
                    for (int x=-3;x<=3;x++) for (int z=1;z<=6;z++)
                        put(level,base,x,4,z,stone);
                    for (int x : new int[]{-3,3}) for (int y=1;y<=3;y++) put(level,base,x,y,5,pillar);
                    put(level,base,0,1,0,stone);
                    put(level,base,1,1,5,CuredWood.STAIRS.get());
                }
                case 1 -> {
                    for (int x=-5;x<=5;x++) if (Math.abs(x)>1)
                        for (int z : new int[]{-6,-9}) put(level,base,x,1,z,CuredWood.STAIRS.get());
                    put(level,base,1,1,-9,CuredWood.STAIRS.get());
                    put(level,base,0,1,-12,HouseFitting.HEADSTONE.block());
                }
                case 2,10 -> {
                    for (int z=-5;z<=6;z++) for (int x : new int[]{-9,9})
                        for (int y=1;y<=5;y++) put(level,base,x,y,z,y==2 && z%2==0 ? lamp : pillar);
                    if (d.q==10) for (int x=-5;x<=5;x+=2) put(level,base,x,1,6,HouseFitting.SEAL.block());
                }
                case 3,9 -> {
                    for (int z : d.q==3 ? new int[]{10,7,4,1,-2,-5,-8} : new int[]{7,0,-7}) {
                        int gap = d.q==9 ? (z==7 ? -7 : z==0 ? 0 : -5) : (z%2==0 ? -2 : 2);
                        for (int x=-10;x<=10;x++) for (int y=1;y<=8;y++)
                            if (Math.abs(x-gap)>1 || y>3)
                                put(level,base,x,y,z,Math.abs(x-gap)==2 ? y==3 ? lamp : brass :
                                        y%4==0 ? wood : z<0 ? stone : HouseFitting.STACK.block());
                    }
                }
                case 5 -> {
                    for (int x=-8;x<=-4;x++) {
                        put(level,base,x,1,8,CuredWood.STAIRS.get());
                        for (int z=4;z<=7;z++) put(level,base,x,1,z,wood);
                        put(level,base,x,3,2,brass);
                    }
                    for (int x : new int[]{-9,-3}) for (int y=1;y<=3;y++) put(level,base,x,y,2,pillar);
                }
                case 6 -> {
                    for (int x=-9;x<=-4;x++) for (int y=1;y<=4;y++)
                        if (y==1 || y==4 || x==-9 || x==-4) put(level,base,x,y,-7,wood);
                    for (int x=6;x<=8;x++) put(level,base,x,1,6,wood);
                }
                case 7 -> {
                    for (int z=-10;z<=10;z++) for (int y=1;y<=5;y++)
                        put(level,base,-9,y,z,y==5 || y==1 ? brass : wood);
                }
                case 8 -> {
                    for (int x : new int[]{-9,9}) for (int z=-11;z<=10;z+=3)
                        put(level,base,x,1,z,CuredWood.STAIRS.get());
                }
            }
            for (var s : d.task().stops()) {
                if (d.q==4 && s.z()==0 || d.q==10 && s.z()==6) continue;
                if (s.prop()==Motions.Prop.DOOR) {
                    for (int x : new int[]{-1,1}) for (int y=1;y<=3;y++) put(level,base,s.x()+x,y,s.z(),pillar);
                    put(level,base,s.x(),3,s.z(),lamp);
                }
                put(level,base,s.x(),1,s.z(),switch (s.prop()) {
                    case LEVER,DOOR -> HouseFitting.PENDULUM.block();
                    case DESK -> HouseFitting.DESK.block();
                    case STONE -> stone;
                    case BOOK -> HouseFitting.STACK.block();
                    case BELL -> HouseFitting.BELL.block();
                    case CHAIR -> CuredWood.STAIRS.get();
                    case SEAL -> HouseFitting.SEAL.block();
                    case SCALE -> HouseFitting.SCALES.block();
                    case LAMP -> lamp;
                });
            }
        }
        level.setBlock(desk(base),HouseFitting.DIRECTORY.block().defaultBlockState(),Block.UPDATE_CLIENTS);
    }
    private static void put(ServerLevel l, BlockPos b, int x, int y, int z, Block material) {
        l.setBlock(b.offset(x,y,z),material.defaultBlockState(),Block.UPDATE_CLIENTS);
    }
}
