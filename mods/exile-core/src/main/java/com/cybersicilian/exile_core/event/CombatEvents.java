package com.cybersicilian.exile_core.event;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.SkillRules;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ExileXp;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Combat skills (docs/progression/skills-30.md). Damage dealt trains what dealt it: a thrown weapon (entity tag
 * {@code exile_core:projectiles/thrown}) Throwing, a shot fired with a gun in hand (item tag
 * {@code exile_core:weapons/guns}, or a round in {@code exile_core:projectiles/guns}) Gunnery, any other shot Archery,
 * and a melee weapon in hand (item tags {@code exile_core:weapons/blades|blunt|polearms}) Warrior. Hits taken from a
 * foe, landed or blocked, train Sentinel. Exile Tinkers adds its tools to those tags. XP follows the level gap:
 * monsters below your skill give less, above give more.
 */
public final class CombatEvents {
    static final double XP_PER_DAMAGE = 4.0;
    static final double SENTINEL_XP_PER_DAMAGE = 2.0;

    /** Melee kinds. All train Warrior; the kind picks Warrior's moves (Sharp, Blunt, Polearm). */
    static final TagKey<Item> BLADES = tag("blades");
    static final TagKey<Item> BLUNT = tag("blunt");
    static final TagKey<Item> POLEARMS = tag("polearms");
    /** Whips (#542): their cracks command constructs, so a whip hit trains Summoning, not Warrior. */
    static final TagKey<Item> WHIPS = tag("whips");
    /** Firearms in hand: their shots train Gunnery, not Archery. */
    public static final TagKey<Item> GUNS = tag("guns");
    /** Thrown weapons (the trident, a Tinkers javelin, thrown knives) train Throwing. */
    static final TagKey<EntityType<?>> THROWN = projectiles("thrown");
    /** A gun's rounds, for a shot that lands after the gun has left the hand. */
    static final TagKey<EntityType<?>> ROUNDS = projectiles("guns");

