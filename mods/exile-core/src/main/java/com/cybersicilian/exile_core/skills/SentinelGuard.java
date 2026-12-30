package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Sentinel's guarding perks (#2421), beside {@link SentinelPerks} (plate and allies as it defines them):
 * <ul>
 *   <li><b>Interpose</b>: with a shield in either hand, when a foe strikes an ally within 4 blocks you dash to their
 *       side and take the blow yourself (once every ten seconds).</li>
 *   <li><b>Thin Line</b>: raise your shield (standing, not crouched) with a foe within 8 blocks, and for ten seconds any
 *       foe that comes within 3 blocks is thrown back (once a fight).</li>
 *   <li><b>Drag to Safety</b>: use an empty hand on an ally under a quarter health and they're dragged along behind you
 *       as you walk, until they're back over half, too far, or you use them again.</li>
 *   <li><b>Dead Weight</b>: in plate, no creature can grab, lift or carry you off (it can't make you its rider).</li>
 * </ul>
 */
public final class SentinelGuard {
    public static final String INTERPOSE = "sentinel.interpose", THIN_LINE = "sentinel.thin_line",
            DRAG = "sentinel.drag_to_safety", DEAD_WEIGHT = "sentinel.dead_weight";
    static final double INTERPOSE_REACH = 4, LINE_TRIGGER = 8, LINE_REACH = 3, DRAG_LEASH = 4, DRAG_GAP = 1.5;
    static final int INTERPOSE_EVERY = 200, LINE_TICKS = 200, LINE_EVERY = 1200;

    /** Thin Line: game time each holder's line falls. */
    private static final Map<UUID, Long> LINE = new ConcurrentHashMap<>();
    /** Drag to Safety: dragger to the ally dragged. */
    private static final Map<UUID, UUID> DRAGGING = new ConcurrentHashMap<>();
    /** Interpose's own blow, so the guard's hit never sets off another interpose. */
    private static boolean taking;

    private SentinelGuard() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(SentinelGuard::onIncoming);
        NeoForge.EVENT_BUS.addListener(SentinelGuard::onRaise);
        NeoForge.EVENT_BUS.addListener(SentinelGuard::onUse);
        NeoForge.EVENT_BUS.addListener(SentinelGuard::onTick);
        NeoForge.EVENT_BUS.addListener(SentinelGuard::onMount);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            LINE.remove(e.getEntity().getUUID());
            DRAGGING.remove(e.getEntity().getUUID());
        });
    }

    private static boolean has(ServerPlayer p, String perk) { return NicheActs.real(p) && ExileSkills.has(p, perk); }

    private static boolean shielded(ServerPlayer p) {
        return p.getMainHandItem().getItem() instanceof ShieldItem || p.getOffhandItem().getItem() instanceof ShieldItem;
    }

    /** Interpose. After Cover (SentinelPerks), which takes the blow on a raised shield without a dash. */
    private static void onIncoming(LivingIncomingDamageEvent e) {
        LivingEntity hit = e.getEntity();
        DamageSource src = e.getSource();
        if (taking || e.isCanceled() || e.getAmount() <= 0 || hit.level().isClientSide()
                || !(src.getEntity() instanceof LivingEntity foe)) return;
        for (ServerPlayer guard : hit.level().getEntitiesOfClass(ServerPlayer.class, hit.getBoundingBox().inflate(INTERPOSE_REACH),
                g -> g != foe && g.isAlive() && SentinelPerks.ally(g, hit) && shielded(g) && has(g, INTERPOSE))) {
            if (!NicheActs.rationed(guard, "interpose", INTERPOSE_EVERY)) continue;
            Vec3 toward = foe.position().subtract(hit.position()).multiply(1, 0, 1);
            Vec3 spot = hit.position().add(toward.lengthSqr() < 1e-4 ? Vec3.ZERO : toward.normalize().scale(0.8));
            if (guard.level().noCollision(guard, guard.getBoundingBox().move(spot.subtract(guard.position())))) {
                guard.teleportTo(spot.x, spot.y, spot.z);
            }
            float amount = e.getAmount();
            e.setCanceled(true);
            guard.level().playSound(null, guard.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1.0F, 0.9F);
            taking = true;
            try {
                guard.hurt(src, amount);
            } finally {
                taking = false;
            }
            return;
        }
    }

    /** Thin Line: the shield goes up with foes about. Crouched, the raise is War Cry's instead. */
    private static void onRaise(LivingEntityUseItemEvent.Start e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(e.getItem().getItem() instanceof ShieldItem) || p.isCrouching()
                || !has(p, THIN_LINE)) return;
        boolean foes = !p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(LINE_TRIGGER),
                m -> m instanceof Enemy && m.isAlive()).isEmpty();
        if (!foes || !FightUses.spend(p, THIN_LINE)) return;
        LINE.put(p.getUUID(), p.level().getGameTime() + LINE_TICKS);
        p.level().playSound(null, p.blockPosition(), SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.6F, 0.6F);
    }

    /** Drag to Safety: take hold of a downed ally, or let go. */
    private static void onUse(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND || !p.getMainHandItem().isEmpty()
                || !(e.getTarget() instanceof ServerPlayer ally) || !SentinelPerks.ally(p, ally)) return;
        if (ally.getUUID().equals(DRAGGING.get(p.getUUID()))) {
            DRAGGING.remove(p.getUUID());
        } else if (ally.getHealth() < ally.getMaxHealth() / 4 && has(p, DRAG)) {
            DRAGGING.put(p.getUUID(), ally.getUUID());
        } else {
            return;
        }
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.level().isClientSide()) return;
        Long until = LINE.get(p.getUUID());
        if (until != null) {
            if (p.level().getGameTime() >= until || !p.isAlive()) LINE.remove(p.getUUID());
            else holdLine(p);
        }
        UUID dragged = DRAGGING.get(p.getUUID());
        if (dragged != null) drag(p, dragged);
    }

    private static void holdLine(ServerPlayer p) {
        double reach = p.entityInteractionRange();
        for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(reach),
                m -> m instanceof Enemy && m.isAlive() && m.distanceToSqr(p) <= reach * reach && !p.isAlliedTo(m))) {
            Vec3 away = m.position().subtract(p.position()).multiply(1, 0, 1);
            if (away.lengthSqr() < 1e-4) away = Vec3.directionFromRotation(0, p.getYRot());
            away = away.normalize();
            Vec3 speed = m.getDeltaMovement();
            m.getNavigation().stop();
            m.setDeltaMovement(speed.add(away.scale(Math.max(0, .45 - speed.dot(away)))));
            m.hurtMarked = true;
        }
    }

    private static void drag(ServerPlayer p, UUID id) {
        if (!(p.serverLevel().getEntity(id) instanceof ServerPlayer ally) || !ally.isAlive() || !p.isAlive()
                || !SentinelPerks.ally(p, ally) || ally.getHealth() > ally.getMaxHealth() / 2 || ally.distanceTo(p) > DRAG_LEASH || !p.getMainHandItem().isEmpty()) {
            DRAGGING.remove(p.getUUID());
            return;
        }
        Vec3 behind = p.position().subtract(p.getLookAngle().multiply(1, 0, 1).normalize().scale(DRAG_GAP));
        Vec3 to = behind.subtract(ally.position()).multiply(1, 0, 1);
        if (to.lengthSqr() < 0.25) return;
        ally.setDeltaMovement(to.normalize().scale(Math.min(0.35, to.length() * 0.3)).add(0, ally.getDeltaMovement().y, 0));
        ally.hurtMarked = true;
    }

    public static boolean anchored(Player player) {
        return player instanceof ServerPlayer p && SentinelPerks.plated(p) && has(p, DEAD_WEIGHT);
    }

    /** Dead Weight. */
    private static void onMount(EntityMountEvent e) {
        if (e.isMounting() && e.getEntityMounting() instanceof ServerPlayer p && e.getEntityBeingMounted() instanceof Enemy
                && anchored(p)) {
            e.setCanceled(true);
        }
    }
}
