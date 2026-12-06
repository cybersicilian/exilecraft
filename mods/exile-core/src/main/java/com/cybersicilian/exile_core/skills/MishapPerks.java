package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.level.ExplosionKnockbackEvent;

/**
 * Perks for when things go wrong (#2421), each on one event:
 * <ul>
 *   <li><b>Falling's Soft Target</b>: land on a creature and it takes the fall's damage instead of you.</li>
 *   <li><b>Falling's Spring Heels</b>: land on a bed, hay bale, wool or slime and bounce {@link #SPRING} of the way
 *       back up, unhurt (crouch to land without the bounce).</li>
 *   <li><b>Bomb Squad's Hit the Deck</b>: crouching when a blast goes off halves its knockback and its damage.</li>
 *   <li><b>Cursed's Bad Luck Charm</b>: a creature that strikes you in melee may drop its weapon ({@link #FUMBLE};
 *       never a boss).</li>
 *   <li><b>Getting Ambushed's Back to the Wall</b>: with a solid block at your back, a blow from behind doesn't land.</li>
 * </ul>
 */
public final class MishapPerks {
    public static final String SOFT_TARGET = "falling.soft_target", SPRING_HEELS = "falling.spring_heels",
            HIT_THE_DECK = "bomb_squad.hit_the_deck", BAD_LUCK_CHARM = "cursed.bad_luck_charm",
            BACK_TO_THE_WALL = "getting_ambushed.back_to_the_wall";
    /** Falls shorter than this many blocks hurt nobody, so they pass nothing on and bounce no one. */
    static final float SAFE_FALL = 3.0F;
    /** Spring Heels: the share of the fall's height the bounce gives back. */
    static final double SPRING = 0.8;
    /** Vanilla's gravity on a living body, blocks per tick squared. */
    static final double GRAVITY = 0.08;
    /** Hit the Deck: what a crouched body still takes of a blast. */
    static final float DECK = 0.5F;
    /** Bad Luck Charm: the chance a hit knocks the weapon from the striker's hand. */
    static final double FUMBLE = 0.1;
    /** Back to the Wall: how far behind (in the look's opposite direction) a blow counts as from behind. */
    static final double BEHIND = -0.3;

    private MishapPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(MishapPerks::onFall);
        NeoForge.EVENT_BUS.addListener(MishapPerks::onBlastPush);
        NeoForge.EVENT_BUS.addListener(MishapPerks::onIncoming);
        NeoForge.EVENT_BUS.addListener(MishapPerks::onHurt);
    }

    private static void onFall(LivingFallEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getDistance() <= SAFE_FALL || !NicheActs.real(p)) return;
        if (!p.isCrouching() && springy(p) && ExileSkills.has(p, SPRING_HEELS)) {
            double rise = Math.sqrt(2 * GRAVITY * e.getDistance() * SPRING);
            p.setDeltaMovement(p.getDeltaMovement().x, rise, p.getDeltaMovement().z);
            p.hurtMarked = true;
            p.level().playSound(null, p.blockPosition(), SoundEvents.SLIME_JUMP, SoundSource.PLAYERS, 0.8F, 1.1F);
            e.setCanceled(true);
            return;
        }
        if (!ExileSkills.has(p, SOFT_TARGET)) return;
        List<LivingEntity> under = p.level().getEntitiesOfClass(LivingEntity.class,
                p.getBoundingBox().expandTowards(0, -0.6, 0), le -> le != p && le.isAlive());
        if (under.isEmpty()) return;
        float damage = (e.getDistance() - SAFE_FALL) * e.getDamageMultiplier();
        under.get(0).hurt(p.damageSources().playerAttack(p), damage);
        e.setCanceled(true);
    }

    /** Spring Heels' landing blocks: a bed, hay, wool or slime at the feet or just under them. */
    private static boolean springy(ServerPlayer p) {
        BlockPos at = p.blockPosition();
        return springy(p.level().getBlockState(at)) || springy(p.level().getBlockState(at.below()));
    }

    private static boolean springy(BlockState s) {
        return s.is(BlockTags.BEDS) || s.is(BlockTags.WOOL) || s.is(Blocks.HAY_BLOCK) || s.is(Blocks.SLIME_BLOCK);
    }

    /** Hit the Deck: a crouched body is pushed half as far by a blast. */
    private static void onBlastPush(ExplosionKnockbackEvent e) {
        if (e.getAffectedEntity() instanceof ServerPlayer p && p.isCrouching() && ExileSkills.has(p, HIT_THE_DECK))
            e.setKnockbackVelocity(e.getKnockbackVelocity().scale(DECK));
    }

    private static void onIncoming(LivingIncomingDamageEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        DamageSource source = e.getSource();
        if (source.is(DamageTypeTags.IS_EXPLOSION) && p.isCrouching() && ExileSkills.has(p, HIT_THE_DECK)) {
            e.setAmount(e.getAmount() * DECK);
        }
        Entity from = source.getDirectEntity() != null ? source.getDirectEntity() : source.getEntity();
        if (from != null && from != p && fromBehind(p, from) && wallAtBack(p) && ExileSkills.has(p, BACK_TO_THE_WALL)) {
            e.setCanceled(true);
        }
    }

    /** Whether {@code from} is behind the player's facing, on the level. */
    private static boolean fromBehind(ServerPlayer p, Entity from) {
        Vec3 look = Vec3.directionFromRotation(0, p.getYRot());
        Vec3 to = new Vec3(from.getX() - p.getX(), 0, from.getZ() - p.getZ());
        return to.lengthSqr() > 1.0E-4 && look.dot(to.normalize()) < BEHIND;
    }

    /** A solid block right behind the player at waist height. */
    private static boolean wallAtBack(ServerPlayer p) {
        Vec3 back = p.position().add(0, p.getBbHeight() * 0.5, 0).subtract(Vec3.directionFromRotation(0, p.getYRot()).scale(0.8));
        BlockPos at = BlockPos.containing(back);
        return p.level().getBlockState(at).isCollisionShapeFullBlock(p.level(), at);
    }

    /** Bad Luck Charm: once a melee blow has landed, the striker may lose its weapon. */
    private static void onHurt(LivingDamageEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getNewDamage() <= 0) return;
        if (!(e.getSource().getDirectEntity() instanceof Mob m) || m.getType().is(Tags.EntityTypes.BOSSES)) return;
        ItemStack weapon = m.getMainHandItem();
        if (weapon.isEmpty() || p.getRandom().nextDouble() >= FUMBLE || !ExileSkills.has(p, BAD_LUCK_CHARM)) return;
        m.spawnAtLocation(weapon.copy());
        m.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        p.level().playSound(null, m.blockPosition(), SoundEvents.ITEM_BREAK, SoundSource.HOSTILE, 0.7F, 1.4F);
    }
}
