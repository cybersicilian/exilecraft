package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile_core.data.FoodTable;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import java.util.Optional;

/** A saved serving is edible in its bowl. The original item id and serving index identify the nutrition row. */
final class Portions {
    private Portions() {}
    private static final String SOURCE = "exile_portion", INDEX = "exile_serving", QUARTER = "exile_table_quarter";

    /** Existing half meals retain their old nutrition. A place setting carries one sequential quarter. */
    static com.cybersicilian.exile.rules.Food profile(ItemStack stack,com.cybersicilian.exile.rules.Food whole) {
        int share=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getInt(QUARTER);
        return share>=1 && share<=EatingPerks.SPREAD_SERVINGS ? whole.bite(share-1,EatingPerks.SPREAD_SERVINGS) : whole.remainder();
    }

    static ItemStack pack(ItemStack stack,int index) {
        var bowl=new ItemStack(Items.BOWL);
        bowl.set(DataComponents.MAX_STACK_SIZE,1);
        bowl.set(DataComponents.CUSTOM_NAME,Component.literal("¼ ").append(stack.getHoverName()));
        var food=stack.get(DataComponents.FOOD);
        bowl.set(DataComponents.FOOD,new FoodProperties(food==null?1:food.nutrition()/4,
                food==null?0:food.saturation()/4,true,.8F,Optional.of(new ItemStack(Items.BOWL)),java.util.List.of()));
        if (stack.has(ExileFood.STAMP.get())) bowl.set(ExileFood.STAMP.get(),stack.get(ExileFood.STAMP.get()));
        if (stack.has(ExileFood.SIGNATURE.get())) bowl.set(ExileFood.SIGNATURE.get(),stack.get(ExileFood.SIGNATURE.get()));
        CustomData.update(DataComponents.CUSTOM_DATA,bowl,tag -> {
            tag.putBoolean(EatingPerks.LEFTOVER_KEY,true);
            tag.putString(SOURCE,BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
            tag.putInt(QUARTER,index+1);
        });
        return bowl;
    }

    static boolean halfway(int duration, int left) {
        return duration>1 && left>0 && left<=duration/2;
    }

    static ItemStack original(ItemStack stack) {
        if (!stack.is(Items.BOWL) || !EatingPerks.isLeftover(stack)) return stack;
        var tag = stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        var key = ResourceLocation.tryParse(tag.getString(SOURCE));
        if (key == null) return stack;
        var source = BuiltInRegistries.ITEM.getOptional(key).map(ItemStack::new).orElse(ItemStack.EMPTY);
        if (source.isEmpty()) return stack;
        if (source.isDamageableItem()) source.setDamageValue(tag.getInt(INDEX));
        return source;
    }

    static ItemStack save(ServerPlayer p, ItemStack stack) {
        FoodProperties meal = stack.getFoodProperties(p);
        if (meal == null || EatingPerks.isLeftover(stack) || p.hasInfiniteMaterials()) return ItemStack.EMPTY;
        boolean servings = FoodTable.INSTANCE.durabilityServings(stack);
        ItemStack vessel = meal.usingConvertsTo().orElse(ItemStack.EMPTY);
        boolean supplied = !servings && (vessel.is(Items.BOWL) || stack.getCraftingRemainingItem().is(Items.BOWL));
        if (!supplied) {
            int slot = p.getInventory().findSlotMatchingItem(new ItemStack(Items.BOWL));
            if (slot < 0) {
                p.displayClientMessage(Component.literal("Carry an empty bowl to save half."),true);
                return ItemStack.EMPTY;
            }
            p.getInventory().removeItem(slot,1);
        }
        ItemStack half = stack.transmuteCopy(Items.BOWL,1);
        half.remove(DataComponents.MAX_DAMAGE);
        half.remove(DataComponents.DAMAGE);
        half.set(DataComponents.MAX_STACK_SIZE,1);
        half.set(DataComponents.CUSTOM_NAME,Component.literal("½ ").append(stack.getHoverName()));
        half.set(DataComponents.FOOD,new FoodProperties(meal.nutrition()/2,meal.saturation()/2,
                meal.canAlwaysEat(),meal.eatSeconds()/2,Optional.of(new ItemStack(Items.BOWL)),meal.effects()));
        CustomData.update(DataComponents.CUSTOM_DATA,half,tag -> {
            tag.putBoolean(EatingPerks.LEFTOVER_KEY,true);
            tag.putString(SOURCE,BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
            tag.putInt(INDEX,stack.getDamageValue());
        });
        if (servings && stack.getDamageValue()+1<stack.getMaxDamage()) stack.setDamageValue(stack.getDamageValue()+1);
        else {
            stack.shrink(1);
            if (!supplied && !vessel.isEmpty()) p.getInventory().placeItemBackInInventory(vessel.copy());
        }
        return half;
    }
}
