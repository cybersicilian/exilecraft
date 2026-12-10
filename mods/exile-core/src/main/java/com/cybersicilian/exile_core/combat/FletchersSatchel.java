package com.cybersicilian.exile_core.combat;

import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.gear.AmmoSlots;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The Fletcher's satchel (#2985): with it worn, your arrows stuck in foes or in blocks come back to you as you walk
 * past. An arrow in a block within {@link #REACH} is picked up as if touched (vanilla's own pickup: only arrows that
 * could be picked up at all, never a creative or Infinity shot). An arrow that hits a foe is kept on the foe; walk within
 * reach of it and the arrows come back, and if it dies first they fall with its drops. Returned arrows top up a matching
 * ammo slot first. Server only; nothing persists, so arrows in a foe that unloads are lost, as they were before.
 */
public final class FletchersSatchel {
    /** Blocks from the wearer an arrow is gathered at. */
    static final double REACH = 4.0;
    /** Ticks between gathers. */
    static final int EVERY = 10;

    /** An arrow stuck in a foe: whose, and what comes back. */
    record Stuck(UUID owner, ItemStack arrow) {}

    private static final Map<LivingEntity, List<Stuck>> STUCK = new WeakHashMap<>();

    private FletchersSatchel() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(FletchersSatchel::onHurt);
        NeoForge.EVENT_BUS.addListener(FletchersSatchel::onDrops);
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer p && p.tickCount % EVERY == 0 && NicheActs.wears(p, ClassAccessories.SATCHEL)) gather(p);
        });
    }

    /** A satchel-wearer's arrow that hurt a foe stays in it (a piercing arrow flies on, so it doesn't). */
    static void onHurt(LivingDamageEvent.Post e) {
        if (!(e.getSource().getDirectEntity() instanceof AbstractArrow arrow) || arrow.getPierceLevel() > 0
                || arrow.pickup != AbstractArrow.Pickup.ALLOWED || !(arrow.getOwner() instanceof ServerPlayer p)
                || !NicheActs.wears(p, ClassAccessories.SATCHEL)) return;
        ItemStack item = arrow.getPickupItemStackOrigin();
        if (item.is(ItemTags.ARROWS)) stick(e.getEntity(), p, item.copyWithCount(1));
    }

    /** Keeps {@code arrow}, shot by {@code owner}, in {@code foe} until it is gathered or the foe dies. */
    static void stick(LivingEntity foe, ServerPlayer owner, ItemStack arrow) {
        STUCK.computeIfAbsent(foe, k -> new ArrayList<>()).add(new Stuck(owner.getUUID(), arrow));
    }

    /** A dead foe's stuck arrows fall with its drops, whoever shot them. */
    static void onDrops(LivingDropsEvent e) {
        List<Stuck> stuck = STUCK.remove(e.getEntity());
        if (stuck == null) return;
        LivingEntity foe = e.getEntity();
        for (Stuck s : stuck) e.getDrops().add(new ItemEntity(foe.level(), foe.getX(), foe.getY(), foe.getZ(), s.arrow()));
    }

    /** Gathers the wearer's arrows within reach: from blocks, and out of foes. Returns how many came back. */
    static int gather(ServerPlayer p) {
        int back = 0;
        for (AbstractArrow arrow : p.level().getEntitiesOfClass(AbstractArrow.class, p.getBoundingBox().inflate(REACH),
                a -> a.getOwner() == p && a.pickup == AbstractArrow.Pickup.ALLOWED && a.getPickupItemStackOrigin().is(ItemTags.ARROWS))) {
            arrow.playerTouch(p);   // vanilla's pickup: only an arrow at rest in a block goes
            if (arrow.isRemoved()) back++;
        }
        double reach2 = REACH * REACH;
        for (Map.Entry<LivingEntity, List<Stuck>> entry : STUCK.entrySet()) {
            LivingEntity foe = entry.getKey();
            if (foe.level() != p.level() || foe.distanceToSqr(p) > reach2) continue;
            for (Iterator<Stuck> it = entry.getValue().iterator(); it.hasNext(); ) {
                Stuck s = it.next();
                if (!s.owner().equals(p.getUUID())) continue;
                give(p, s.arrow());
                it.remove();
                back++;
            }
        }
        STUCK.values().removeIf(List::isEmpty);
        if (back > 0) p.level().playSound(null, p.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.3f, 1.4f);
        return back;
    }

    private static void give(ServerPlayer p, ItemStack arrow) {
        AmmoSlots.topUp(p, arrow);
        if (!arrow.isEmpty() && !p.getInventory().add(arrow)) p.drop(arrow, false);
    }
}
