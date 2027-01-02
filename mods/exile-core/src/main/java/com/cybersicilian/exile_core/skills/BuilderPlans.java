package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.storage.nearby.NearbySupplies;
import com.cybersicilian.exile_core.lockpick.Locks;
import com.cybersicilian.exile_core.lumber.Joinery;
import com.cybersicilian.exile_core.world.decor.WoodPieces;
import java.util.LinkedHashMap;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;

public final class BuilderPlans {
    private BuilderPlans() {}

    public static boolean mayEdit(ServerPlayer p,BlockPos b) {
        return PerkAction.allowed(p,b) && !Locks.keepsOut(p.serverLevel(),b,p);
    }

    static ItemStack furniture(ItemStack boards, ItemStack part, boolean master) {
        if(!(boards.getItem() instanceof BlockItem material) || !boards.is(ItemTags.PLANKS))return ItemStack.EMPTY;
        String piece=part.is(Items.STICK)?"chair":part.is(ItemTags.WOOL)?"couch":
                part.is(ItemTags.WOODEN_SLABS)?"table":part.is(ItemTags.WOODEN_STAIRS)?"bench":
                part.is(ItemTags.WOODEN_TRAPDOORS)?"cupboard":part.is(Items.BOOK)?"desk":
                part.is(ItemTags.WOODEN_BUTTONS)?"drawer":part.is(Items.GLASS_PANE)?"shelf":null;
        if(piece==null)return ItemStack.EMPTY;
        var frame=WoodPieces.find(material.getBlock(),List.of("handcrafted:{wood}_"+piece,
                "everycomp:hc/{ns}/{wood}_"+piece));
        if(frame.isEmpty() || frame.get().asItem()==Items.AIR)return ItemStack.EMPTY;
        var out=new ItemStack(frame.get());
        Joinery.finish(out,List.of(boards,part));
        return master ? ConstructionCraftPerks.masterwork(out) : out;
    }

    static boolean stone(BlockState state) {
        return state.is(BlockTags.STONE_BRICKS) || state.is(Blocks.COBBLESTONE) || state.is(Blocks.STONE)
                || state.is(Blocks.DEEPSLATE_BRICKS) || state.is(Blocks.BRICKS) || state.is(Blocks.SANDSTONE);
    }

    /** A rounded intrados joined edge to edge. Build a barrel vault by extending matching parallel spans. */
    static int rise(int width,int x) {
        double radius=(width-1)*.5;
        return (int)Math.round(Math.sqrt(Math.max(0,radius*radius-(x-radius)*(x-radius))));
    }

    static boolean span(ServerPlayer p, BlockPos left, Direction direction, ItemStack blocks) {
        if(direction==null || !direction.getAxis().isHorizontal() || !(blocks.getItem() instanceof BlockItem item))return false;
        var material=item.getBlock().defaultBlockState();
        if(!stone(material))return false;
        var level=p.serverLevel();
        var plan=new LinkedHashMap<BlockPos,BlockState>();
        var along=direction.getClockWise();
        int width=0;
        for(int n=1;n<=14;n++) {
            var b=left.relative(direction,n);
            if(!level.hasChunkAt(b))return false;
            var state=level.getBlockState(b);
            if(state.isAir())continue;
            if(!stone(state))return false;
            width=n-1;
            break;
        }
        if(width<3)return false;
        int local = p.getAbilities().instabuild ? Integer.MAX_VALUE : blocks.getCount();
        try (var nearby = new NearbySupplies(p)) {
            int reserved = 0;
            for(int row=0;row<8;row++) {
                var start=left.relative(along,row);
                if(!level.hasChunkAt(start) || !level.hasChunkAt(start.relative(direction,width+1))
                        || !stone(level.getBlockState(start)) || !stone(level.getBlockState(start.relative(direction,width+1))))break;
                var span=new LinkedHashMap<BlockPos,BlockState>();
                for(int x=0;x<width;x++){
                    int y=rise(width,x);
                    int next=rise(width,x<width/2?x+1:x-1);
                    for(int j=y;j<=Math.max(y,next);j++){
                        var b=start.relative(direction,x+1).above(j);
                        if(level.isOutsideBuildHeight(b) || !mayEdit(p,b) || !level.isEmptyBlock(b)
                                || !level.isUnobstructed(material,b,CollisionContext.empty()))return false;
                        span.put(b,material);
                    }
                }
                int overflow = Math.max(0, plan.size() + span.size() - local);
                if (!nearby.reserve(s -> ItemStack.isSameItemSameComponents(s, blocks), overflow - reserved)) break;
                reserved = overflow;
                plan.putAll(span);
            }
            if(plan.isEmpty())return false;
            int made=0;
            for(var entry:plan.entrySet()){
                var b=entry.getKey();
                if(!level.isEmptyBlock(b) || !level.setBlockAndUpdate(b,entry.getValue()))break;
                BuiltWork.record(p,b);
                made++;
            }
            if (!p.getAbilities().instabuild) blocks.shrink(Math.min(made, local));
            nearby.commitUsed(Math.max(0, made - local));
            return made>0;
        }
    }
}
