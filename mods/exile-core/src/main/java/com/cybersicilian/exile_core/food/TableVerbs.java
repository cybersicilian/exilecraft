package com.cybersicilian.exile_core.food;

import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.animal.Bee;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;

/**
 * The cuisine table effects (#2191): six verbs a kitchen's dishes give, none a brew gives. Which kitchen gives which is
 * data ({@code tools/progression/generators/food/dish_stats.py} CUISINE_EFFECTS); what each does is here.
 * <ul>
 *   <li>{@code stone_brow} (cave kitchens): falling blocks and dripstone don't hurt you.</li>
 *   <li>{@code grave_blood} (Goety's graveyard kitchen): wither doesn't take hold.</li>
 *   <li>{@code sea_legs} (sailors' kitchens): you never get dizzy or seasick (no nausea).</li>
 *   <li>{@code bee_friend} (bakers and sweet-makers): bees never turn on you, so a hive is taken without smoke.</li>
 *   <li>{@code thorn_walk} (wood and orchard kitchens): berry bushes, cacti and thorns don't hurt you.</li>
 *   <li>{@code strong_gut} (fermenting kitchens): spoiled and raw food don't make you sick ({@link FoodPoisoningEvent}).</li>
 * </ul>
 * The late tables' verbs (docs/late-tables.md) act here too:
 * <ul>
 *   <li>{@code jaw_walk} (the Deep Table, Act 6): the Otherside's sculk jaws don't close on you. Geysers and tendrils
 *       still act, so the floor is still read.</li>
 *   <li>{@code light_bones} (the Void Table, Act 8): when Levitation leaves you (a shulker's lift running out, or milk),
 *       you drift down for {@link #DRIFT_TICKS} instead of falling: a shulker's bullet becomes a way up an End city.</li>
 * </ul>
 */
public final class TableVerbs {
    @SubscribeEvent
    public void onHurt(LivingIncomingDamageEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        DamageSource s = e.getSource();
        if ((s.is(DamageTypes.FALLING_BLOCK) || s.is(DamageTypes.FALLING_STALACTITE) || s.is(DamageTypes.STALAGMITE))
                && TableEffects.has(p, TableEffects.STONE_BROW)) e.setCanceled(true);
        else if (thorny(s) && TableEffects.has(p, TableEffects.THORN_WALK)) e.setCanceled(true);
        else if (jaws(s) && TableEffects.has(p, TableEffects.JAW_WALK)) e.setCanceled(true);
    }

    /** A sculk jaw's bite: Deeper and Darker's own damage type for it (its id names the jaw). */
    private static boolean jaws(DamageSource s) {
        return s.typeHolder().unwrapKey().map(k -> k.location().getNamespace().equals("deeperdarker")
                && k.location().getPath().contains("jaw")).orElse(false);
    }

    /** A thorn's prick: a berry bush, a cactus, or a modded thorn (the Twilight Forest's). Not the Thorns enchantment. */
    private static boolean thorny(DamageSource s) {
        if (s.is(DamageTypes.SWEET_BERRY_BUSH) || s.is(DamageTypes.CACTUS)) return true;
        return s.typeHolder().unwrapKey().map(k -> !k.location().getNamespace().equals("minecraft")
                && k.location().getPath().contains("thorn")).orElse(false);
    }

    @SubscribeEvent
    public void onEffect(MobEffectEvent.Applicable e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        Holder<MobEffect> fx = e.getEffectInstance().getEffect();
        if (fx.is(MobEffects.CONFUSION) && TableEffects.has(p, TableEffects.SEA_LEGS)
                || fx.is(MobEffects.WITHER) && TableEffects.has(p, TableEffects.GRAVE_BLOOD)) {
            e.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    /** How long light bones drift after a lift lets go: ten seconds, enough to come down an End city's tower. */
    static final int DRIFT_TICKS = 200;

    /** Levitation running out sets a diner with light bones drifting. */
    @SubscribeEvent
    public void onLiftEnds(MobEffectEvent.Expired e) {
        if (e.getEffectInstance() != null && e.getEffectInstance().getEffect().is(MobEffects.LEVITATION)) drift(e.getEntity());
    }

    /** Levitation taken off early (milk) does the same. */
    @SubscribeEvent
    public void onLiftRemoved(MobEffectEvent.Remove e) {
        if (e.getEffect().is(MobEffects.LEVITATION)) drift(e.getEntity());
    }

    private static void drift(net.minecraft.world.entity.LivingEntity entity) {
        if (entity instanceof ServerPlayer p && TableEffects.has(p, TableEffects.LIGHT_BONES)) {
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.SLOW_FALLING, DRIFT_TICKS, 0, false, false, true));
        }
    }

    @SubscribeEvent
    public void onTarget(LivingChangeTargetEvent e) {
        if (e.getEntity() instanceof Bee && e.getNewAboutToBeSetTarget() instanceof ServerPlayer p
                && TableEffects.has(p, TableEffects.BEE_FRIEND)) e.setCanceled(true);
    }

    /** Before the sickness system takes it up: a strong gut never sickens. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onPoisoning(FoodPoisoningEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && TableEffects.has(p, TableEffects.STRONG_GUT)) e.setCanceled(true);
    }
}
