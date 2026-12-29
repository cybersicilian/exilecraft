package com.cybersicilian.exile_wilderness.world.wayworks;

import com.cybersicilian.exile_wilderness.geo.drainage.Channel;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainagePlan;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.core.Direction;
import net.minecraft.world.level.levelgen.Heightmap;

/** Run once, after the pack has cut its banks, spilled its falls and built its dams. */
final class Waterside {
    private final Habitat habitat;
    private final long seed;
    Waterside(long seed) {
        this.seed = seed;
        habitat = new Habitat(seed);
    }

    int finish(WorldGenLevel level, ChunkPos chunk, Channel.Columns cols) {
        int x0 = chunk.getMinBlockX(), z0 = chunk.getMinBlockZ();
        if (Math.hypot(x0+8,z0+8) <= 528) return 0;
        int[] count = {0};
        if (cols.any() && Math.floorMod(chunk.toLong() ^ seed ^ ((long)z0 * 15331), 7) == 0
                && crossing(level,x0,z0,cols)) count[0]++;
        // Express stream banks at the sampler's common datum, even high in the mountains.
        int sea = level.getSeaLevel()-1;
        int[] surface = new int[256];
        habitat.sample(x0,z0,sea,(x,z) -> {
            int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG,x,z)-1;
            if (x>=x0 && z>=z0 && x<x0+16 && z<z0+16) surface[(z-z0)*16+x-x0] = y;
            int water = water(cols,x,z);
            if (water != DrainagePlan.DRY) return sea-1;
            for (int dz=-2; dz<=2; dz++) for (int dx=-2; dx<=2; dx++) {
                if (Math.abs(dx)+Math.abs(dz)>2) continue;
                int nearby = water(cols,x+dx,z+dz);
                if (nearby != DrainagePlan.DRY) return sea+y-nearby;
            }
            return y == sea && level.getFluidState(new BlockPos(x,y,z)).is(FluidTags.WATER) ? sea-1 : y;
        }, (x,ignored,z,name) -> {
            int y = surface[(z-z0)*16+x-x0]+1;
            if (plant(level,new BlockPos(x,y,z),name)) count[0]++;
        });
        return count[0];
    }

    private static int water(Channel.Columns cols, int x, int z) {
        int i = cols.index(x,z);
        if (i < 0) return DrainagePlan.DRY;
        return Math.min(cols.level[i],cols.lake[i]);
    }

    private static BlockPos at(int x, int y, int z, boolean east, int across, int along) {
        return new BlockPos(x+(east ? along : across),y,z+(east ? across : along));
    }

    private boolean crossing(WorldGenLevel level, int x0, int z0, Channel.Columns cols) {
        for (int x=x0+5; x<=x0+10; x++) for (int z=z0+5; z<=z0+10; z++) {
            int i = cols.index(x,z);
            if (i < 0 || cols.level[i] == DrainagePlan.DRY || cols.lake[i] != DrainagePlan.DRY) continue;
            for (boolean east : new boolean[]{true,false}) {
                int water = cols.level[i];
                if (!level.getFluidState(new BlockPos(x,water,z)).is(FluidTags.WATER)) continue;
                int length = Math.min(6, east ? Math.min(x-x0-1,x0+14-x) : Math.min(z-z0-1,z0+14-z));
                int half = 4, y = 0;
                for (; half<=length; half++) {
                    y = fit(level,x,water,z,east,half);
                    if (y != 0) break;
                }
                if (half>length) continue;
                var section = Districts.at(seed,x,z);
                for (int a=-2; a<=2; a++) for (int v=-half; v<=half; v++) {
                    var p = at(x,y,z,east,a,v);
                    var deck = Blocks.OAK_PLANKS.defaultBlockState();
                    if (Math.abs(v)==half && Math.abs(a)<2) {
                        var approach = at(x,y,z,east,a,v+Integer.signum(v));
                        if (level.getBlockState(approach).isAir()) {
                            Direction inward = east ? Direction.EAST : Direction.SOUTH;
                            deck = Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING,
                                    v<0 ? inward : inward.getOpposite());
                        }
                    }
                    level.setBlock(p,deck,2);
                    if (Math.abs(a)==2) {
                        var rail=Blocks.OAK_FENCE.defaultBlockState()
                                .setValue(east ? FenceBlock.WEST
                                        : FenceBlock.NORTH,v > -half)
                                .setValue(east ? FenceBlock.EAST
                                        : FenceBlock.SOUTH,v < half);
                        level.setBlock(p.above(),rail,2);
                        if (Math.abs(v)==2) for (int j=2; j<5; j++)
                            level.setBlock(p.above(j),Blocks.OAK_LOG.defaultBlockState(),2);
                    }
                    if (Math.abs(v)<=3) {
                        int top = 5+section.shelter(a,v,(seed&1)!=0);
                        for (int j=5; j<=top; j++)
                            level.setBlock(p.above(j),(j==top ? Blocks.SPRUCE_PLANKS : Blocks.OAK_PLANKS).defaultBlockState(),2);
                    }
                }
                return true;
            }
        }
        return false;
    }

    // Survey the entire bay and both approaches before writing anything. Never replace a water block.
    private static int fit(WorldGenLevel level,int x,int water,int z,boolean east,int half) {
        int y = water+1;
        for (int v : new int[]{-half,half}) for (int a=-2; a<=2; a++) {
            var p = at(x,water,z,east,a,v);
            y = Math.max(y, level.getHeight(Heightmap.Types.WORLD_SURFACE_WG,p.getX(),p.getZ()));
        }
        if (y>water+4 || y+9 >= level.getMaxBuildHeight() || water <= level.getMinBuildHeight()) return 0;
        for (int a=-2; a<=2; a++) for (int v=-half-1; v<=half+1; v++) {
            var p = at(x,y,z,east,a,v);
            int h = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG,p.getX(),p.getZ())-1;
            boolean approach = Math.abs(v)>half;
            if (h < water-1 || h > (approach ? y : y-1)) return 0;
            var below = level.getBlockState(p.atY(h));
            boolean wet = below.getFluidState().is(FluidTags.WATER);
            boolean bank = below.is(BlockTags.DIRT) || below.is(BlockTags.SAND) || below.is(Blocks.GRAVEL)
                    || below.is(BlockTags.BASE_STONE_OVERWORLD);
            if (!bank && !wet) return 0;
            if (Math.abs(v)==half && (!bank || h!=y-1)) return 0;
            if (approach && (!bank || h<y-1)) return 0;
            if (a==0 && Math.abs(v)<=1 && !wet) return 0;
        }
        return y;
    }

    private static boolean plant(WorldGenLevel level, BlockPos pos, String name) {
        if (!level.getBlockState(pos).isAir()) return false;
        Block cover = switch (name) {
            case "lily_pad" -> Blocks.LILY_PAD;
            case "moss_carpet" -> Blocks.MOSS_CARPET;
            case "short_grass" -> Blocks.SHORT_GRASS;
            case "fern" -> Blocks.FERN;
            case "oxeye_daisy" -> Blocks.OXEYE_DAISY;
            case "azure_bluet" -> Blocks.AZURE_BLUET;
            case "poppy" -> Blocks.POPPY;
            default -> throw new IllegalArgumentException("Unknown habitat plant "+name);
        };
        var ground = level.getBlockState(pos.below());
        if (cover == Blocks.LILY_PAD) {
            if (!ground.is(Blocks.WATER) || !ground.getFluidState().isSource()) return false;
        } else if (!ground.is(cover == Blocks.MOSS_CARPET ? Blocks.SAND : Blocks.GRASS_BLOCK)) {
            return false;
        }
        var biome = level.getBiome(pos).value();
        if (!biome.hasPrecipitation() || biome.coldEnoughToSnow(pos)) return false;
        var state = cover.defaultBlockState();
        return state.canSurvive(level,pos) && level.setBlock(pos,state,Block.UPDATE_CLIENTS);
    }
}
