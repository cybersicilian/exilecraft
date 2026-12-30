package com.cybersicilian.exile_core.skills.superskill;

import com.cybersicilian.exile_core.event.NicheActs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Naturalist's perks (beasts), Wayfarer's (the road) and Survivor's (camp and the last quarter of your health). */
public final class WildPerks {
    static final float LONG_DROP = 4, QUARTER = 0.25F;
    static final int RUN = 80, RISE_EVERY = 20, DEAD_EVERY = 1200, CAMP = 4;

    // ---- Naturalist ---------------------------------------------------------------------------------------------

    /** Soft Hooves: read as harm, since a horse's own fall never reaches the fall event. */
    @SubscribeEvent
    public void onBeastFall(LivingIncomingDamageEvent e) {
        if (!(e.getEntity() instanceof Animal beast) || !e.getSource().is(DamageTypeTags.IS_FALL)) return;
        boolean kept = SuperPerks.has(beast.getLeashHolder(), "naturalist.soft_hooves");
        for (Entity rider : beast.getPassengers()) kept |= SuperPerks.has(rider, "naturalist.soft_hooves");
        if (kept) e.setCanceled(true);
    }

    /** Mend Beast: its own food makes a hurt animal whole, one to a feeding. */
    @SubscribeEvent
    public void onFeed(PlayerInteractEvent.EntityInteract e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getTarget() instanceof Animal beast) || !beast.isAlive()
                || beast.getHealth() >= beast.getMaxHealth() || !beast.isFood(e.getItemStack())
                || !SuperPerks.has(e.getEntity(), "naturalist.mend_beast")) return;
        beast.setHealth(beast.getMaxHealth());
        beast.level().broadcastEntityEvent(beast, EntityEvent.IN_LOVE_HEARTS);
        e.getItemStack().consume(1, e.getEntity());
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    /** Rise Up: the beasts that fight turn on what hurt you. */
    private static void riseUp(ServerPlayer p, LivingEntity foe) {
        if (foe == p || !SuperPerks.has(p, "naturalist.rise_up") || !NicheActs.rationed(p, "rise_up", RISE_EVERY)) return;
        for (Animal beast : p.serverLevel().getEntitiesOfClass(Animal.class, p.getBoundingBox().inflate(SuperPerks.COMPANY))) {
            if (beast.distanceToSqr(p) > SuperPerks.COMPANY * SuperPerks.COMPANY || !(beast instanceof NeutralMob) || beast == foe || !beast.isAlive() || beast.isBaby() || beast.isAlliedTo(foe)
                    || beast instanceof TamableAnimal t && (t.isOrderedToSit() || t.isOwnedBy(foe))) continue;
            beast.setTarget(foe);
        }
    }

    // ---- Wayfarer -----------------------------------------------------------------------------------------------

    @SubscribeEvent
    public void onLand(LivingFallEvent e) {
        if (e.getDistance() > LONG_DROP && SuperPerks.has(e.getEntity(), "wayfarer.hit_the_ground_running")) SuperPerks.run(e.getEntity(), RUN);
    }

    /** Safe Passage: riding, sailing or gliding yourself, or near a Fellow Traveller who is. */
    static boolean travels(ServerPlayer p) {
        if (moving(p) && SuperPerks.has(p, "wayfarer.safe_passage")) return true;
        for (Player other : p.level().players()) {
            if (other != p && moving(other) && other.distanceToSqr(p) <= SuperPerks.COMPANY * SuperPerks.COMPANY
                    && SuperPerks.has(other, "wayfarer.fellow_travellers") && SuperPerks.has(other, "wayfarer.safe_passage")) return true;
        }
        return false;
    }

    private static boolean moving(Player p) { return p.isPassenger() || p.isFallFlying(); }

    // ---- Survivor -----------------------------------------------------------------------------------------------

    /** Camp Cure: a meal by a lit campfire lifts the first harmful effect medicine could. */
    @SubscribeEvent
    public void onEat(LivingEntityUseItemEvent.Finish e) {
        if (!e.getItem().has(DataComponents.FOOD) || !SuperPerks.has(e.getEntity(), "survivor.camp_cure")) return;
        ServerPlayer p = (ServerPlayer) e.getEntity();
        for (MobEffectInstance i : p.getActiveEffects()) {
            if (i.getEffect().value().getCategory() != MobEffectCategory.HARMFUL || !SuperPerks.passing(i)) continue;
            if (byCampfire(p)) p.removeEffect(i.getEffect());
            return;
        }
    }

    private static boolean byCampfire(ServerPlayer p) {
        BlockPos at = p.blockPosition();
        for (BlockPos b : BlockPos.betweenClosed(at.offset(-CAMP, -2, -CAMP), at.offset(CAMP, 2, CAMP))) {
            BlockState s = p.level().getBlockState(b);
            if (s.is(BlockTags.CAMPFIRES) && s.getOptionalValue(CampfireBlock.LIT).orElse(false)) return true;
        }
        return false;
    }

    @SubscribeEvent
    public void onEffect(MobEffectEvent.Applicable e) {
        var effect = e.getEffectInstance().getEffect();
        if ((effect.is(MobEffects.POISON) || effect.is(MobEffects.WITHER)) && low(e.getEntity())
                && SuperPerks.has(e.getEntity(), "survivor.too_stubborn")) e.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
    }

    private static boolean low(LivingEntity e) { return e.getHealth() < e.getMaxHealth() * QUARTER; }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onHurt(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post e) {
        if (e.getNewDamage() <= 0 || !(e.getEntity() instanceof ServerPlayer p) || !p.isAlive() || !NicheActs.real(p)) return;
        if (e.getSource().getEntity() instanceof LivingEntity foe) riseUp(p, foe);
        if (p.isShiftKeyDown() && low(p) && SuperPerks.has(p, "survivor.left_for_dead")
                && NicheActs.rationed(p, "left_for_dead", DEAD_EVERY)) Truce.call(p, SuperPerks.COMPANY);
    }
}
