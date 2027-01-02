package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.pottery.PotteryRegistry;
import com.cybersicilian.exile_core.contamination.LandContamination;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import static com.cybersicilian.exile_core.food.CookingPerks.*;

/** A starter takes one feed at a time. The clock and its original input stay on the jar through saves. */
final class LiveCultures {
    private LiveCultures() {}
    private static final String READY="cultureReady", FEED="cultureFeed";
    private enum Starter {
        YEAST("Yeast","minecraft:sugar","farm_and_charm:yeast","farm_and_charm:yeast","culturaldelights:beer"),
        SOUR("Sourdough","farm_and_charm:flour","farm_and_charm:dough","minecraft:bread","bakery:crusty_bread","farmersdelight:wheat_dough"),
        ACID("Vinegar","farmersdelight:apple_cider","culturaldelights:vinegar","culturaldelights:vinegar","brewinandchewin:rice_wine");

        final String title,food,result;
        final List<String> sources;
        Starter(String title,String food,String result,String...sources){
            this.title=title;
            this.food=food;
            this.result=result;
            this.sources=List.of(sources);
        }
        ItemStack product(){
            return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(result)).map(ItemStack::new).orElse(ItemStack.EMPTY);
        }
    }
    private static Starter kind(ItemStack jar,String feed){
        var value=jar.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getString(CULTURE_KEY);
        for(var s:Starter.values())if(value.equals(s.name()) || value.isEmpty() && s.food.equals(feed))return s;
        return null;
    }
    static boolean prepare(ServerPlayer p,ItemStack jar,ItemStack input) {
        String id=BuiltInRegistries.ITEM.getKey(input.getItem()).toString();
        if(FoodStacks.stage(input,FoodStacks.today(p.level()))==Spoilage.Stage.ROTTEN)return false;
        if(!isLiveCulture(jar)){
            if (jar.has(DataComponents.BLOCK_ENTITY_DATA) || jar.has(DataComponents.CONTAINER)
                    || jar.has(DataComponents.CUSTOM_DATA) || jar.has(DataComponents.CUSTOM_NAME)) return false;
            for(var s:Starter.values())if(s.sources.contains(id) && !s.product().isEmpty()){
                var mother=new ItemStack(PotteryRegistry.STORAGE_JAR_ITEM.get());
                mother.set(DataComponents.ITEM_NAME,Component.literal(s.title+" Mother"));
                CustomData.update(DataComponents.CUSTOM_DATA,mother,t->t.putString(CULTURE_KEY,s.name()));
                jar.shrink(1);
                var seed=input.split(1);
                if(seed.hasCraftingRemainingItem())p.getInventory().placeItemBackInInventory(seed.getCraftingRemainingItem());
                p.getInventory().placeItemBackInInventory(mother);
                p.level().playSound(null,p.blockPosition(),SoundEvents.BOTTLE_FILL,SoundSource.PLAYERS,.7f,1.3f);
                return true;
            }
            return false;
        }
        var s=kind(jar,id);
        if(s==null || !s.food.equals(id) || s.product().isEmpty() || jar.getCount()!=1
                || jar.get(DataComponents.CUSTOM_DATA).contains(FEED))return false;
        var feed=input.split(1);
        CustomData.update(DataComponents.CUSTOM_DATA,jar,t->{
            t.putString(CULTURE_KEY,s.name());
            t.put(FEED,feed.save(p.registryAccess()));
            t.putLong(READY, p.level().getGameTime() + (ExileSkills.has(p, LIVE_CULTURES) ? 600 : 1200));
        });
        jar.set(DataComponents.ITEM_NAME,Component.literal(s.title+" · Fermenting"));
        p.level().playSound(null,p.blockPosition(),SoundEvents.BREWING_STAND_BREW,SoundSource.PLAYERS,.6f,1.2f);
        return true;
    }

    static void init() {
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.RightClickItem e)->{
            if(isLiveCulture(e.getItemStack())){
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
                if(e.getEntity() instanceof ServerPlayer p)pour(p,e.getItemStack());
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.RightClickBlock e)->{
            if(isLiveCulture(e.getItemStack())){
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
                if(e.getEntity() instanceof ServerPlayer p)pour(p,e.getItemStack());
            }
        });
    }

    private static void pour(ServerPlayer p,ItemStack jar) {
        var s=kind(jar,"");
        if(s==null || jar.getCount()!=1)return;
        var data=jar.get(DataComponents.CUSTOM_DATA).copyTag();
        if(!data.contains(FEED)){
            p.displayClientMessage(Component.literal(s.title+" · "+s.food.split(":")[1].replace('_',' ')),true);
            return;
        }
        long wait=data.getLong(READY)-p.level().getGameTime();
        if(wait>0){
            p.displayClientMessage(Component.literal(s.title+" · "+((wait+19)/20)+" s"),true);
            return;
        }
        var input=ItemStack.parseOptional(p.registryAccess(),data.getCompound(FEED));
        var product=s.product();
        if(input.isEmpty() || product.isEmpty())return;
        GrownWhere.carry(product,List.of(input));
        LandContamination.carryFrom(product,List.of(input));
        CustomData.update(DataComponents.CUSTOM_DATA,product,t->t.putBoolean(INOCULATED_KEY,true));
        if(s==Starter.SOUR)product.set(DataComponents.ITEM_NAME,Component.literal("Sourdough"));
        CustomData.update(DataComponents.CUSTOM_DATA,jar,t->{t.remove(FEED);t.remove(READY);});
        jar.set(DataComponents.ITEM_NAME,Component.literal(s.title+" Mother"));
        p.getInventory().placeItemBackInInventory(product);
        ExileXp.awardFirst(p,Skill.COOKING,4,"culture:"+s.name());
        p.level().playSound(null,p.blockPosition(),SoundEvents.BOTTLE_EMPTY,SoundSource.PLAYERS,.8f,1.1f);
    }
}
