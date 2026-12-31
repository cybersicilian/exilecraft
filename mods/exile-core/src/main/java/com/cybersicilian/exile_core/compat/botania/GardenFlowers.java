package com.cybersicilian.exile_core.compat.botania;

import com.cybersicilian.exile.rules.spellcraft.RuneGarden;
import com.cybersicilian.exile.rules.spellcraft.RuneGarden.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import vazkii.botania.api.block.PetalApothecary;
import vazkii.botania.api.mana.ManaReceiver;
import vazkii.botania.api.state.BotaniaStateProperties;
import vazkii.botania.common.block.block_entity.PetalApothecaryBlockEntity;
import vazkii.botania.common.block.block_entity.flower.generating.*;
import vazkii.botania.common.block.block_entity.mana.ManaSpreaderBlockEntity;
import vazkii.botania.common.block.block_entity.mana.ManaPoolBlockEntity;
import vazkii.botania.common.crafting.BotaniaRecipeTypes;

/** Loaded only after the Botania presence check. Use the actual flower and apothecary.
 * No ticking, mana writing, recipe shortcuts or changes to flower decay. */
public final class GardenFlowers {
    private GardenFlowers(){}
    public static BlockPos spreader(ServerLevel w,BlockPos at){
        if(!(w.getBlockEntity(at) instanceof HydroangeasBlockEntity flower))return null;
        BlockPos target=flower.getBinding();
        return canBind(w,at,target)?target:null;
    }
    public static boolean canBind(ServerLevel w,BlockPos at,BlockPos target){
        return target!=null && at.distSqr(target)<=36 && w.hasChunkAt(target)
                && w.getBlockEntity(target) instanceof ManaSpreaderBlockEntity;
    }
    public static boolean bind(ServerLevel w,BlockPos at,BlockPos target){
        if(!(w.getBlockEntity(at) instanceof HydroangeasBlockEntity flower) || !canBind(w,at,target)
                || !flower.wouldBeValidBinding(target))return false;
        flower.setBindingPos(target);
        flower.setChanged();
        return target.equals(flower.getBinding());
    }

    public static boolean mouth(ServerLevel w,BlockPos at){
        return w.getBlockEntity(at) instanceof GourmaryllisBlockEntity;
    }
    public static boolean busy(ServerLevel w,BlockPos at){
        var state=w.getBlockState(at);
        return !state.hasProperty(BotaniaStateProperties.GENERATING) || state.getValue(BotaniaStateProperties.GENERATING);
    }
    /** Native tickFlower updates lastFoods before sending its activation event. */
    public static com.cybersicilian.exile.rules.spellcraft.RuneFeeding.Food last(ServerLevel w,BlockPos at){
        if(!(w.getBlockEntity(at) instanceof GourmaryllisBlockEntity flower))return null;
        var data=flower.saveWithoutMetadata(w.registryAccess());
        var meals=data.getList(GourmaryllisBlockEntity.TAG_LAST_FOODS,net.minecraft.nbt.Tag.TAG_COMPOUND);
        if(meals.isEmpty())return null;
        return switch(meals.getCompound(0).getString("id")){
            case "minecraft:carrot"->com.cybersicilian.exile.rules.spellcraft.RuneFeeding.Food.CARROT;
            case "minecraft:baked_potato"->com.cybersicilian.exile.rules.spellcraft.RuneFeeding.Food.POTATO;
            default->null;
        };
    }
    /** Read the value Botania computed for this accepted meal, including native streak and
     * nutrition. Settlement additionally needs a real deactivation with that mana present. */
    public static int digestion(ServerLevel w,BlockPos at){
        return w.getBlockEntity(at) instanceof GourmaryllisBlockEntity f
                ?f.saveWithoutMetadata(w.registryAccess()).getInt("digestingMana"):0;
    }
    public static int available(ServerLevel w,BlockPos at){
        return w.getBlockEntity(at) instanceof GourmaryllisBlockEntity f?f.getMana():0;
    }
    public static boolean hungry(ServerLevel w,BlockPos at,ItemStack food){
        if(!(w.getBlockEntity(at) instanceof GourmaryllisBlockEntity flower))return false;
        var nutrition=food.get(DataComponents.FOOD);
        if(nutrition==null || !flower.isValidBinding()
                || !(flower.findBoundTile() instanceof ManaSpreaderBlockEntity spreader) || spreader.isFull())return false;
        var to=spreader.getBinding();
        if(to==null || !w.hasChunkAt(to) || !(w.getBlockEntity(to) instanceof ManaReceiver receiver) || receiver.isFull())return false;
        if(receiver instanceof ManaPoolBlockEntity pool &&
                !RuneGarden.poolReady(nutrition.nutrition(),flower.getMana(),spreader.getCurrentMana(),
                        spreader.getMaxMana(),pool.getCurrentMana(),pool.getMaxMana()))return false;
        var state=flower.getBlockState();
        if(!state.hasProperty(BotaniaStateProperties.GENERATING))return false;
        boolean other=!w.getEntitiesOfClass(ItemEntity.class,new AABB(at).inflate(1),
                item->item.isAlive() && item.getItem().getItem().components().has(DataComponents.FOOD)).isEmpty();
        // A second overlapping mouth could intercept this carefully timed portion.
        for(var spot:BlockPos.betweenClosed(at.offset(-1,-1,-1),at.offset(1,1,1))){
            if(!w.hasChunkAt(spot) || !spot.equals(at) && w.getBlockEntity(spot) instanceof GourmaryllisBlockEntity)return false;
        }
        return RuneGarden.feed(nutrition.nutrition(),flower.getMana(),flower.getMaxMana(),
                state.getValue(BotaniaStateProperties.GENERATING),other,true);
    }

    public static Step next(ServerLevel w,BlockPos at,Basket stock,Item blue,Item cyan,ItemStack seed,Item target){
        if(!(w.getBlockEntity(at) instanceof PetalApothecaryBlockEntity bowl))return Step.WAIT;
        boolean wet=bowl.getFluid()==PetalApothecary.State.WATER;
        if(!wet && bowl.getFluid()!=PetalApothecary.State.EMPTY)return Step.WAIT;
        int b=0,c=0;
        var items=bowl.getItemHandler();
        for(int i=0;i<items.getContainerSize();i++){
            var petal=items.getItem(i);
            if(petal.isEmpty())continue;
            if(petal.getCount()!=1 || !petal.getComponentsPatch().isEmpty())return Step.WAIT;
            if(petal.is(blue))b++;else if(petal.is(cyan))c++;else return Step.WAIT;
        }
        Step next=RuneGarden.next(stock,wet,b,c,false);
        if(next==Step.SEED){
            var input=bowl.getRecipeInput();
            var found=w.getRecipeManager().getRecipeFor(BotaniaRecipeTypes.PETAL_APOTHECARY_TYPE,input,w);
            if(found.isEmpty())return Step.WAIT;
            var recipe=found.get().value();
            var output=recipe.assemble(input,w.registryAccess());
            if(!recipe.getReagent().test(seed) || !output.is(target) || output.getCount()!=1)return Step.WAIT;
        }
        return next;
    }
    public static boolean offer(ServerLevel w,BlockPos at,ItemEntity entity){
        return w.getBlockEntity(at) instanceof PetalApothecaryBlockEntity bowl && bowl.collideEntityItem(entity);
    }
}
