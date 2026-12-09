package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.event.EntityTicks;
import net.minecraft.server.level.ServerLevel;
import com.cybersicilian.exile_core.stamina.Stamina;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * The flasks' combat verbs (#97; Alchemy tab: flasks carry verbs, not numbers). Each reads its custom effect's grade
 * through {@link AlchemyEffects#level}, so the roster ({@code exile/alchemy_effects/roster.json}) decides who has it:
 * <ul>
 *   <li>steadfast: no knockback while it lasts</li>
 *   <li>fletch: your arrows fly flat for {@link #FLAT_TICKS} ticks (two seconds, past any bow's useful range), then
 *       fall as usual</li>
 *   <li>heft: a foe you knock into a wall slams into it, taking wall damage by the flask's grade</li>
 *   <li>keen: a swing that wasn't critical becomes one, 10% a grade (#86)</li>
 *   <li>thrift: one arrow in five comes back to the quiver as it leaves the bow; that arrow can't be picked up (#86)</li>
 *   <li>fury: your attacks can't be interrupted: hits don't knock you off your swing (no knockback, as steadfast), and
 *       swings don't tire you (no stamina spent on melee while it lasts)</li>
 * </ul>
 */
public final class FlaskVerbs {
    static final String STEADFAST = "steadfast", FLETCH = "fletch", HEFT = "heft", FURY = "fury", KEEN = "keen", THRIFT = "thrift";
    /** Keen: this much more chance per grade to land a critical hit; thrift: this chance an arrow comes back. */
    static final double KEEN_CHANCE = 0.10, THRIFT_CHANCE = 0.20;
    static final int FLAT_TICKS = 40;
    /** Ticks after a heft hit in which hitting a wall still counts as the slam. */
    static final int SLAM_TICKS = 6;
    private static final String FLAT_TAG = "exile_core.fletch";
    /** Foes knocked by a heft hit: the game tick the slam window closes, and the flask's grade. */
    private final Map<LivingEntity, long[]> knocked = new WeakHashMap<>();

    public FlaskVerbs() {
        EntityTicks.server(AbstractArrow.class, FlaskVerbs::unflatten);
        EntityTicks.server(LivingEntity.class, this::slam);
        Stamina.freeSwings(p -> AlchemyEffects.level(p, FURY) > 0);
    }

    @SubscribeEvent
    public void onKnockBack(LivingKnockBackEvent e) {
        if (e.getEntity() instanceof ServerPlayer p
                && (AlchemyEffects.level(p, STEADFAST) > 0 || AlchemyEffects.level(p, FURY) > 0)) e.setCanceled(true);
    }

    @SubscribeEvent
    public void onArrow(EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide() || e.loadedFromDisk() || !(e.getEntity() instanceof AbstractArrow arrow)) return;
        if (!(arrow.getOwner() instanceof ServerPlayer p)) return;
        if (AlchemyEffects.level(p, FLETCH) > 0) {
            arrow.setNoGravity(true);
            arrow.addTag(FLAT_TAG);
        }
        if (AlchemyEffects.level(p, THRIFT) > 0 && arrow.pickup == AbstractArrow.Pickup.ALLOWED
                && p.getRandom().nextDouble() < THRIFT_CHANCE) {
            arrow.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
            p.getInventory().placeItemBackInInventory(arrow.getPickupItemStackOrigin().copyWithCount(1));
        }
    }

    @SubscribeEvent
    public void onCrit(CriticalHitEvent e) {
        if (e.isCriticalHit() || !(e.getEntity() instanceof ServerPlayer p)) return;
        int grade = AlchemyEffects.level(p, KEEN);
        if (grade > 0 && p.getRandom().nextDouble() < KEEN_CHANCE * grade) {
            e.setCriticalHit(true);
            e.setDamageMultiplier(Math.max(e.getDamageMultiplier(), 1.5f));
        }
    }

    private static void unflatten(AbstractArrow arrow, ServerLevel level) {
        if (arrow.getTags().contains(FLAT_TAG) && arrow.tickCount >= FLAT_TICKS) {
            arrow.setNoGravity(false);
            arrow.removeTag(FLAT_TAG);
        }
    }

    private void slam(LivingEntity foe, ServerLevel level) {
        if (knocked.isEmpty()) return;
        long[] slam = knocked.get(foe);
        if (slam == null) return;
        if (level.getGameTime() > slam[0] || !foe.isAlive()) knocked.remove(foe);
        else if (foe.horizontalCollision) {
            knocked.remove(foe);
            foe.hurt(foe.damageSources().flyIntoWall(), 2f * slam[1]);
        }
    }

    /** A heft hit opens a short window in which the knocked foe hitting a wall takes the slam. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onHit(LivingDamageEvent.Post e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || e.getSource().getDirectEntity() != p) return;
        int grade = AlchemyEffects.level(p, HEFT);
        LivingEntity foe = e.getEntity();
        if (grade > 0 && foe != p && foe.isAlive()) knocked.put(foe, new long[] {foe.level().getGameTime() + SLAM_TICKS, grade});
    }
}
