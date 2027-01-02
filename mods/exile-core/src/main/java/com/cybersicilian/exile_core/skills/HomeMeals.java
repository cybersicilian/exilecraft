package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.FoodTable;
import com.cybersicilian.exile_core.food.EatingPerks;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.food.FoodStamp;
import com.cybersicilian.exile_core.house.Houses;
import com.cybersicilian.exile_core.shop.ShopPrice;
import com.cybersicilian.exile_core.shop.ShopValues;
import com.cybersicilian.exile_core.sky.LocalSky;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import static com.cybersicilian.exile_core.skills.PerkAction.*;

/** Reserve a bowl and a remaining ingredient after eating. It keeps ageing if left at home. */
final class HomeMeals {
    static final String POT = "supperPot";
    private HomeMeals() {}

    static void register() {
        recipe("hosting.next_day_stew", "a spare root vegetable or leftover and a plain bowl off hand",
                "After eating a dish, set aside food at a home table. Return empty-handed after sunrise.",
                HomeMeals::canUse, HomeMeals::stew);
    }

    static boolean bowl(ItemStack s) {
        return s.is(Items.BOWL) && ItemStack.isSameItemSameComponents(s,new ItemStack(Items.BOWL));
    }

    static boolean table(PerkAction c) {
        return c.edit() && Houses.inHome(c.p,c.p.blockPosition()) && Houses.inHome(c.p,c.b) && EatingPerks.isTable(c.s);
    }

    static boolean clean(ServerPlayer p, ItemStack s) {
        return !s.isEmpty() && !ShopPrice.marked(s) && !ShopValues.holdsContents(s) && !s.has(ExileFood.TOXINS.get())
                && !FoodTable.INSTANCE.durabilityServings(s)
                && FoodStacks.stage(s,FoodStacks.today(p.level())).ordinal() <= Spoilage.Stage.GOOD.ordinal();
    }

    static boolean ingredient(ServerPlayer p, ItemStack s) {
        return (s.is(Items.CARROT) || s.is(Items.POTATO) || s.is(Items.BEETROOT) || EatingPerks.isLeftover(s)
                && FoodStacks.food(s) != null) && clean(p,s);
    }

    static boolean mature(CompoundTag pot, long localDay) {
        return pot.contains("day") && localDay > pot.getLong("day");
    }

    private static boolean canUse(PerkAction c) {
        if (!table(c)) return false;
        if (c.data.contains(POT)) {
            var pot = c.data.getCompound(POT);
            if (!c.h.isEmpty()) return false;
            // Use the original dawn even if a host moves home before breakfast.
            var dim = net.minecraft.resources.ResourceLocation.tryParse(pot.getString("dim"));
            var level = dim == null ? null : c.p.server.getLevel(net.minecraft.resources.ResourceKey.create(
                    net.minecraft.core.registries.Registries.DIMENSION,dim));
            return level == null ? FoodStacks.today(c.l) >= pot.getLong("batch")
                    : mature(pot,LocalSky.localDayAt(level,BlockPos.of(pot.getLong("at"))));
        }
        return ingredient(c.p,c.h) && bowl(c.o) && SharedTable.ateHere(c.p,c.b);
    }

    private static boolean stew(PerkAction c) {
        if (!canUse(c)) return false;
        if (c.data.contains(POT)) {
            var pot = c.data.getCompound(POT);
            var dish = new ItemStack(Items.MUSHROOM_STEW);
            long cooked = Math.min(pot.getLong("batch"),FoodStacks.today(c.l));
            dish.set(ExileFood.STAMP.get(),FoodStamp.of(cooked,0,0,FoodStacks.shelf(FoodStacks.food(dish))));
            c.data.remove(POT);
            c.p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,dish);
            Cue.show(c.p,c.b,dish);
            Hosting.award(c.p,"next_day_stew");
            return true;
        }
        var pot = new CompoundTag();
        pot.putLong("day",LocalSky.localDayAt(c.l,c.b));
        pot.putLong("at",c.b.asLong());
        pot.putString("dim",c.l.dimension().location().toString());
        pot.putLong("batch",FoodStacks.today(c.l)+1);
        c.h.shrink(1);
        c.o.shrink(1);
        c.data.put(POT,pot);
        Cue.done(c.l,c.b);
        return true;
    }

    static boolean nearby(ServerPlayer p, net.minecraft.world.entity.Mob guest) {
        var level = p.serverLevel();
        if (guest.level() != level || !p.hasLineOfSight(guest) || !Houses.inHome(p,p.blockPosition())
                || !Houses.inHome(p,guest.blockPosition())) return false;
        for (var at : BlockPos.betweenClosed(guest.blockPosition().offset(-2,0,-2),guest.blockPosition().offset(2,1,2))) {
            if (level.hasChunkAt(at) && p.position().closerThan(at.getCenter(),4) && Houses.inHome(p,at)
                    && EatingPerks.isTable(level.getBlockState(at)) && level.isEmptyBlock(at.above())) return true;
        }
        return false;
    }
}