    private static final TagKey<DamageType> GUNSHOTS = TagKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "gunshots"));

    private static TagKey<Item> tag(String name) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "weapons/" + name));
    }

    private static TagKey<EntityType<?>> projectiles(String name) {
        return TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "projectiles/" + name));
    }

    @SubscribeEvent
    public void onDamage(LivingDamageEvent.Post event) {
        float dealt = event.getNewDamage();
        if (dealt <= 0) return;
        DamageSource source = event.getSource();
        if (source.getEntity() instanceof ServerPlayer attacker && attacker != event.getEntity()) {
            Skill skill = skillFor(source, attacker);
            if (skill != null) award(attacker, event.getEntity(), skill, dealt * XP_PER_DAMAGE);
        }
    }

    /**
     * A hit a player takes from a foe, landed or blocked on a shield, trains Sentinel by its size before armour. Read
     * as the hit comes in: First Aid New takes over a player's damage from there (its mixin skips vanilla's
     * {@code actuallyHurt}), so {@link LivingDamageEvent.Post} never fires for a player.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onHitTaken(LivingIncomingDamageEvent event) {
        if (event.isCanceled() || event.getAmount() <= 0 || !(event.getEntity() instanceof ServerPlayer p)) return;
        Entity from = event.getSource().getEntity();
        if (from != null && from != p) award(p, from, Skill.SENTINEL, event.getAmount() * SENTINEL_XP_PER_DAMAGE);
    }

    /**
     * A party member near a kill earns {@code share} of the foe's health in XP (docs/companies.md § The party), in
     * the combat skill of what they hold: a gun Gunnery, a bow Archery, a weapon its class, anything else Warrior.
     */
    public static void shareKill(ServerPlayer member, net.minecraft.world.entity.LivingEntity dead, double share) {
        award(member, dead, heldSkill(member), dead.getMaxHealth() * XP_PER_DAMAGE * share);
    }

    /** The combat skill of what a player holds: a gun Gunnery, a bow Archery, a weapon its class, anything else Warrior. */
    public static Skill heldSkill(ServerPlayer player) {
        ItemStack held = player.getMainHandItem();
        Skill skill = held.is(GUNS) ? Skill.GUNNERY
                : held.getItem() instanceof net.minecraft.world.item.ProjectileWeaponItem ? Skill.ARCHERY : classOf(held);
        return skill == null ? Skill.WARRIOR : skill;
    }

    private static void award(ServerPlayer player, Entity other, Skill skill, double xp) {
        double gap = SkillRules.levelGapFactor(MobLevels.of(other, player, skill), ExileXp.of(player).level(skill));
        ExileXp.award(player, skill, xp * gap);
    }

    /** The skill a hit trains: thrown Throwing, shot from a gun Gunnery, any other shot Archery, else the melee class. */
    public static Skill skillFor(DamageSource source, ServerPlayer attacker) {
        return skillFor(source, (net.minecraft.world.entity.LivingEntity) attacker);
    }

    /** Entity-wide weapon/shot skill classification for any living attacker. */
    public static Skill skillFor(DamageSource source, net.minecraft.world.entity.LivingEntity attacker) {
        // NTGL 3.2 can supply only the shooter. The held item may have changed since firing.
        if (source.is(GUNSHOTS)) return Skill.GUNNERY;
        Entity direct = source.getDirectEntity();
        if (direct instanceof Projectile shot) return shotSkill(shot, attacker);
        // NTGL's rounds are plain entities, not vanilla projectiles: the tag still says they are a gun's shot
        if (direct != null && direct != attacker && direct.getType().is(ROUNDS)) return Skill.GUNNERY;
        return classOf(attacker.getMainHandItem());
    }

    /** Whether a projectile is a weapon's shot (an arrow or bolt, a thrown weapon, a gun's round), not a pearl or a hook. */
    public static boolean isWeaponShot(Projectile shot) {
        return shot instanceof net.minecraft.world.entity.projectile.AbstractArrow || shot.getType().is(THROWN) || shot.getType().is(ROUNDS);
    }

    /** The ranged skill behind a shot: thrown Throwing, a round or a gun in hand Gunnery, any other shot Archery. */
    public static Skill shotSkill(Projectile shot, ServerPlayer shooter) {
        return shotSkill(shot, (net.minecraft.world.entity.LivingEntity) shooter);
    }

    /** Entity-wide ranged skill classification for any living shooter. */
    public static Skill shotSkill(Projectile shot, net.minecraft.world.entity.LivingEntity shooter) {
        if (shot.getType().is(THROWN)) return Skill.THROWING;
        if (shot.getType().is(ROUNDS) || shot instanceof net.minecraft.world.entity.projectile.Snowball
                && shot.getPersistentData().getBoolean(com.cybersicilian.exile_core.skills.GunsmithingPerks.HAND_CANNON_KEY))
            return Skill.GUNNERY;
        // An arrow carries its own launcher. An off-hand bow or a later slot change must not turn it into a round.
        if (shot instanceof net.minecraft.world.entity.projectile.AbstractArrow arrow && arrow.getWeaponItem() != null)
            return isGun(arrow.getWeaponItem()) ? Skill.GUNNERY : Skill.ARCHERY;
        if (shooter.getMainHandItem().is(GUNS)) return Skill.GUNNERY;
        return Skill.ARCHERY;
    }

    /** Summoning for a whip, Warrior for any other melee weapon, else null (bare hands and tools train nothing). */
    public static Skill classOf(ItemStack weapon) {
        if (weapon.is(WHIPS)) return Skill.SUMMONING;
        return meleeKind(weapon) == null ? null : Skill.WARRIOR;
    }

    /** Which of Warrior's three kinds a weapon is: "sharp", "blunt", "polearm", or null for none. */
    public static String meleeKind(ItemStack weapon) {
        if (weapon.is(BLADES)) return "sharp";
        if (weapon.is(BLUNT)) return "blunt";
        if (weapon.is(POLEARMS)) return "polearm";
        return null;
    }

    /** Whether a held item is a firearm (its shots train Gunnery). */
    public static boolean isGun(ItemStack stack) { return stack.is(GUNS); }
}
