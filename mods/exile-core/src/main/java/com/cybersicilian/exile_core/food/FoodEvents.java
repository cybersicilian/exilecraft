package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile.rules.Cuisine;
import com.cybersicilian.exile.rules.Food;
import com.cybersicilian.exile.rules.FoodTier;
import com.cybersicilian.exile.rules.SkillRules;
import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.data.FoodTable;
import com.cybersicilian.exile_core.data.PlayerData;
import com.cybersicilian.exile_core.world.PaceTable;
import net.minecraft.network.chat.Component;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Calories in place of hunger (Design tab: Calories and cuisine). Living burns calories; eating refills them and
 * fills the stomach at freshness x dish quality; low calories slow you; at zero, starving hurts. The vanilla food
 * level is kept as a coarse calorie gauge the client can read (never 0, so vanilla starvation never fires; ours
 * does), and the HUD draws calories in place of the hunger bar.
 */
public final class FoodEvents {
    /**
     * Calories burned per second at rest before the world's pace: 1,200 over a 20-minute day. The pace's calorie burn
     * (half, docs/pacing.md) makes it 600 a day, so a full reserve lasts about 5 days idle.
     */
    static final double REST_PER_SECOND = 1.0;
    /** Sprinting and swimming burn this many times the rest rate. */
    static final double EXERTION = 4.0;
    /** Inventory spoilage pass, in seconds. */
    static final int STACK_PASS_SECONDS = 5;

