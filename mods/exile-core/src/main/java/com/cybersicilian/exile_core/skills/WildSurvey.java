package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Cuisine;
import com.cybersicilian.exile.rules.chemistry.Makeup.Property;
import com.cybersicilian.exile_core.body.HerbItem;
import com.cybersicilian.exile_core.chemistry.MakeupData;
import com.cybersicilian.exile_core.critters.CritterNet;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.food.WildHarvest;
import com.cybersicilian.exile_core.gear.BrokenGear;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import static com.cybersicilian.exile_core.skills.PerkAction.*;

final class WildSurvey {
    private WildSurvey() {}

    static boolean rooted(BlockState s) {
        return s.is(BlockTags.SMALL_FLOWERS) || s.is(Blocks.FERN)
                || s.is(Blocks.BROWN_MUSHROOM) || s.is(Blocks.RED_MUSHROOM);
    }

    static boolean sample(PerkAction c) {
        return c.h.is(ItemTags.FLOWERS) || c.h.is(ForagePerks.HERBS) || c.h.getItem() instanceof HerbItem
                || ForagePerks.foraged(c.h) || c.hand(".*(mushroom|berry|berries|herb|root|fern|potato)")
                || FoodStacks.food(c.h) != null;
    }

    static boolean taste(PerkAction c) {
        var stack = c.h;
        var makeup = MakeupData.of(stack);
        var food = FoodStacks.food(stack);
        var effects = stack.getFoodProperties(c.p);
        var lines = new ArrayList<String>();
        if (stack.is(Items.RED_MUSHROOM) || stack.is(Items.WITHER_ROSE) || stack.is(Items.POISONOUS_POTATO)
                || makeup.has(Property.TOXIC) || effects != null && effects.effects().stream().anyMatch(e ->
                e.probability() > 0 && e.effect().getEffect().value().getCategory() == MobEffectCategory.HARMFUL))
            lines.add("Harmful");
        if (food != null) {
            var stage = FoodStacks.stage(stack,FoodStacks.today(c.l));
            lines.add(Cuisine.poisonChance(food,stage,ExileFood.CFG) > 0 ? "Food poisoning risk" : "Food");
        }
        if (stack.getItem() instanceof HerbItem || makeup.has(Property.RESTORATIVE)) lines.add("Medicinal");
        if (stack.is(ForagePerks.HERBS)) lines.add("Tea herb");
        return c.say(lines.isEmpty() ? "Unknown plant" : String.join(" · ",lines));
    }

    static boolean harvestable(BlockState s) {
        if (s.is(Blocks.SWEET_BERRY_BUSH)) return s.getValue(SweetBerryBushBlock.AGE) >= 2;
        if (s.getBlock() instanceof CropBlock crop && !crop.isMaxAge(s)) return false;
        return rooted(s) || WildHarvest.seasonalPatch(s) || s.is(Blocks.SUGAR_CANE)
                || net.minecraft.world.level.block.CaveVines.hasGlowBerries(s);
    }

    static boolean survey(PerkAction c) {
        if (!ready(c.p,"wild_survey",40)) return false;
        var lines = new ArrayList<Component>();
        var seen = new HashSet<Block>();
        var at = c.p.blockPosition();
        for (var pos : BlockSense.near(c.l,at,16,WildSurvey::harvestable,512)) {
            var plant = c.l.getBlockState(pos);
            if (!WildHarvest.inSeason(c.l,pos,plant) || !seen.add(plant.getBlock())) continue;
            if (lines.isEmpty()) NavigationPerks.lead(c.p,pos,400);
            lines.add(plant.getBlock().getName().copy().append(" · " + pos.toShortString()));
            if (lines.size() == 6) break;
        }
        if (lines.isEmpty()) return c.say("No ripe wild plants nearby.");
        Cue.read(c.p,lines);
        return true;
    }

    private static boolean free(ServerPlayer p, Mob mob) {
        return !mob.isLeashed() && !mob.isPassenger() && !mob.isVehicle() && CritterNet.catchable(p,mob);
    }

    static boolean track(PerkAction c) {
        var here = c.b.getCenter();
        var prey = c.l.getEntitiesOfClass(Mob.class,new AABB(c.b).inflate(12),
                m -> m.distanceToSqr(here) <= 144 && free(c.p,m)).stream()
                .min(Comparator.comparingDouble(m -> m.distanceToSqr(here))).orElse(null);
        if (prey == null) return c.say("No fresh tracks nearby.");
        NavigationPerks.lead(c.p,prey.blockPosition(),300);
        Cue.mark(c.p,prey.blockPosition());
        return c.say(prey.getType().getDescription().getString() + " · " + prey.blockPosition().toShortString());
    }

    private static Mob carried(ServerPlayer p) {
        for (var rider : p.getPassengers())
            if (rider instanceof Mob mob && active(mob,"cupped")) return mob;
        return null;
    }

    static boolean canCup(PerkAction c) {
        return c.h.isEmpty() && c.o.isEmpty() && (carried(c.p) != null
                || !c.p.isVehicle() && c.mob != null && free(c.p,c.mob) && allowed(c.p,c.mob.blockPosition()));
    }

    static boolean cup(PerkAction c) {
        Mob rider = carried(c.p);
        if (rider != null) {
            rider.stopRiding();
            state(rider).remove("cupped");
            return true;
        }
        if (!c.mob.startRiding(c.p,true)) return false;
        start(c.mob,"cupped",1200);
        return true;
    }

    static boolean conifer(BlockState s) {
        return (s.is(BlockTags.LOGS) || s.is(TreeFellPerks.BRANCHES))
                && name(s).matches("(.*_)?(spruce|pine|fir)(_[a-z_]+)?");
    }

    static boolean mendable(ItemStack stack) {
        return stack.isDamaged() && BrokenGear.managed(stack) && !BrokenGear.isBroken(stack)
                && (stack.getItem() instanceof BowItem || stack.getItem() instanceof CrossbowItem
                || stack.getItem() instanceof FishingRodItem || stack.getItem() instanceof ShieldItem
                || stack.getItem() instanceof TieredItem tiered && tiered.getTier() == Tiers.WOOD);
    }
}
