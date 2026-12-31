package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.food.FoodEvents;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FastingGameTest {
    private FastingGameTest() {}

    @GameTest(template = "empty", batch = "perk_verbs")
    public static void travellingOnWaterIsNotAFreeMeal(GameTestHelper h) {
        var p = MockPlayers.trained(MockPlayers.join(h,"water_fast"),h.absolutePos(new BlockPos(2,1,2)),
                Skill.byId("fasting").orElseThrow(),30,"fasting.tighten_the_belt","fasting.water_fast");
        MockPlayers.check(h,List.of(p),() -> {
            var reserve = ExileXp.of(p).calories();
            reserve.setBurn(1);
            reserve.drain(reserve.max());
            if (RestPerks.tighten(p)) return "A belt concealed starvation";
            reserve.eat(100);
            if (!RestPerks.tighten(p) || !RestPerks.steady(p) || RestPerks.onWater(p)) return "Belt failed or started Water Fast";
            if (FoodEvents.burnPerSecond(p,true)<=FoodEvents.burnPerSecond(p,false)) return "Free exertion before water";
            var water = PotionContents.createItemStack(Items.POTION,Potions.WATER);
            NeoForge.EVENT_BUS.post(new LivingEntityUseItemEvent.Finish(p,water,0,new ItemStack(Items.GLASS_BOTTLE)));
            if (!RestPerks.steady(p) || FoodEvents.burnPerSecond(p,true)!=FoodEvents.burnPerSecond(p,false))
                return "Water Fast did not remove the exertion surcharge independently";
            if (reserve.calories()!=100) return "Water or belt created calories";
            RestPerks.ate(p);
            if (RestPerks.steady(p) || RestPerks.onWater(p) || RestPerks.tighten(p)) return "Eating erased the daily limit or retained a fast";
            return null;
        });
    }

    @GameTest(template = "empty", batch = "perk_verbs")
    public static void healingNeedsOnePlayedDay(GameTestHelper h) {
        var p = MockPlayers.trained(MockPlayers.join(h,"fast_day"),h.absolutePos(new BlockPos(2,1,2)),
                Skill.byId("fasting").orElseThrow(),95,RestPerks.BREAK_FAST,OddJobsWaveFourPerks.VISION_QUEST);
        MockPlayers.check(h,List.of(p),() -> {
            ExileBody.hurt(p,BodyPart.LEFT_LEG,2,p.damageSources().fall());
            var before = ExileBody.health(p);
            double health = before==null ? p.getHealth() : before.health(BodyPart.LEFT_LEG);
            var state = PerkAction.state(p);
            state.putInt("fastDay",RestPerks.FAST-1);
            RestPerks.ate(p);
            var early = ExileBody.health(p);
            if ((early==null ? p.getHealth() : early.health(BodyPart.LEFT_LEG))!=health) return "Healed early";
            state.putInt("fastDay",RestPerks.FAST-1);
            state.putInt("fastTicks",RestPerks.FAST-1);
            RestPerks.countFast(p);
            if (state.getInt("fastDay")!=RestPerks.FAST || RestPerks.visionReady(p)) return "Day and vision clocks conflated";
            RestPerks.ate(p);
            var healed = ExileBody.health(p);
            if ((healed==null ? p.getHealth() : healed.health(BodyPart.LEFT_LEG))<=health) return "Meal did not heal";
            if (state.contains("fastDay") || state.contains("fastTicks")) return "Fast did not reset";
            return null;
        });
    }
}