    static final ResourceLocation SLOW_ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "low_calories");
    static final ResourceLocation HEARTS_ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "variety_hearts");

    @SubscribeEvent
    public void onEat(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ItemStack eaten = event.getItem();
        Food food = FoodStacks.food(eaten);
        if (food == null) return;
        // Farmer's Delight dishes apply these in their food components, independently of its soup config.
        // Food completion runs after those components have been applied.
        for (String effect : new String[] {"comfort", "nourishment"}) {
            BuiltInRegistries.MOB_EFFECT.getHolder(ResourceLocation.fromNamespaceAndPath("farmersdelight", effect))
                    .ifPresent(player::removeEffect);
        }
        long now = player.level().getGameTime();
        FoodStamp stamp = eaten.get(ExileFood.STAMP.get());
        Spoilage.Stage stage = stamp == null ? Spoilage.Stage.FRESH : stamp.stage(FoodStacks.today(player.level()));
        int grade = stamp == null ? 0 : stamp.grade();

        PlayerData data = ExileXp.of(player);
        data.calories().eat(food.calories());
        data.stomach().eat(food, Cuisine.mealQuality(stage, grade, ExileFood.CFG));

        FoodState state = player.getData(ExileFood.STATE);
        double heartsBefore = state.varietyHearts();
        if (state.recordEaten(food.id(), food.tier()) && state.varietyHearts() > heartsBefore) {
            // a new heart from variety: hearts rise off you and a warm chime (the heart itself appears in the bar)
            if (player.level() instanceof net.minecraft.server.level.ServerLevel sl) {
                Cue.burst(sl, player.position().add(0, 1.6, 0), net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_RESONATE, 0.6f, 1.4f,
                        net.minecraft.core.particles.ParticleTypes.HEART, 3);
            }
        }

        FoodTable.Entry row = FoodTable.INSTANCE.entry(eaten.getItem());
        if (row != null && row.tableEffect() != null) {
            int cookLevel = stamp == null ? 0 : stamp.cookLevel();
            Cuisine.tableEffect(row.tableEffect(), food.tier(), cookLevel, now, ExileFood.CFG).ifPresent(t -> {
                state.addTableEffect(t);
                // a good table: a contented glow off you; the effect and its time left live on the Ledger's Meals page
                if (player.level() instanceof net.minecraft.server.level.ServerLevel sl) {
                    Cue.burst(sl, player.position().add(0, 1.2, 0), net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, 0.5f, 0.9f,
                            net.minecraft.core.particles.ParticleTypes.WAX_ON, 5);
                }
            });
        }

        double poison = com.cybersicilian.exile.rules.body.Hygiene.poisonChance(Cuisine.poisonChance(food, stage, ExileFood.CFG),
                food.tier(), com.cybersicilian.exile_core.body.Grime.grimy(player));
        if (poison > 0 && player.getRandom().nextDouble() < poison
                && !NeoForge.EVENT_BUS.post(new FoodPoisoningEvent(player, food, stage)).isCanceled()) {
            player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 200));
            player.addEffect(new MobEffectInstance(MobEffects.POISON, 100));
        }
    }

    @SubscribeEvent
    public void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isCreative() || player.isSpectator()) return;
        if (player.tickCount % 20 != 0) return;
        PlayerData data = ExileXp.of(player);
        FoodState state = player.getData(ExileFood.STATE);
        if (com.cybersicilian.exile_core.body.Needs.off(player)) {
            // no calories burned, no starving, no slowdown; the needs' owner (Goety's lich) keeps the vanilla gauge
            setModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), SLOW_ID, 0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
            if (player.tickCount % (20 * STACK_PASS_SECONDS) == 0) FoodStacks.maintain(player.getInventory(), player.level());
            return;
        }
        boolean exerting = player.isSprinting() || player.isSwimming();
        data.calories().drain(PaceTable.current().burn(REST_PER_SECOND * (exerting ? EXERTION : 1.0)));

        // The vanilla food level is a gauge only: 1..20, never 0, so vanilla's own starvation never runs.
        FoodData vanilla = player.getFoodData();
        vanilla.setFoodLevel(1 + (int) Math.floor(data.calories().fraction() * 19));
        vanilla.setSaturation(0);

        long starving = state.tickStarving(data.calories().empty());
        if (Cuisine.starveHurtDue(data.calories().empty(), starving, ExileFood.CFG)) {
            StarvingEvent e = NeoForge.EVENT_BUS.post(new StarvingEvent(player, ExileFood.CFG.starveDamage(), starving));
            if (!e.isCanceled()) player.hurt(player.damageSources().starve(), e.getDamage());
        }

        setModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), SLOW_ID,
                -Cuisine.slowdown(data.calories().fraction(), ExileFood.CFG), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        setModifier(player.getAttribute(Attributes.MAX_HEALTH), HEARTS_ID,
                state.varietyHearts() * 2.0, AttributeModifier.Operation.ADD_VALUE);
        if (player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());

        if (player.tickCount % (20 * STACK_PASS_SECONDS) == 0) FoodStacks.maintain(player.getInventory(), player.level());
    }

    /** Keeps one transient modifier at {@code amount}, removing it at zero. */
    public static void setModifier(AttributeInstance attr, ResourceLocation id, double amount, AttributeModifier.Operation op) {
        if (attr == null) return;
        AttributeModifier old = attr.getModifier(id);
        if (amount == 0) {
            if (old != null) attr.removeModifier(id);
            return;
        }
        if (old != null && old.amount() == amount) return;
        attr.addOrUpdateTransientModifier(new AttributeModifier(id, amount, op));
    }

    /** Salting a raw cut ({@code SaltRecipe}): the progression's "Salt" (#907). */
    @SubscribeEvent
    public void onSalted(PlayerEvent.ItemCraftedEvent event) {
        ItemStack out = event.getCrafting();
        if (event.getEntity() instanceof ServerPlayer player && out.has(com.cybersicilian.exile_core.hunt.pelt.Pelts.SALTED.get())
                && FoodStacks.food(out) != null) {
            com.cybersicilian.exile_core.hints.ExileHints.fire(player, "exile_core:salted", out);
        }
    }

    /** Taking cooked food out of a furnace or smoker is cooking it. */
    @SubscribeEvent
    public void onSmelted(PlayerEvent.ItemSmeltedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ItemStack out = event.getSmelting();
        Food food = FoodStacks.food(out);
        if (food == null || !food.tier().isDish()) return;
        Cooking.dishCooked(player, out, player.level(), null);
    }

    /** Putting raw food on a campfire is campfire cooking; the campfire drops it later with no cook to credit. */
    @SubscribeEvent
    public void onCampfire(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!(player.level().getBlockEntity(event.getPos()) instanceof CampfireBlockEntity campfire)) return;
        ItemStack held = event.getItemStack();
        if (held.isEmpty() || campfire.getCookableRecipe(held).isEmpty()) return;
        if (campfire.getItems().stream().noneMatch(ItemStack::isEmpty)) return;
        ItemStack result = campfire.getCookableRecipe(held).get().value().getResultItem(player.level().registryAccess());
        Food food = FoodStacks.food(result);
        if (food == null || food.tier() == FoodTier.RAW) return;
        if (ExileXp.of(player).starvedOfXp()) return;
        boolean first = ExileXp.of(player).progress().first("cook:" + food.id()) > 1;
        double xp = Cuisine.cookingXp(null, food.tier(), ExileFood.CFG);
        ExileXp.award(player, com.cybersicilian.exile.rules.Skill.COOKING, xp * (first ? SkillRules.FIRST_MULTIPLIER : 1.0));
    }
}
