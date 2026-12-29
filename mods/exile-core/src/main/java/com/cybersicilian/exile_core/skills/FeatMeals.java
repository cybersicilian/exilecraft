package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.cue.Cue;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.tags.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import static com.cybersicilian.exile_core.skills.PerkAction.*;
import com.cybersicilian.exile_core.stamina.Stamina;
import com.cybersicilian.exile_core.body.BodyTemperature;
import static com.cybersicilian.exile_core.skills.FeatKit.*;
import com.cybersicilian.exile_core.food.FoodStacks;
import net.minecraft.world.item.alchemy.*;
import net.minecraft.world.entity.monster.Enemy;

public final class FeatMeals {
    private FeatMeals() {}
    static void init() {
        NeoForge.EVENT_BUS.addListener(FeatMeals::finish);
        NeoForge.EVENT_BUS.addListener(FeatMeals::before);
        NeoForge.EVENT_BUS.addListener(FeatMeals::effect);
        NeoForge.EVENT_BUS.addListener(FeatMeals::hurt);
        ServerPerkTicks.add(e -> tick((ServerPlayer) e.getEntity()));
        act("grace", "Say grace over food.", c -> c.h.has(DataComponents.FOOD), c -> {
            for (ServerPlayer p : near(c.p, ServerPlayer.class, 8))
                if (Fellows.sameParty(c.p, p))
                    start(p, "graceMeal", 600);
            return c.buff("graceMeal", 600);
        });
        act("shared_crust", "Offer bread to someone.",
                c -> c.h.is(Items.BREAD) && c.living != null && !(c.living instanceof Enemy), c -> {
                    var bread = c.h.split(1);
                    if (c.target instanceof ServerPlayer q)
                        give(q, bread);
                    else
                        c.living.heal(2);
                    c.data.putUUID("fedFriend", c.target.getUUID());
                    return c.buff("truceMeal", 24000);
                });
        act("taster", "Sample food or drink.", c -> edible(c.h), c -> taste(c));
        act("spit_take", "Prepare to spit out your next bite.",
                c -> c.h.has(DataComponents.FOOD), c -> c.buff("spit", 200));
        act("cud", "Chew over your last meal.",
                c -> c.data.contains("mealDay") && c.data.getLong("mealDay") == day(c.p), c -> {
                    if (!ready(c.p, "chew", 600))
                        return false;
                    c.p.removeEffect(MobEffects.CONFUSION);
                    c.p.removeEffect(MobEffects.HUNGER);
                    Stamina.restore(c.p, 4);
                    sound(c.p, SoundEvents.GENERIC_EAT, 1);
                    return true;
                });
        act("stone_soup", "Boil a stone over a fire with an off-hand water bottle.",
                c -> c.h.is(Items.STONE) && water(c.o) && hearth(c.s), c -> {
                    c.o.shrink(1);
                    give(c.p, new ItemStack(Items.GLASS_BOTTLE));
                    BodyTemperature.warmFor(c.p, 1200);
                    c.p.getFoodData().eat(2, .2f);
                    return c.make(new ItemStack(Items.BOWL));
                });
        act("rain_catcher", "Catch rain in your hands.",
                c -> c.l.isRainingAt(c.p.blockPosition()) && c.h.isEmpty(), c -> {
                    if (!ready(c.p, "rainSip", 300))
                        return false;
                    drink(c.p);
                    sound(c.p, SoundEvents.GENERIC_DRINK, 1);
                    return true;
                });
    }
    static boolean edible(ItemStack s) {
        return s.has(DataComponents.FOOD) || s.getUseAnimation() == UseAnim.DRINK;
    }
    static boolean water(ItemStack s) {
        return s.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.WATER);
    }
    public static boolean safe(ServerPlayer p, ItemStack s) {
        return feat(p, "sweet_tooth") && is(s, ".*(sugar|sweet_berries|honey|candy|cake).*")
                || feat(p, "raw_fish") && is(s, "cod|salmon|.*raw_fish")
                && FoodStacks.stage(s, FoodStacks.today(p.level())).ordinal() <= 1
                || feat(p, "forager_s_gut") && is(s, ".*(mushroom|berr|root|tuber|fungus).*");
    }
    static boolean taste(PerkAction c) {
        var warnings = new ArrayList<Component>();
        var contents = c.h.get(DataComponents.POTION_CONTENTS);
        if (contents != null)
            contents.getAllEffects().forEach(m -> warnings.add(Component.translatable(m.getDescriptionId())));
        var food = c.h.get(DataComponents.FOOD);
        if (food != null)
            for (var possible : food.effects())
                warnings.add(Component.translatable(possible.effect().getDescriptionId()));
        if (FoodStacks.food(c.h) != null)
            warnings.add(
                    Component.literal(FoodStacks.stage(c.h, FoodStacks.today(c.l)).name().toLowerCase(Locale.ROOT)));
        var brew = com.cybersicilian.exile_core.alchemy.BrewItem.brew(c.h);
        if (brew != null)
            warnings.add(Component.literal(brew.effects().toString()));
        if (is(c.h, ".*(poison|opium|drug|sleeping).*"))
            warnings.add(Component.literal("☠"));
        if (warnings.isEmpty())
            return c.say("✓");
        Cue.read(c.p, warnings);
        return true;
    }
    static void before(LivingEntityUseItemEvent.Tick e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getDuration() <= 2 && e.getDuration() > 0
                && feat(p, "spit_take") && active(p, "spit") && e.getItem().has(DataComponents.FOOD)) {
            state(p).remove("spit");
            var item = e.getItem().split(1);
            p.stopUsingItem();
            p.drop(item, false);
        }
    }
    static void drink(ServerPlayer p) {
        Stamina.restore(p, 6);
        p.removeEffect(MobEffects.HUNGER);
        if (feat(p, "camel"))
            start(p, "quenched", 24000);
    }
    static void finish(LivingEntityUseItemEvent.Finish e) {
        if (!(e.getEntity() instanceof ServerPlayer p))
            return;
        var item = e.getItem();
        if (water(item) && feat(p, "camel"))
            drink(p);
        if (!edible(item))
            return;
        if (feat(p, "dry_mouth") && is(item, ".*(salt|brine).*"))
            drink(p);
        if (feat(p, "hot_mouth") && is(item, ".*(pepper|hot|chili|soup|tea).*")) {
            p.clearFire();
            BodyTemperature.coolFor(p, 300);
        }
        if (feat(p, "clean_bowl") && is(e.getResultStack(), "bowl|bone|.*scraps"))
            e.setResultStack(ItemStack.EMPTY);
        if (feat(p, "guest_right") && !p.level().canSeeSky(p.blockPosition())) {
            pin(p, "guest", p.blockPosition());
            start(p, "guestRight", 12000);
        }
        if (!item.has(DataComponents.FOOD))
            return;
        state(p).putLong("mealDay", day(p));
        if (active(p, "graceMeal"))
            for (ServerPlayer q : near(p, ServerPlayer.class, 8))
                if (active(q, "graceMeal") && Fellows.sameParty(p, q)) {
                    var food = item.get(DataComponents.FOOD);
                    int diff = p.getFoodData().getFoodLevel() - q.getFoodData().getFoodLevel();
                    if (diff > 0)
                        q.getFoodData().eat(Math.min(diff, food.nutrition()), food.saturation());
                }
    }
    static void effect(MobEffectEvent.Applicable e) {
        if (!(e.getEntity() instanceof ServerPlayer p))
            return;
        var type = e.getEffectInstance().getEffect();
        if (type != MobEffects.POISON && type != MobEffects.HUNGER && type != MobEffects.CONFUSION)
            return;
        if (p.isUsingItem()
                && (safe(p, p.getUseItem())
                        || feat(p, "dry_mouth") && is(p.getUseItem(), ".*(salt|brine).*") && type == MobEffects.HUNGER))
            e.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
    }
    static void hurt(LivingIncomingDamageEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p))
            return;
        if (e.getSource().getEntity() instanceof LivingEntity attacker
                && (active(p, "truceMeal") && attacker.getUUID().equals(state(p).getUUID("fedFriend"))
                        || active(p, "guestRight") && !p.level().canSeeSky(p.blockPosition())
                                && close(p, pin(p, "guest"), 8)))
            e.setCanceled(true);
        if (p.isUsingItem() && feat(p, "hot_mouth") && edible(p.getUseItem())
                && e.getSource().is(DamageTypeTags.IS_FIRE))
            e.setCanceled(true);
    }
    static void tick(ServerPlayer p) {
        if (p.tickCount % 60 == 0 && feat(p, "camel") && active(p, "quenched")) {
            if (BodyTemperature.strain(p) > 0)
                BodyTemperature.coolFor(p, 80);
            Stamina.restore(p, 1);
        }
    }
}
