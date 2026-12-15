package com.cybersicilian.exile_core.skills.passive;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.CombatEvents;
import com.cybersicilian.exile_core.sky.LocalSky;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.block.AbstractSkullBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

/**
 * The conditions a passive's {@code when} names (docs/progression/passives.md): read when the passive is, never on a
 * tick of their own. The last six need a hit: {@code other} is the one hit, or the one who hit you.
 */
public enum Cue {
    NIGHT, DARK, UNDERGROUND, STORM, HURT, DYING, HUNGRY, STILL, SPRINTING, CRAWLING, GLIDING, ON_ICE, OFFROAD, PASSENGER,
    BUILDING, HUNTED, CURSED, HEAD, IMPROVISED, TOOLLESS, OWN, UNSEEN, TRAP, UNAWARE, BIGGER, HOSTILE;

    /** Roads and paved ground: off them is Getting Lost's and Bushcraft's wild. */
    public static final TagKey<Block> ROADS = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "roads"));
    static final int DIM = 7, HUNT_RANGE = 16;
    static final double LOW = 0.5, LAST = 0.1, HUNGRY_BELOW = 0.25, MOVED = 1.0E-4;

    static Cue of(String id) { return valueOf(id.toUpperCase(Locale.ROOT)); }

    /** A hit's context for the cues that need one. */
    public record Hit(@Nullable DamageSource source, @Nullable LivingEntity other) {
        public static final Hit NONE = new Hit(null, null);
    }

    public boolean holds(ServerPlayer p, Hit hit) {
        return holdsForEntity(p, hit);
    }

    /** Evaluates this cue on any living entity (mobs treat player-only HUNGRY as false). */
    public boolean holdsForEntity(LivingEntity p, Hit hit) {
        if (p == null) return false;
        BlockPos at = p.blockPosition();
        LivingEntity other = hit.other();
        DamageSource source = hit.source();
        return switch (this) {
            case NIGHT -> LocalSky.isNightAt(p.level(), at);
            case DARK -> p.level().getMaxLocalRawBrightness(at) <= DIM;
            case UNDERGROUND -> !p.level().canSeeSky(at.above()) && at.getY() < p.level().getSeaLevel();
            case STORM -> p.level().isRainingAt(at.above());
            case HURT -> p.getHealth() <= p.getMaxHealth() * LOW;
            case DYING -> p.getHealth() <= p.getMaxHealth() * LAST;
            case HUNGRY -> p instanceof ServerPlayer sp && ExileXp.of(sp).calories().fraction() < HUNGRY_BELOW;
            case STILL -> p.getKnownMovement().lengthSqr() < MOVED;
            case SPRINTING -> p.isSprinting();
            case CRAWLING -> p.isVisuallyCrawling();
            case GLIDING -> p.isFallFlying();
            case ON_ICE -> p.level().getBlockState(p.getOnPos()).is(BlockTags.ICE);
            case OFFROAD -> p.onGround() && !p.level().getBlockState(p.getOnPos()).is(ROADS);
            case PASSENGER -> p.getVehicle() != null && p.getVehicle().getControllingPassenger() != p;
            case BUILDING -> p.getMainHandItem().getItem() instanceof BlockItem;
            case HUNTED -> !p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(HUNT_RANGE), m -> m.getTarget() == p).isEmpty();
            case CURSED -> cursed(p);
            case HEAD -> p.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof BlockItem b && b.getBlock() instanceof AbstractSkullBlock;
            case IMPROVISED -> improvised(p.getMainHandItem());
            case TOOLLESS -> !isTool(p.getMainHandItem());
            case OWN -> source != null && source.getEntity() == p;
            case UNSEEN -> other != null && behind(p, other);
            case TRAP -> source != null && source.getEntity() == null && source.getDirectEntity() != null;
            case UNAWARE -> other instanceof Mob m && m.getTarget() != p;
            case BIGGER -> other != null && other.getMaxHealth() >= 2 * p.getMaxHealth();
            case HOSTILE -> other instanceof Enemy;
        };
    }

    private static boolean cursed(LivingEntity p) {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (EnchantmentHelper.hasTag(p.getItemBySlot(slot), EnchantmentTags.CURSE)) return true;
        }
        return false;
    }

    /** Something in hand that is no weapon of any class: a tool, a bottle, a fish. */
    static boolean improvised(ItemStack held) {
        return !held.isEmpty() && CombatEvents.classOf(held) == null && !(held.getItem() instanceof ProjectileWeaponItem);
    }

    private static boolean isTool(ItemStack held) {
        return held.is(ItemTags.PICKAXES) || held.is(ItemTags.AXES) || held.is(ItemTags.SHOVELS) || held.is(ItemTags.HOES);
    }

    /** Whether {@code other} stands behind {@code p}, outside the half of the world they face. */
    private static boolean behind(LivingEntity p, Entity other) {
        Vec3 look = p.getLookAngle().multiply(1, 0, 1);
        Vec3 to = other.position().subtract(p.position()).multiply(1, 0, 1);
        return look.lengthSqr() > 0 && to.lengthSqr() > 0 && look.dot(to) < 0;
    }
}
