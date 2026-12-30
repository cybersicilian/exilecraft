package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.CombatEvents;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Vector3f;

/**
 * Warrior's perks, by the weapon's kind ({@link CombatEvents#meleeKind}: blades, blunt weapons, polearms): each hangs on
 * a hit, a kill, a shield block or a right-click that already happens. Swordsaint, Drop Strike, Sunder, Earthsplitter
 * and Mounted are in {@link WarriorMoves}.
 */
public final class WarriorPerks {
    public static final String WHET = "warrior.whet", FLOURISH = "warrior.flourish", RIPOSTE = "warrior.riposte",
            BLEED = "warrior.bleed", CLEAVE = "warrior.cleave", EXECUTION = "warrior.execution",
            KNOCK_LOOSE = "warrior.knock_loose", RING_THE_HELM = "warrior.ring_the_helm", HEAVY_HAND = "warrior.heavy_hand",
            SHATTER = "warrior.shatter", KEEP_BACK = "warrior.keep_back", POLE_VAULT = "warrior.pole_vault",
            BRACE = "warrior.brace", PIN = "warrior.pin", CHARGE = "warrior.charge", DRAGOON = "warrior.dragoon";
    static final String SHARP = "sharp", BLUNT = "blunt", POLEARM = "polearm";
    /** Whet: a stroke gives back this share of the blade's full durability, at most once a second. */
    static final double WHET_SHARE = 0.02;
    static final int WHET_COOLDOWN = 20, FALTER = 30, DAZE = 40, STAGGER = 30, PINNED = 20, RIPOSTE_WINDOW = 40,
            BLEED_TICKS = 80, BLEED_EVERY = 20, VAULT_COOLDOWN = 40, SHIELD_DOWN = 100;
    static final float BLEED_DAMAGE = 1.0F, CLEAVE_SHARE = 0.5F, EXECUTE_BELOW = 0.25F, BRACE_SHARE = 0.5F,
            KNOCK_LOOSE_CHANCE = 0.15F;
    static final double FLOURISH_REACH = 6, CLEAVE_REACH = 2.5, DRAGOON_FALL = 2, DRAGOON_REACH = 2.5;

    /** A bleeding foe: the ticks left and who cut it. */
    private record Bleed(int left, UUID by) {}

    private static final Map<LivingEntity, Bleed> BLEEDING = new WeakHashMap<>();
    /** Heavy Hand: the foe a fully charged swing is about to land on. */
    private static final Map<Player, LivingEntity> CHARGED = new WeakHashMap<>();
    /** Riposte: when a player's free strike runs out (game time). */
    private static final Map<Player, Long> OPENING = new WeakHashMap<>();
    /** Cleave and Dragoon hurt other foes with a player's blow; those don't set off the perks again. */
    private static boolean echoing;

