package com.cybersicilian.exile_core.compat.ars.runes;

import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.FoodStacks;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.AABB;

/** One declared, unlocked vanilla barrel. Withdrawing first makes re-entrant block callbacks safe.
 * No pending item is serialized between actions. Unused stock returns to a real slot. */
record RuneStock(ServerLevel world,BarrelBlockEntity barrel){
    static RuneStock find(ServerLevel w,ServerPlayer owner,RuneSites.Site site){
        var at=site.pos();
        if(!RuneSites.usable(w,owner,at) || !w.getBlockState(at).is(Blocks.BARREL)
                || !(w.getBlockEntity(at) instanceof BarrelBlockEntity b)
                || b.getLootTable()!=null || !b.canOpen(owner))return null;
        return new RuneStock(w,b);
    }
    static boolean plain(ItemStack stack){
        return stack.getComponentsPatch().isEmpty()
                || stack.getComponentsPatch().forget(c->c==ExileFood.STAMP.get()).isEmpty();
    }
    private boolean usable(ItemStack s,Item type){
        if(s.isEmpty() || !s.is(type) || !plain(s))return false;
        return !s.has(ExileFood.STAMP.get())
                || FoodStacks.stage(s,FoodStacks.today(world)).ordinal()<=Spoilage.Stage.GOOD.ordinal();
    }
    private boolean present(){return !barrel.isRemoved() && world.getBlockEntity(barrel.getBlockPos())==barrel;}
    int count(Item type){
        int n=0;
        for(int i=0;i<barrel.getContainerSize();i++){
            ItemStack stack=barrel.getItem(i);
            if(usable(stack,type))n+=stack.getCount();
        }
        return n;
    }
    ItemStack sample(Item type){
        for(int i=0;i<barrel.getContainerSize();i++){
            var s=barrel.getItem(i);
            if(usable(s,type))return s.copyWithCount(1);
        }
        return ItemStack.EMPTY;
    }
    private int room(int i,ItemStack incoming){
        ItemStack slot=barrel.getItem(i);
        if(slot.isEmpty())return barrel.getMaxStackSize(incoming);
        return ItemStack.isSameItemSameComponents(slot,incoming)
                ?Math.max(0,barrel.getMaxStackSize(incoming)-slot.getCount()):0;
    }
    boolean fits(ItemStack incoming){
        if(incoming.isEmpty() || !present())return false;
        int n=incoming.getCount();
        for(int i=0;i<barrel.getContainerSize();i++)if((n-=room(i,incoming))<=0)return true;
        return false;
    }
    void give(ItemStack stack){
        if(stack.isEmpty())return;
        if(present())for(int pass=0;pass<2;pass++)for(int i=0;i<barrel.getContainerSize();i++){
            var slot=barrel.getItem(i);
            if(slot.isEmpty()!=(pass==1))continue;
            int amount=Math.min(stack.getCount(),room(i,stack));
            if(amount<=0)continue;
            if(slot.isEmpty())barrel.setItem(i,stack.split(amount));
            else {slot.grow(amount);stack.shrink(amount);}
            barrel.setChanged();
            if(stack.isEmpty())return;
        }
        // Only a concurrent removal/fill by a block callback can get here after the room check.
        Block.popResource(world,barrel.getBlockPos(),stack.copy());
        stack.setCount(0);
    }
    boolean use(Item item,Predicate<ItemStack> spend){
        if(!present())return false;
        for(int i=0;i<barrel.getContainerSize();i++){
            if(!usable(barrel.getItem(i),item))continue;
            ItemStack one=barrel.removeItem(i,1);
            if(one.isEmpty())return false;
            barrel.setChanged();
            try{return spend.test(one);}
            finally{give(one);}
        }
        return false;
    }
    /** Pick up only products spawned by this exact synchronous operation. Existing ground items
     * never count as production. Leave any surprise output in the world. */
    boolean collect(BlockPos pos,Item output,BooleanSupplier make){
        if(!fits(new ItemStack(output)))return false;
        AABB box=new AABB(pos).inflate(0,1,0);
        Set<UUID> old=new HashSet<>();
        for(var drop:world.getEntitiesOfClass(ItemEntity.class,box))old.add(drop.getUUID());
        if(!make.getAsBoolean())return false;
        for(var drop:world.getEntitiesOfClass(ItemEntity.class,box)){
            if(!drop.isAlive() || old.contains(drop.getUUID()) || !drop.getItem().is(output))continue;
            if(fits(drop.getItem())){
                var earned=drop.getItem().copy();
                drop.discard();
                give(earned);
            }
            break;
        }
        return true;
    }
}
