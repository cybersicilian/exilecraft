package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.company.CompanyGameTest;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.skills.OddJobsWaveSevenPerks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class DinersGameTest {
    private DinersGameTest() {}

    private static ServerPlayer diner(GameTestHelper h,String name,int x,String... perks) {
        var p=MockPlayers.trained(MockPlayers.join(h,name),h.absolutePos(new BlockPos(x,1,2)),
                Skill.byId("freeloading").orElseThrow(),99,perks);
        p.getInventory().clearContent();
        ExileXp.of(p).calories().drain(100000);
        return p;
    }

    @GameTest(template="empty",batch="perk_verbs")
    public static void secondsAndPackingUseTheSameDish(GameTestHelper h) {
        var cook=diner(h,"spread_host",1);
        var guest=diner(h,"spread_guest",3,OddJobsWaveSevenPerks.SECONDS,OddJobsWaveSevenPerks.DOGGY_BAG);
        var other=diner(h,"spread_other",2);
        MockPlayers.check(h,List.of(cook,guest,other),() -> {
            var meal=new ItemStack(Items.RABBIT_STEW);
            long now=h.getLevel().getGameTime();
            var table=new TableSpread(cook,meal,Blocks.OAK_SLAB,now+200);
            guest.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.BOWL));
            if (table.take(guest,guest.getMainHandItem()) || !guest.getMainHandItem().is(Items.BOWL)) return "Stranger packed a serving";
            CompanyGameTest.party(cook,guest);
            try {
                if (!table.take(guest,guest.getMainHandItem())) return "Party guest could not pack";
                ItemStack saved=ItemStack.EMPTY;
                for (var item:guest.getInventory().items) if (EatingPerks.isLeftover(item)) saved=item;
                if (!saved.is(Items.BOWL) || TableSpread.shareable(saved,FoodStacks.food(saved),h.getLevel())) return "A serving became a whole dish";
                int packed=FoodStacks.food(saved).calories();
                if (packed<=0 || ExileXp.of(guest).calories().calories()!=0) return "Packing also fed the guest";
                guest.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
                if (!table.take(guest,guest.getMainHandItem()) || table.take(guest,guest.getMainHandItem())) return "Failed second or allowed third";
                if (!table.take(cook,cook.getMainHandItem()) || table.take(cook,cook.getMainHandItem())) return "Host duplicated meal";
                if (!table.take(other,other.getMainHandItem()) || !table.expired(now)) return "Serving count";
                double total=packed;
                for (var p:List.of(cook,guest,other)) {
                    total+=ExileXp.of(p).calories().calories();
                    if (!p.getData(ExileFood.STATE).hasTableEffect("keen_nose",now)) return "A guest missed the table effect";
                }
                if (total!=FoodStacks.food(meal).calories()) return "Four servings did not conserve calories";
            } finally {
                CompanyGameTest.part(cook,guest);
            }
            return null;
        });
    }

    @GameTest(template="empty",batch="perk_verbs")
    public static void guiltTripUsesABowlWhenCookingFinishes(GameTestHelper h) {
        var cook=diner(h,"extra_cook",1);
        var guest=diner(h,"extra_guest",3,OddJobsWaveSevenPerks.GUILT_TRIP);
        MockPlayers.check(h,List.of(cook,guest),() -> {
            guest.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.BOWL,2));
            var meal=new ItemStack(Items.RABBIT_STEW);
            Cooking.dishCooked(cook,meal,h.getLevel(),null);
            if (guest.getMainHandItem().getCount()!=2) return "An unrelated cook took a bowl";
            CompanyGameTest.party(cook,guest);
            try {
                Cooking.dishCooked(cook,new ItemStack(Items.STONE),h.getLevel(),null);
                if (guest.getMainHandItem().getCount()!=2) return "Non-food triggered Guilt Trip";
                Cooking.dishCooked(cook,meal,h.getLevel(),null);
                if (guest.getMainHandItem().getCount()!=1 || meal.getCount()!=1) return "Wrong bowl cost or cook lost the dish";
                int quarters=0;
                for (var item:guest.getInventory().items) if (EatingPerks.isLeftover(item)) {
                    if (FoodStacks.food(item).calories()!=FoodStacks.food(meal).calories()/4) return "Expected a quarter";
                    quarters++;
                }
                if (quarters!=1) return "Expected exactly one extra serving";
            } finally {
                CompanyGameTest.part(cook,guest);
            }
            return null;
        });
    }
}
