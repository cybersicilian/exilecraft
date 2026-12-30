package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile.rules.Food;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.data.FoodTable;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.house.RoomUses;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.OddJobsWaveSevenPerks;
import com.cybersicilian.exile_core.skills.RestPerks;
import com.cybersicilian.exile_core.skills.SharedTable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;

/** A dish at one table. Its four shares, including those carried away, divide the original calories exactly. */
final class TableSpread {
    private final UUID host;
    private final ItemStack meal;
    private final Block table;
    private final long until;
    private final List<UUID> guests=new ArrayList<>(EatingPerks.SPREAD_SERVINGS);

    TableSpread(ServerPlayer p,ItemStack meal,Block table,long until) {
        this.host=Characters.id(p);
        this.meal=meal.copyWithCount(1);
        this.table=table;
        this.until=until;
    }

    Block table() { return table; }
    boolean expired(long now) { return now>=until || guests.size()>=EatingPerks.SPREAD_SERVINGS; }

    static boolean shareable(ItemStack held,Food food,ServerLevel level) {
        return food!=null && food.tier().isDish() && !EatingPerks.isLeftover(held) && !FoodTable.INSTANCE.durabilityServings(held)
                && !held.has(ExileFood.TOXINS.get()) && FoodStacks.stage(held,FoodStacks.today(level)).ordinal()<=Spoilage.Stage.GOOD.ordinal();
    }

    private static boolean bowl(ItemStack item) {
        return item.is(Items.BOWL) && ItemStack.isSameItemSameComponents(item,new ItemStack(Items.BOWL));
    }

    boolean take(ServerPlayer p,ItemStack held) {
        long now=p.level().getGameTime();
        if (expired(now) || held!=p.getMainHandItem()) return false;
        UUID guest=Characters.id(p);
        int prior=java.util.Collections.frequency(guests,guest);
        boolean pack=!held.isEmpty();
        if (prior>=2) return false;
        if (pack || prior>0) {
            if (guest.equals(host) || Fellows.party(p).flatMap(team -> team.member(host)).isEmpty()) return false;
            if (prior>0 && !ExileSkills.has(p,OddJobsWaveSevenPerks.SECONDS)) return false;
            if (pack && (!bowl(held) || !ExileSkills.has(p,OddJobsWaveSevenPerks.DOGGY_BAG))) return false;
        }
        Food whole=FoodStacks.food(meal);
        if (!shareable(meal,whole,p.serverLevel())) return false;
        int index=guests.size();
        guests.add(guest);
        if (pack) {
            serveBowl(p,held,meal,index);
            award(p,"doggy_bag");
        } else {
            Food share=whole.bite(index,EatingPerks.SPREAD_SERVINGS);
            var data=ExileXp.of(p);
            data.calories().eat(share.calories());
            data.stomach().eat(share,1);
            RestPerks.ate(p);
            var state=p.getData(ExileFood.STATE);
            state.recordEaten(share.id(),share.tier());
            var effects=EatingPerks.extractEffects(meal,whole,now);
            for (var effect:effects) state.addTableEffect(RoomUses.dine(p,effect,now));
            SharedTable.eat(p,share,effects,now);
        }
        if (prior==1) award(p,"seconds");
        return true;
    }

    private static void serveBowl(ServerPlayer p,ItemStack held,ItemStack dish,int index) {
        var portion=Portions.pack(dish,index);
        held.shrink(1);
        p.getInventory().placeItemBackInInventory(portion);
    }

    private static void award(ServerPlayer p,String act) {
        ExileXp.awardFirst(p,Skill.named("freeloading"),4.0,act+":"+FoodStacks.today(p.level()));
    }

    /** A party cook can stretch a completed meal by one small serving for the nearest waiting guest. */
    static void extra(ServerPlayer cook,ItemStack dish,Food food) {
        if (!NicheActs.real(cook) || !cook.isAlive() || cook.isSpectator() || !shareable(dish,food,cook.serverLevel())) return;
        Fellows.partyNear(cook,cook.position(),6).stream()
                .filter(p -> p!=cook && p.isAlive() && !p.isUsingItem() && bowl(p.getMainHandItem())
                        && ExileSkills.has(p,OddJobsWaveSevenPerks.GUILT_TRIP) && cook.hasLineOfSight(p))
                .min(Comparator.comparingDouble(p -> p.distanceToSqr(cook))).ifPresent(p -> {
                    serveBowl(p,p.getMainHandItem(),dish,0);
                    award(p,"guilt_trip");
                });
    }
}
