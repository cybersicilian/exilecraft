package com.cybersicilian.exile_legends.emporium;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/** The surgery shares the shop's north wall and the visit's return address. */
final class MeatLabRoom {
    static final AABB LAB = new AABB(-5,63,-15,6,71,-5);
    static final BlockPos SPOT = new BlockPos(0,64,-13);
    static final BlockPos BACK = new BlockPos(0,64,-6);

    private MeatLabRoom() {}

    static Meatboy technician(ServerLevel level) {
        var staff = level.getEntitiesOfClass(Meatboy.class, LAB);
        if (!staff.isEmpty()) {
            for (int i=1; i<staff.size(); i++) staff.get(i).discard();
            return staff.getFirst();
        }
        if (!level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(SPOT))) return null;
        var tech = EmporiumInit.MEATBOY.get().create(level);
        if (tech == null) return null;
        tech.moveTo(.5,SPOT.getY()+.5,SPOT.getZ()+.5,0,0);
        tech.setYHeadRot(0);
        return level.addFreshEntity(tech) ? tech : null;
    }

    static void build(ServerLevel level) {
        for (int x=-5; x<=5; x++) for (int z=-15; z<=-6; z++) for (int y=63; y<=70; y++) {
            BlockPos at = new BlockPos(x,y,z);
            if (!level.isEmptyBlock(at)) continue;
            Block block;
            if (y == 63) block = (x+z & 1)==0 ? Blocks.POLISHED_DEEPSLATE : Blocks.CALCITE;
            else if (y == 70) block = Blocks.DEEPSLATE_TILES;
            else if (at.equals(BACK) || at.equals(BACK.above())) block = Blocks.STRIPPED_MANGROVE_WOOD;
            else if (Math.abs(x)==5 || z==-15 || z==-6) {
                if (y==67 && (x+z)%3==0) block = Blocks.SEA_LANTERN;
                else if (y==66) block = Blocks.WAXED_EXPOSED_CUT_COPPER;
                else block = y<66 ? Blocks.DARK_PRISMARINE : Blocks.DEEPSLATE_BRICKS;
            } else if (at.equals(SPOT)) block = Blocks.QUARTZ_SLAB;
            else if (y==64 && (Math.abs(x)==4 || z==-11 || z==-14))
                block = Math.abs(x)==3 && z==-11 ? Blocks.SEA_LANTERN : Blocks.QUARTZ_BRICKS;
            else if (y==65 && z==-11 && x!=0) block = Blocks.BARRIER;
            else continue;
            level.setBlock(at,block.defaultBlockState(),2);
        }
    }
}