    private WarriorPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(CombatBalance::shot);
        NeoForge.EVENT_BUS.addListener(CombatBalance::tick);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, WarriorPerks::execute);
        com.cybersicilian.exile_core.stamina.Stamina.freeSwings(WarriorPerks::spendOpening);
        NeoForge.EVENT_BUS.addListener(WarriorPerks::onSwing);
        NeoForge.EVENT_BUS.addListener(WarriorPerks::onHit);
        NeoForge.EVENT_BUS.addListener(WarriorPerks::onKill);
        NeoForge.EVENT_BUS.addListener(WarriorPerks::onBlock);
        NeoForge.EVENT_BUS.addListener(WarriorPerks::onRightClick);
        NeoForge.EVENT_BUS.addListener(WarriorPerks::onServerTick);
    }

    private static boolean has(Player p, String perk) { return p instanceof ServerPlayer sp && NicheActs.real(sp) && ExileSkills.has(sp, perk); }

    private static String kind(Player p) { String k = CombatEvents.meleeKind(p.getMainHandItem()); return k == null ? "" : k; }

    /** Heavy Hand reads the swing's charge before the attack spends it. */
    private static void onSwing(AttackEntityEvent e) {
        Player p = e.getEntity();
        if (e.getTarget() instanceof LivingEntity target && p.getAttackStrengthScale(0.5F) >= 0.95F && has(p, HEAVY_HAND)) {
            CHARGED.put(p, target);
        }
    }

    private static void onHit(LivingIncomingDamageEvent e) {
        LivingEntity hit = e.getEntity();
        DamageSource src = e.getSource();
        if (hit.level().isClientSide() || e.getAmount() <= 0) return;
        if (hit instanceof Player victim) braced(e, victim, src);
        if (echoing || !(src.getEntity() instanceof ServerPlayer p) || src.getDirectEntity() != p || !src.is(DamageTypes.PLAYER_ATTACK)
                || p == hit || !NicheActs.real(p) || p.isAlliedTo(hit)) return;
        String kind = kind(p);
        float amount = e.getAmount();
        if (POLEARM.equals(kind)) amount = polearm(p, hit, amount);
        if (SHARP.equals(kind) && has(p, BLEED)) BLEEDING.put(hit, new Bleed(BLEED_TICKS, p.getUUID()));
        if (BLUNT.equals(kind)) blunt(p, hit);
        if (CHARGED.remove(p) == hit) stagger(hit, STAGGER);
        e.setAmount(amount);
        if ((SHARP.equals(kind) || BLUNT.equals(kind)) && has(p, CLEAVE)) cleave(p, hit, amount * CLEAVE_SHARE);
    }

    /** Keep Back, Pin, Charge and Dragoon: what a spear's blow does besides its damage. Returns the blow's damage. */
    private static float polearm(ServerPlayer p, LivingEntity hit, float amount) {
        Vec3 away = hit.position().subtract(p.position()).multiply(1, 0, 1).normalize();
        if (has(p, KEEP_BACK)) hit.knockback(0.6, -away.x, -away.z);
        if (has(p, PIN)) hit.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, PINNED, 4, false, true));
        if (p.isSprinting() && has(p, CHARGE)) {
            amount *= 1.5F;
            hit.knockback(1.0, -away.x, -away.z);
            p.setSprinting(true);
        }
        if (p.fallDistance >= DRAGOON_FALL && !p.onGround() && has(p, DRAGOON)) {
            amount *= 2;
            echo(p, hit, DRAGOON_REACH, amount * 0.5F, false);
        }
        return amount;
    }

    /** Knock Loose, Ring the Helm and Shatter. */
    private static void blunt(ServerPlayer p, LivingEntity hit) {
        if (has(p, KNOCK_LOOSE) && (!(hit instanceof Player victim) || !victim.isCreative() && p.canHarmPlayer(victim))
                && (!hit.getMainHandItem().isEmpty() || !hit.getOffhandItem().isEmpty())
                && p.getRandom().nextFloat() < KNOCK_LOOSE_CHANCE) {
            EquipmentSlot slot = hit.getMainHandItem().isEmpty() ? EquipmentSlot.OFFHAND : EquipmentSlot.MAINHAND;
            ItemStack held = hit.getItemBySlot(slot);
            if (hit.spawnAtLocation(held.copy()) != null) {
                if (hit.getUseItem() == held) hit.stopUsingItem();
                hit.setItemSlot(slot, ItemStack.EMPTY);
            }
        }
        if (!hit.getItemBySlot(EquipmentSlot.HEAD).isEmpty() && has(p, RING_THE_HELM)) {
            CombatBalance.headBlow(hit, DAZE);
            hit.level().playSound(null, hit.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.4F, 1.6F);
        }
        if (hit.isBlocking() && has(p, SHATTER)) {
            ItemStack shield = hit.getUseItem();
            shield.hurtAndBreak(Math.max(1, shield.getMaxDamage() / 4), hit, hit.getUsedItemHand() == InteractionHand.MAIN_HAND
                    ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
            if (hit instanceof Player victim) victim.getCooldowns().addCooldown(shield.getItem(), SHIELD_DOWN);
            hit.stopUsingItem();
            hit.level().playSound(null, hit.blockPosition(), SoundEvents.SHIELD_BREAK, SoundSource.PLAYERS, 1, 1);
        }
    }

    /** Cleave: the nearest other foe beside the one struck takes a share of the blow. */
    private static void cleave(ServerPlayer p, LivingEntity hit, float share) { echo(p, hit, CLEAVE_REACH, share, true); }

    /** Hurts the foes near {@code hit} with the player's blow: only the nearest one when {@code nearestOnly}. */
    private static void echo(ServerPlayer p, LivingEntity hit, double reach, float amount, boolean nearestOnly) {
        var near = hit.level().getEntitiesOfClass(LivingEntity.class, hit.getBoundingBox().inflate(reach),
                o -> o != hit && o != p && o.distanceToSqr(hit) <= reach * reach && o.isAlive() && !p.isAlliedTo(o) && (o instanceof Enemy || o instanceof Mob m && m.getTarget() == p));
        near.sort((a, b) -> Double.compare(a.distanceToSqr(hit), b.distanceToSqr(hit)));
        echoing = true;
        try {
            for (LivingEntity o : nearestOnly && !near.isEmpty() ? near.subList(0, 1) : near) o.hurt(p.damageSources().playerAttack(p), amount);
        } finally {
            echoing = false;
        }
    }

    /** Brace: crouched with a spear, a blow that reaches you costs its striker half of it, and throws them back. */
    private static void braced(LivingIncomingDamageEvent e, Player victim, DamageSource src) {
        if (!victim.isCrouching() || !POLEARM.equals(kind(victim)) || !has(victim, BRACE)) return;
        if (!(src.getDirectEntity() instanceof LivingEntity striker) || striker == victim) return;
        striker.hurt(victim.damageSources().thorns(victim), e.getAmount() * BRACE_SHARE);
        Vec3 away = striker.position().subtract(victim.position()).normalize();
        striker.knockback(0.8, -away.x, -away.z);
    }

    private static void stagger(LivingEntity hit, int ticks) {
        CombatBalance.stagger(hit, ticks, 3, 1);
    }

    /** Check the threshold before subtracting this blow. Apply lethal damage after armour and absorption. */
    private static void execute(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Pre event) {
        var target = event.getEntity();
        var source = event.getSource();
        if (event.getNewDamage() > 0 && target.getHealth() <= target.getMaxHealth() * EXECUTE_BELOW
                && source.is(DamageTypes.PLAYER_ATTACK) && source.getDirectEntity() instanceof ServerPlayer p
                && source.getEntity() == p && !p.isAlliedTo(target) && CombatBalance.staggered(target) && has(p, EXECUTION)) {
            event.setNewDamage(Math.max(event.getNewDamage(), target.getHealth() + target.getAbsorptionAmount()));
        }
    }

    /** Flourish: a kill with a blade makes the foes near you falter. */
    private static void onKill(LivingDeathEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || !SHARP.equals(kind(p)) || !has(p, FLOURISH)) return;
        for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(FLOURISH_REACH),
                m -> m != e.getEntity() && m.isAlive() && (m instanceof Enemy || m.getTarget() == p))) {
            stagger(m, FALTER);
        }
    }

    /** Only a timely parry opens a stamina-free swing. The stamina meter charges once per swing. */
    private static void onBlock(LivingShieldBlockEvent e) {
        if (e.getBlocked() && e.getEntity() instanceof ServerPlayer p
                && e.getDamageSource().getDirectEntity() instanceof LivingEntity attacker
                && com.cybersicilian.exile_core.combat.ParryWindow.judge(p, attacker)
                == com.cybersicilian.exile.rules.combat.ParryWindow.Outcome.PARRY) parried(p);
    }

    public static void parried(ServerPlayer p) {
        if (has(p, RIPOSTE)) OPENING.put(p, p.level().getGameTime() + RIPOSTE_WINDOW);
    }

    private static boolean spendOpening(ServerPlayer p) {
        Long until = OPENING.remove(p);
        return until != null && p.level().getGameTime() <= until && has(p, RIPOSTE);
    }

    /** Whet (crouch and right-click stone with a blade) and Pole Vault (sprint and right-click the ground with a spear). */
    private static void onRightClick(PlayerInteractEvent.RightClickBlock e) {
        Player p = e.getEntity();
        if (e.getLevel().isClientSide() || e.getHand() != InteractionHand.MAIN_HAND) return;
        ItemStack held = p.getMainHandItem();
        BlockPos pos = e.getPos();
        var state = e.getLevel().getBlockState(pos);
        String kind = kind(p);
        if (SHARP.equals(kind) && p.isCrouching() && (state.is(Tags.Blocks.STONES) || state.is(BlockTags.BASE_STONE_OVERWORLD))
                && held.isDamaged() && !p.getCooldowns().isOnCooldown(held.getItem()) && has(p, WHET)) {
            held.setDamageValue(Math.max(0, held.getDamageValue() - Math.max(1, (int) (held.getMaxDamage() * WHET_SHARE))));
            p.getCooldowns().addCooldown(held.getItem(), WHET_COOLDOWN);
            e.getLevel().playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS, 0.5F, 1.4F);
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
        } else if (POLEARM.equals(kind) && p.isSprinting() && p.onGround() && pos.getY() < p.getY()
                && !p.getCooldowns().isOnCooldown(held.getItem()) && has(p, POLE_VAULT)) {
            Vec3 ahead = p.getLookAngle().multiply(1, 0, 1).normalize().scale(0.7);
            p.setDeltaMovement(ahead.x, 0.62, ahead.z);
            p.hurtMarked = true;
            p.getCooldowns().addCooldown(held.getItem(), VAULT_COOLDOWN);
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    /** Bleed: a cut foe loses a little health each second for four seconds, and drips. */
    static boolean bleeding(LivingEntity target) { return BLEEDING.containsKey(target); }
    static void staunch(LivingEntity target) { BLEEDING.remove(target); }

    static boolean bleedPulse(int left) {
        return left >= 0 && left < BLEED_TICKS && left % BLEED_EVERY == 0;
    }

    private static void onServerTick(ServerTickEvent.Post e) {
        if (BLEEDING.isEmpty()) return;
        for (Iterator<Map.Entry<LivingEntity, Bleed>> it = BLEEDING.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<LivingEntity, Bleed> b = it.next();
            LivingEntity hit = b.getKey();
            int left = b.getValue().left() - 1;
            if (!hit.isAlive() || left < 0) {
                it.remove();
                continue;
            }
            b.setValue(new Bleed(left, b.getValue().by()));
            if (bleedPulse(left) && hit.level() instanceof ServerLevel level) {
                hit.hurt(level.damageSources().generic(), BLEED_DAMAGE);
                level.sendParticles(new DustParticleOptions(new Vector3f(0.55F, 0.02F, 0.02F), 1.0F),
                        hit.getX(), hit.getY(0.5), hit.getZ(), 6, 0.2, 0.3, 0.2, 0);
            }
        }
    }
}
