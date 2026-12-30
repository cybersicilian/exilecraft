package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.stamina.Stamina;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Sentinel's perks: the shield, plate armour, and standing between a foe and an ally. "Plate" is armour worth
 * {@link #PLATE} points or more (a full iron suit); an ally is a party member or your own tamed animal.
 * Interpose, Thin Line, Drag to Safety and Dead Weight are in {@link SentinelGuard}; Shield Up also needs the roll input and server hooks.
 */
public final class SentinelPerks {
    public static final String SHIELD_REST = "sentinel.shield_rest", LOCK_SHIELDS = "sentinel.lock_shields", BASH = "sentinel.bash",
            BULWARK = "sentinel.bulwark_stance", REBUFF = "sentinel.rebuff", AEGIS = "sentinel.aegis",
            GLANCING = "sentinel.glancing_blow", ANCHOR = "sentinel.anchor", MAINTENANCE = "sentinel.field_maintenance",
            IRON_WILL = "sentinel.iron_will", EYES_BEHIND = "sentinel.eyes_behind", COVER = "sentinel.cover",
            WAR_CRY = "sentinel.war_cry", HOLD_FAST = "sentinel.hold_fast";
    static final int PLATE = 15, AEGIS_COOLDOWN = 1200, FIGHT_COOLDOWN = 1200, REBUFF_TICKS = 40, EYES_TICKS = 30;
    static final float REST_PER_SECOND = 6.0F, HEAVY_HIT = 6.0F, MAINTENANCE_SHARE = 0.25F;
    static final double SIDE_BY_SIDE = 2.5, COVER_REACH = 2.5, CRY_REACH = 8, HOLD_REACH = 3, EYES_REACH = 8;

    /** Game time each perk on a once-a-while timer may next fire, per player. */
    private static final Map<Player, Map<String, Long>> READY = new WeakHashMap<>();

    private SentinelPerks() {}

    /** Integrations repair their own native durability format. A query must leave the stack untouched. */
    private static java.util.function.BiPredicate<ItemStack, Boolean> nativeRepair = (gear, apply) -> false;

    public static void nativeRepair(java.util.function.BiPredicate<ItemStack, Boolean> repair) {
        nativeRepair = repair;
    }

    public static void init() {
        NeoForge.EVENT_BUS.addListener(FightUses::tick);
        NeoForge.EVENT_BUS.addListener(HeavyFrame::tick);
        NeoForge.EVENT_BUS.addListener(HeavyFrame::changed);
        NeoForge.EVENT_BUS.addListener(SentinelPerks::glance);
        com.cybersicilian.exile_core.character.CharacterVerbs.sight(SentinelPerks::stalkers);
        NeoForge.EVENT_BUS.addListener(SentinelPerks::onIncoming);
        NeoForge.EVENT_BUS.addListener(SentinelPerks::onBlock);
        NeoForge.EVENT_BUS.addListener(SentinelPerks::onKnockback);
        NeoForge.EVENT_BUS.addListener(SentinelPerks::onHurt);
        NeoForge.EVENT_BUS.addListener(SentinelPerks::onAttack);
        NeoForge.EVENT_BUS.addListener(SentinelPerks::onRaise);
        NeoForge.EVENT_BUS.addListener(SentinelPerks::onRightClick);
        NeoForge.EVENT_BUS.addListener(SentinelPerks::onTick);
    }

    private static boolean has(Entity e, String perk) { return e instanceof ServerPlayer p && NicheActs.real(p) && ExileSkills.has(p, perk); }

    private static boolean ready(Player p, String perk, int cooldown) {
        long now = p.level().getGameTime();
        Map<String, Long> timers = READY.computeIfAbsent(p, k -> new java.util.HashMap<>());
        if (timers.getOrDefault(perk, 0L) > now) return false;
        timers.put(perk, now + cooldown);
        return true;
    }

    public static boolean plated(LivingEntity e) { return e.getArmorValue() >= PLATE; }

    static boolean ally(ServerPlayer p, Entity o) {
        if (o == p) return false;
        if (o instanceof ServerPlayer other) return Fellows.sameParty(p, other);
        return o instanceof TamableAnimal pet && pet.isOwnedBy(p);
    }

    /** Whether {@code from} lies in front of {@code e} (within 90 degrees of where it faces). */
    private static boolean inFront(LivingEntity e, Vec3 from) {
        Vec3 to = from.subtract(e.position()).multiply(1, 0, 1);
        return to.lengthSqr() < 1e-4 || to.normalize().dot(e.getLookAngle().multiply(1, 0, 1).normalize()) > 0;
    }

    /** Whether a blow comes from the side: neither from ahead nor from behind. */
    private static boolean fromSide(LivingEntity e, Vec3 from) {
        Vec3 to = from.subtract(e.position()).multiply(1, 0, 1);
        if (to.lengthSqr() < 1e-4) return false;
        return Math.abs(to.normalize().dot(e.getLookAngle().multiply(1, 0, 1).normalize())) < 0.5;
    }

    private static void stagger(LivingEntity e, int ticks) {
        CombatBalance.stagger(e, ticks, 3, 1);
    }

    /** Bulwark Stance, Glancing Blow, Lock Shields, Aegis and Cover: blows that never land. */
    private static void onIncoming(LivingIncomingDamageEvent e) {
        LivingEntity hit = e.getEntity();
        DamageSource src = e.getSource();
        if (hit.level().isClientSide() || e.getAmount() <= 0) return;
        Vec3 from = src.getSourcePosition();
        if (hit instanceof ServerPlayer p) {
            if (p.isBlocking() && src.getDirectEntity() instanceof Projectile && has(p, BULWARK)) { cancel(e, p); return; }
            if (p.isBlocking() && from != null && fromSide(p, from) && lockedBeside(p)) { cancel(e, p); return; }
            if (p.isBlocking() && (src.getEntity() instanceof LivingEntity || src.getDirectEntity() instanceof Projectile)
                    && !p.isDamageSourceBlocked(src) && has(p, AEGIS) && ready(p, AEGIS, AEGIS_COOLDOWN)) {
                p.level().playSound(null, p.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.8F, 1.8F);
                cancel(e, p);
                return;
            }
        }
        if (from != null && src.getEntity() instanceof LivingEntity) {
            for (ServerPlayer guard : hit.level().getEntitiesOfClass(ServerPlayer.class, hit.getBoundingBox().inflate(COVER_REACH),
                    g -> g.isBlocking() && ally(g, hit) && inFront(g, from) && has(g, COVER))) {
                damageShield(guard, e.getAmount());
                e.setCanceled(true);
                return;
            }
        }
    }

    private static void cancel(LivingIncomingDamageEvent e, Player p) {
        e.setCanceled(true);
        p.level().playSound(null, p.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.8F, 1.0F);
    }

    /** Lock Shields: another blocker stands at your shoulder. */
    private static boolean lockedBeside(ServerPlayer p) {
        return !p.level().getEntitiesOfClass(ServerPlayer.class, p.getBoundingBox().inflate(SIDE_BY_SIDE),
                o -> o != p && o.isBlocking() && ally(p, o) && p.distanceToSqr(o) <= SIDE_BY_SIDE * SIDE_BY_SIDE
                        && (has(p, LOCK_SHIELDS) || has(o, LOCK_SHIELDS))).isEmpty();
    }

    private static void damageShield(ServerPlayer p, float amount) {
        ItemStack shield = p.getUseItem();
        if (shield.isEmpty()) return;
        shield.hurtAndBreak(Math.max(1, (int) amount), p, p.getUsedItemHand() == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
        p.level().playSound(null, p.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.8F, 1.0F);
    }

    /** Rebuff: blocking a heavy blow staggers whoever struck it. */
    private static void onBlock(LivingShieldBlockEvent e) {
        if (e.getBlocked() && e.getOriginalBlockedDamage() >= HEAVY_HIT && e.getDamageSource().getDirectEntity() instanceof LivingEntity striker
                && has(e.getEntity(), REBUFF)) {
            stagger(striker, REBUFF_TICKS);
        }
    }

    /** Anchor (still or swinging) and Hold Fast (an ally beside a blocking sentinel): no knockback. */
    private static void onKnockback(LivingKnockBackEvent e) {
        LivingEntity hit = e.getEntity();
        if (hit.level().isClientSide()) return;
        if (hit instanceof ServerPlayer p && has(p, ANCHOR)
                && (p.swinging || p.getDeltaMovement().horizontalDistanceSqr() < 1e-3)) {
            e.setCanceled(true);
            return;
        }
        if (!hit.level().getEntitiesOfClass(ServerPlayer.class, hit.getBoundingBox().inflate(HOLD_REACH),
                g -> g.isBlocking() && ally(g, hit) && has(g, HOLD_FAST)).isEmpty()) {
            e.setCanceled(true);
        }
    }

    /** Iron Will: no armour piece wears below half once the blow has landed. */
    private static void onHurt(LivingDamageEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !has(p, IRON_WILL)) return;
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack piece = p.getItemBySlot(slot);
            if (piece.isDamageableItem() && piece.getDamageValue() > piece.getMaxDamage() / 2) piece.setDamageValue(piece.getMaxDamage() / 2);
        }
    }

    /** Bash: a punch with a shield in the off hand shoves the foe back and staggers it. */
    private static void onAttack(AttackEntityEvent e) {
        Player p = e.getEntity();
        if (p.getMainHandItem().isEmpty() && p.getOffhandItem().getItem() instanceof ShieldItem
                && e.getTarget() instanceof LivingEntity target && has(p, BASH)) {
            Vec3 away = target.position().subtract(p.position()).multiply(1, 0, 1).normalize();
            target.knockback(1.2, -away.x, -away.z);
            stagger(target, 20);
            p.level().playSound(null, target.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1.0F, 0.7F);
        }
    }

    /** War Cry: raising a shield while crouched turns every foe near you onto you, once a fight. */
    private static void onRaise(LivingEntityUseItemEvent.Start e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(e.getItem().getItem() instanceof ShieldItem) || !p.isCrouching()) return;
        if (!has(p, WAR_CRY) || !FightUses.spend(p, WAR_CRY)) return;
        for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(CRY_REACH),
                m -> m instanceof Enemy && m.isAlive() && m.canAttack(p))) {
            m.setTarget(p);
        }
        FeatCalls.ring(p);
        p.level().playSound(null, p.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 0.7F, 1.4F);
    }

    /** Field Maintenance: crouch and right-click a block with an empty hand to tighten your armour's straps, once a fight. */
    private static void onRightClick(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND || !p.isCrouching()
                || !p.getMainHandItem().isEmpty() || !has(p, MAINTENANCE)) return;
        boolean worn = false;
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            worn |= com.cybersicilian.exile_core.gear.BrokenGear.isBroken(p.getItemBySlot(slot))
                    || nativeRepair.test(p.getItemBySlot(slot), false);
        }
        if (!worn || !HornPerks.fighting(p) || !FightUses.spend(p, MAINTENANCE)) return;
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack piece = p.getItemBySlot(slot);
            if (com.cybersicilian.exile_core.gear.BrokenGear.isBroken(piece)) {
                piece.setDamageValue(piece.getMaxDamage() - Math.max(1, (int) (piece.getMaxDamage() * MAINTENANCE_SHARE)));
                piece.remove(com.cybersicilian.exile_core.gear.BrokenGear.BROKEN);
            } else nativeRepair.test(piece, true);
        }
        p.level().playSound(null, p.blockPosition(), SoundEvents.ARMOR_EQUIP_CHAIN.value(), SoundSource.PLAYERS, 1.0F, 1.0F);
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    /** Shield Rest (stamina back while blocking) and Eyes Behind (a foe stalking an ally glows for a moment). */
    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 0 || !NicheActs.real(p)) return;
        if (p.isBlocking() && ExileSkills.has(p, SHIELD_REST)) Stamina.restore(p, REST_PER_SECOND);
    }

    private static java.util.List<Mob> stalkers(ServerPlayer p) {
        if (!has(p, EYES_BEHIND)) return java.util.List.of();
        return p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(EYES_REACH * 2),
                m -> m.isAlive() && m.getTarget() != null && m.getTarget().distanceToSqr(p) <= EYES_REACH * EYES_REACH
                        && m.distanceToSqr(m.getTarget()) <= EYES_REACH * EYES_REACH
                        && ally(p, m.getTarget()) && !inFront(m.getTarget(), m.position()));
    }

    /** A grazing angle is within thirty degrees of the plane of the plate. Reflect the actual arrow. */
    private static void glance(net.neoforged.neoforge.event.entity.ProjectileImpactEvent e) {
        if (!(e.getProjectile() instanceof net.minecraft.world.entity.projectile.AbstractArrow arrow)
                || arrow instanceof net.minecraft.world.entity.projectile.ThrownTrident
                || !(e.getRayTraceResult() instanceof net.minecraft.world.phys.EntityHitResult impact)
                || !(impact.getEntity() instanceof ServerPlayer p) || !plated(p) || !has(p, GLANCING)) return;
        Vec3 normal = Vec3.directionFromRotation(0, p.getYRot());
        Vec3 velocity = arrow.getDeltaMovement();
        Vec3 reflected = ricochet(velocity, normal);
        if (reflected == velocity) return;
        e.setCanceled(true);
        arrow.setDeltaMovement(reflected);
        arrow.hasImpulse = true;
        arrow.hurtMarked = true;
        p.level().playSound(null, p.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, .65f, 1.7f);
    }

    static Vec3 ricochet(Vec3 velocity, Vec3 normal) {
        if (velocity.lengthSqr() < .0001 || Math.abs(velocity.normalize().dot(normal)) >= .5) return velocity;
        return velocity.subtract(normal.scale(2 * velocity.dot(normal))).scale(.8);
    }
}
