package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.food.*;
import com.cybersicilian.exile_core.lockpick.Locks;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import static com.cybersicilian.exile_core.skills.PerkAction.*;

/** The pile stays in the soil, including across unloads. Only time in the clamp ages at quarter rate. */
public final class FieldClamp {
    private FieldClamp() {}
    static final String SITE="fieldClamp";

    public static boolean pack(ServerPlayer p,BlockPos pos,ItemStack roots) {
        var l=p.serverLevel();
        var food=FoodStacks.food(roots);
        if(food==null || roots.isEmpty() || !FieldSites.mark(p,pos,SITE))return false;
        long today=FoodStacks.today(l);
        var pile=roots.copy();
        if (!pile.has(ExileFood.STAMP.get()))
            pile.set(ExileFood.STAMP.get(),FoodStamp.of(today,0,0,FoodStacks.shelf(pile,food)));
        var site=FieldMarks.get(l).sites.get(pos.asLong());
        site.putLong("stored",today);
        site.put("pile",pile.save(l.registryAccess()));
        roots.shrink(pile.getCount());
        return true;
    }

    static boolean take(ServerPlayer p,BlockPos b,CompoundTag site) {
        if(!Characters.id(p).equals(site.getUUID("owner")) || !allowed(p,b)
                || Locks.keepsOut(p.serverLevel(),b,p))return false;
        var pile=release(p.serverLevel(),b,site);
        if(pile.isEmpty())return false;
        p.getInventory().placeItemBackInInventory(pile);
        return true;
    }

    static void spill(ServerLevel l,BlockPos b,CompoundTag site) {
        Block.popResource(l,b.above(),release(l,b,site));
    }

    private static ItemStack release(ServerLevel l,BlockPos b,CompoundTag site) {
        var map=FieldMarks.get(l);
        if(!map.sites.remove(b.asLong(),site))return ItemStack.EMPTY;
        map.setDirty();
        var pile=ItemStack.parseOptional(l.registryAccess(),site.getCompound("pile"));
        var old=pile.get(ExileFood.STAMP.get());
        if(old==null)return pile;
        long today=FoodStacks.today(l);
        long day=Spoilage.leaveStorage(old.batchDay(),Math.max(0,today-site.getLong("stored")),.25);
        var stamp=FoodStamp.of(day,old.grade(),old.cookLevel(),old.shelf());
        if(stamp.stage(today)==Spoilage.Stage.ROTTEN)return new ItemStack(ExileFood.ROT.get(),pile.getCount());
        pile.set(ExileFood.STAMP.get(),stamp);
        return pile;
    }
}
