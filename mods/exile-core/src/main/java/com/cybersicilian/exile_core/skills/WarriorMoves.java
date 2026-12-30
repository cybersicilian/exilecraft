package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.event.CombatEvents;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.garbage.GarbageRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Warrior's moves that need more than a hit (#2421), by the weapon's kind ({@link CombatEvents#meleeKind}), and one
 * thrown nuisance:
 * <ul>
 *   <li><b>Sunder</b>: a blunt blow on an armoured foe breaks its armour: its worn pieces take an eighth of their
 *       durability and retain the break until repaired.</li>
 *   <li><b>Drop Strike</b>: land from a ledge, a wall or a fall with a blunt weapon in hand and the ground round you is smashed:
 *       foes within 3 blocks take 2 and a point a block fallen, and you take half the fall.</li>
 *   <li><b>Earthsplitter</b>: strike the ground with a blunt weapon (once every three seconds) and a crack runs 8 blocks
 *       ahead, hurting and throwing up the foes along it.</li>
 *   <li><b>Swordsaint</b>: a shot that reaches you mid-swing of a blade is knocked aside.</li>
 *   <li><b>Mounted</b>: a melee blow from any vehicle hits harder with the mount's speed, up to twice as hard.</li>
 *   <li><b>Waste Management's Stink Bomb</b>: use a full stack of garbage in the air to throw it; creatures
 *       within 8 blocks of where it lands flee from it.</li>
 * </ul>
 */
public final class WarriorMoves {
    public static final String SUNDER = "warrior.sunder", DROP_STRIKE = "warrior.drop_strike", EARTHSPLITTER = "warrior.earthsplitter",
            SWORDSAINT = "warrior.swordsaint", MOUNTED = "warrior.mounted", STINK_BOMB = "waste_management.stink_bomb";
    static final int SPLIT_EVERY = 60, SPLIT_LENGTH = 8;
    static final double DROP_REACH = 3, DROP_FALL = 3, SPLIT_WIDTH = 1.2, STINK_REACH = 8;
    static final float SPLIT_SHARE = 0.75F;

    private static final String STINK = "exile_stink_bomb";
    /** Drop Strike and Earthsplitter hurt foes with a player's blow; those don't set off Sunder again. */
    private static boolean echoing;

    private WarriorMoves() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, WarriorMoves::onHit);
        NeoForge.EVENT_BUS.addListener(WarriorMoves::onFall);
        NeoForge.EVENT_BUS.addListener(WarriorMoves::edge);
        NeoForge.EVENT_BUS.addListener(WarriorMoves::onStrikeBlock);
        NeoForge.EVENT_BUS.addListener(WarriorMoves::onShot);
        NeoForge.EVENT_BUS.addListener(WarriorMoves::onUseItem);
    }

    private static boolean has(ServerPlayer p, String perk) { return NicheActs.real(p) && ExileSkills.has(p, perk); }

    private static boolean kind(Player p, String kind) { return kind.equals(CombatEvents.meleeKind(p.getMainHandItem())); }

    /** Sunder and Mounted. */
    private static void onHit(LivingIncomingDamageEvent e) {
        if (echoing || e.isCanceled() || e.getAmount() <= 0 || !(e.getSource().getEntity() instanceof ServerPlayer p) || e.getSource().getDirectEntity() != p
                || !e.getSource().is(DamageTypes.PLAYER_ATTACK) || e.getEntity() == p) return;
        LivingEntity hit = e.getEntity();
        if (kind(p, WarriorPerks.BLUNT) && hit.getArmorValue() > 0 && has(p, SUNDER)) sunder(hit);
        if (p.isPassenger() && p.getVehicle() != null && has(p, MOUNTED)) {
            var mount = p.getVehicle();
            e.setAmount(e.getAmount() * (1 + (float) Math.min(1, mount.getDeltaMovement().horizontalDistance() * 3)));
        }
    }

    private static void sunder(LivingEntity hit) {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (!slot.isArmor()) continue;
            ItemStack worn = hit.getItemBySlot(slot);
            if (!worn.isDamageableItem() || com.cybersicilian.exile_core.gear.BrokenGear.isBroken(worn)) continue;
            // Native tool durability handles modular armour. Core retains broken gear and suppresses its attributes.
            worn.hurtAndBreak(Math.max(1, worn.getMaxDamage() / 8), hit, slot);
        }
        hit.level().playSound(null, hit.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.4F, 0.8F);
    }

    /** A player's blow on {@code foe}, which doesn't start Sunder or Mounted again. */
    private static void strike(ServerPlayer p, LivingEntity foe, float amount, double lift) {
        echoing = true;
        try {
            foe.hurt(p.damageSources().playerAttack(p), amount);
        } finally {
            echoing = false;
        }
        foe.push(0, lift, 0);
        foe.hurtMarked = true;
    }

    private static boolean foe(ServerPlayer p, LivingEntity o) {
        return o != p && o.isAlive() && !(o instanceof Player) && !Servants.servantOf(o, p) && !SentinelPerks.ally(p, o);
    }

    /** A short drop counts only when there was a wall or a real step down at takeoff. */
    private static final java.util.Map<ServerPlayer, Double> EDGES = new java.util.WeakHashMap<>();

    private static void edge(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        if (p.isPassenger() || p.isInWater() || p.isFallFlying() || p.getAbilities().flying
                || !kind(p, WarriorPerks.BLUNT) || !has(p, DROP_STRIKE)) {
            EDGES.remove(p);
            return;
        }
        if (p.onGround()) EDGES.put(p, p.getY());
        else if (p.horizontalCollision || PerkAction.active(p, "caught") || PerkAction.active(p, "wallImpact")) {
            EDGES.merge(p, p.getY() + 1, Math::max);
        }
    }

    static boolean drop(float fall, Double edge, double feet) {
        return fall >= DROP_FALL || edge != null && edge - feet >= .5;
    }

    private static void onFall(LivingFallEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        Double edge = EDGES.remove(p);
        if (!drop(e.getDistance(), edge, p.getY())) return;
        if (!kind(p, WarriorPerks.BLUNT) || !has(p, DROP_STRIKE)) return;
        ServerLevel level = p.serverLevel();
        float harm = 2 + e.getDistance();
        for (LivingEntity o : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(DROP_REACH, 1, DROP_REACH), o -> foe(p, o))) {
            strike(p, o, harm, 0.4);
        }
        e.setDamageMultiplier(e.getDamageMultiplier() * 0.5F);
        BlockState under = level.getBlockState(p.blockPosition().below());
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, under), p.getX(), p.getY(), p.getZ(), 40, DROP_REACH / 2, 0.1, DROP_REACH / 2, 0.2);
        level.playSound(null, p.blockPosition(), SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 1F, 0.9F);
    }

    /** Earthsplitter: a blow on the ground at your feet or before them. */
    private static void onStrikeBlock(PlayerInteractEvent.LeftClickBlock e) {
        if (e.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START || !(e.getEntity() instanceof ServerPlayer p) || !kind(p, WarriorPerks.BLUNT)
                || e.getPos().getY() >= p.getBlockY() || e.getPos().distSqr(p.blockPosition()) > 9 || !has(p, EARTHSPLITTER)
                || !NicheActs.rationed(p, "earthsplitter", SPLIT_EVERY)) return;
        ServerLevel level = p.serverLevel();
        Vec3 dir = p.getLookAngle().multiply(1, 0, 1).normalize();
        float harm = (float) p.getAttributeValue(Attributes.ATTACK_DAMAGE) * SPLIT_SHARE;
        for (int i = 1; i <= SPLIT_LENGTH; i++) {
            Vec3 at = p.position().add(dir.scale(i));
            BlockState ground = level.getBlockState(BlockPos.containing(at.x, p.getY() - 0.5, at.z));
            if (!ground.isAir()) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, p.getY() + 0.1, at.z, 8, 0.3, 0.1, 0.3, 0.1);
        }
        Vec3 from = p.position();
        for (LivingEntity o : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(SPLIT_LENGTH, 2, SPLIT_LENGTH), o -> foe(p, o))) {
            Vec3 to = o.position().subtract(from).multiply(1, 0, 1);
            double along = to.dot(dir);
            if (along <= 0 || along > SPLIT_LENGTH || to.subtract(dir.scale(along)).length() > SPLIT_WIDTH) continue;
            strike(p, o, harm, 0.6);
        }
        level.playSound(null, p.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.5F, 1.4F);
    }

    /** Swordsaint, and where a stink bomb lands. */
    private static void onShot(ProjectileImpactEvent e) {
        Projectile shot = e.getProjectile();
        if (shot.getPersistentData().getBoolean(STINK) && shot.level() instanceof ServerLevel level) {
            stink(level, e.getRayTraceResult().getLocation());
            return;
        }
        if (!(e.getRayTraceResult() instanceof EntityHitResult hit) || !(hit.getEntity() instanceof ServerPlayer p) || !p.swinging
                || !kind(p, WarriorPerks.SHARP) || shot.getOwner() == p || !has(p, SWORDSAINT)) return;
        e.setCanceled(true);
        shot.setDeltaMovement(shot.getDeltaMovement().scale(-0.4).add(0, 0.2, 0));
        shot.hurtMarked = true;
        p.level().playSound(null, p.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.8F, 1.6F);
    }

    /** Stink Bomb: the throw. */
    private static void onUseItem(PlayerInteractEvent.RightClickItem e) {
        ItemStack held = e.getItemStack();
        if (!(e.getEntity() instanceof ServerPlayer p) || !held.is(GarbageRegistry.GARBAGE_ITEM.get()) || held.getCount() != held.getMaxStackSize() || !has(p, STINK_BOMB)) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        Snowball bomb = new Snowball(p.level(), p);
        bomb.setItem(held.copyWithCount(1));
        bomb.getPersistentData().putBoolean(STINK, true);
        bomb.shootFromRotation(p, p.getXRot(), p.getYRot(), 0, 1.2F, 1F);
        if (!p.level().addFreshEntity(bomb)) return;
        if (!p.getAbilities().instabuild) held.shrink(held.getCount());
        p.level().playSound(null, p.blockPosition(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 0.8F, 0.6F);
    }

    private static void stink(ServerLevel level, Vec3 at) {
        level.sendParticles(ParticleTypes.SNEEZE, at.x, at.y + 0.5, at.z, 40, 1.5, 0.6, 1.5, 0.02);
        for (PathfinderMob m : level.getEntitiesOfClass(PathfinderMob.class, new net.minecraft.world.phys.AABB(at, at).inflate(STINK_REACH),
                m -> m.isAlive() && !m.getType().is(Tags.EntityTypes.BOSSES))) {
            Vec3 away = DefaultRandomPos.getPosAway(m, 16, 7, at);
            if (away == null) continue;
            m.setTarget(null);
            m.getNavigation().moveTo(away.x, away.y, away.z, 1.4);
        }
    }
}
