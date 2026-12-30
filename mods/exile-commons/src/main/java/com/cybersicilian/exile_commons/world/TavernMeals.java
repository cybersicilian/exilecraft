package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.RoomScan;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.room.RoomTypeRules;
import com.cybersicilian.exile_commons.town.*;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.food.CookingPerks;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.purse.BeadText;
import com.cybersicilian.exile_commons.economy.EconomyData;
import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile_core.world.LevelBlockGrid;
import com.cybersicilian.exile_core.world.RoomSummaries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

final class TavernMeals {
    private TavernMeals() {}
    /** The guest eats a served dish in the same tavern and shares today's errand and the local market rate. */
    static boolean serve(ServerPlayer host,TownspersonEntity guest) {
        var plate=host.getMainHandItem();
        if(!host.isShiftKeyDown() || plate.isEmpty() || guest.isBaby() || !ExileSkills.has(host,CookingPerks.TAVERN_KEEPER))return false;
        var level=host.serverLevel();
        var food=FoodStacks.food(plate);
        if(food==null || !food.tier().isDish() || FoodStacks.stage(plate,FoodStacks.today(level))==Spoilage.Stage.ROTTEN)return false;
        var home=guest.talkTown(level).orElse(null);
        if(home==null)return false;
        var room=RoomScan.scan(new LevelBlockGrid(level),feet(host),RoomScan.DEFAULT_MAX_VOLUME);
        if(!room.enclosed() || !room.interior().contains(feet(guest))
                || RoomTypeRules.classify(RoomSummaries.of(level,room)).best()!=RoomType.TAVERN)return false;
        var market=home.settlement;
        var goods=EconomyData.commodityFor(plate)
                .or(()->DailyTick.goods.get("meals")).orElse(null);
        var request=TownErrands.errand(host,guest);
        if(goods==null && request.isEmpty())return false;
        var portion=host.getAbilities().instabuild?plate.copyWithCount(1):plate.split(1);
        guest.getLookControl().setLookAt(host);
        Cue.show(host,guest.blockPosition(),portion.copy());
        var rest=portion.finishUsingItem(level,guest);
        if(!rest.isEmpty() && FoodStacks.food(rest)==null)host.getInventory().placeItemBackInInventory(rest);
        var line=guest.getName().copy();
        request.ifPresent(ask->line.append(" · ").append(TownErrands.describe(host,ask)));
        if(goods!=null){
            long price=market.market.price(goods,market.target(goods));
            line.append(" · "+goods.id().replace('_',' ')+" "+BeadText.format(price));
        }
        host.displayClientMessage(line,false);
        return true;
    }

    private static Pos feet(Entity e) {
        var b = e.blockPosition();
        return new Pos(b.getX(), b.getY(), b.getZ());
    }

}
