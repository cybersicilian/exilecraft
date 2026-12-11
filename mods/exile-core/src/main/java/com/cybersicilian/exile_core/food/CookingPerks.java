package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile.rules.Food;
import com.cybersicilian.exile.rules.body.Sickness;
import com.cybersicilian.exile.rules.body.Treatments;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.skills.ExileSkills;
import javax.annotation.Nullable;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;

/**
 * Cooking's perks on the dishes themselves (#2421):
 * <ul>
 *   <li>Big Pot: a cooking pot meal its cook holds the perk for serves four ({@link #bigPot}, from the pot's mixin).</li>
 *   <li>Remedy Cook: a dish the holder cooks at the kitchen is a remedy ({@link #REMEDY_KEY}); eaten, it splints the
 *       eater's neediest limb, settles a turning stomach (nausea, food hunger), warms off any frost, and is the
 *       medicinal dish that cures infection ({@code Sickness.Cure.MEDICINAL_DISH}, #80).</li>
 *   <li>Banquet: a dish the holder eats counts as variety for every player eating with them, within {@link #TABLE}
 *       blocks.</li>
 * </ul>
 */
public final class CookingPerks {
    public static final String BIG_POT = "cooking.big_pot", REMEDY_COOK = "cooking.remedy_cook", BANQUET = "cooking.banquet";
    /** Servings a Big Pot meal comes to. */
    static final int SERVES = 4;
    /** Blocks around a Banquet host that count as their table. */
    static final double TABLE = 6;
    /** On a remedy dish's custom data. */
    static final String REMEDY_KEY = "exile_remedy";

    private CookingPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(CookingPerks::onEat);
    }

    /** A pot meal just finished in {@code pot}: its cook's Big Pot brings the {@code made} servings up to four each. */
    public static void bigPot(BlockEntity pot, ItemStack mealSlot, int made) {
        ServerPlayer cook = Vessels.cookOf(pot);
        if (cook == null || made <= 0 || mealSlot.isEmpty() || !ExileSkills.has(cook, BIG_POT)) return;
        int extra = Math.min(made * (SERVES - 1), mealSlot.getMaxStackSize() - mealSlot.getCount());
        if (extra > 0) mealSlot.grow(extra);
    }

    /** A dish {@code cook} just made at a kitchen: a Remedy Cook's dish is marked a remedy. */
    static void remedy(@Nullable ServerPlayer cook, ItemStack dish) {
        if (cook != null && !dish.isEmpty() && ExileSkills.has(cook, REMEDY_COOK)) {
            CustomData.update(DataComponents.CUSTOM_DATA, dish, tag -> tag.putBoolean(REMEDY_KEY, true));
        }
    }

    private static void onEat(LivingEntityUseItemEvent.Finish e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        ItemStack eaten = e.getItem();
        Food food = FoodStacks.food(eaten);
        if (food == null) return;
        if (eaten.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(REMEDY_KEY)) mend(p);
        if (ExileSkills.has(p, BANQUET)) share(p, food);
    }

    /** A remedy dish: splint, settle, warm, and cure an infected wound (the medicinal dish, #80). */
    static void mend(ServerPlayer p) {
        ExileBody.treatNeediest(p, Treatments.Treatment.SPLINT);
        ExileBody.cure(p, Sickness.Cure.MEDICINAL_DISH);
        p.removeEffect(MobEffects.CONFUSION);
        p.removeEffect(MobEffects.HUNGER);
        p.setTicksFrozen(0);
        p.serverLevel().sendParticles(ParticleTypes.HEART, p.getX(), p.getY() + 1.6, p.getZ(), 2, 0.3, 0.2, 0.3, 0);
    }

    /** The host's dish counts as eaten, for variety, by everyone at the table. */
    private static void share(ServerPlayer host, Food food) {
        for (ServerPlayer guest : host.serverLevel().getEntitiesOfClass(ServerPlayer.class, host.getBoundingBox().inflate(TABLE),
                g -> g != host && g.isAlive() && !g.isSpectator())) {
            if (guest.getData(ExileFood.STATE).recordEaten(food.id(), food.tier())) {
                guest.serverLevel().sendParticles(ParticleTypes.HAPPY_VILLAGER, guest.getX(), guest.getY() + 1.6, guest.getZ(),
                        3, 0.3, 0.2, 0.3, 0);
            }
        }
    }
}
