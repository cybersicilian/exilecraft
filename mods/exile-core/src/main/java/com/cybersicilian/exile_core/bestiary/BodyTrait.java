package com.cybersicilian.exile_core.bestiary;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.mixin.nature.HurtByGoalAccess;
import com.cybersicilian.exile_core.mixin.nature.ZombieAccess;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;
import com.cybersicilian.exile_core.variant.MobTraits;
import com.cybersicilian.exile_core.variant.Variants;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.BreakDoorGoal;
import net.minecraft.world.entity.ai.goal.EatBlockGoal;
import net.minecraft.world.entity.ai.goal.FleeSunGoal;
import net.minecraft.world.entity.ai.goal.FollowFlockLeaderGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.LlamaFollowCaravanGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RestrictSunGoal;
import net.minecraft.world.entity.ai.goal.SwellGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.entity.animal.MushroomCow;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.gameevent.vibrations.VibrationSystem;

/**
 * A trait a creature's body or habits share with others, named as a scholar would ("Flamma Reflex"), rarest first. It is
 * read off the creature itself, or given by the entity tag {@code exile_core:trait/<id>} where the game can't tell. The
 * names and meanings are {@code tools/bestiary/traits.csv}.
 */
public enum BodyTrait {
    SEISMIC(Items.SCULK_SENSOR, e -> e instanceof VibrationSystem),
    BLAST(Items.TNT, e -> has(e, SwellGoal.class)),
    SPLIT(Items.SLIME_BALL, e -> e instanceof Slime),
    BLINK(Items.ENDER_PEARL, e -> e instanceof EnderMan || e instanceof Shulker),
    LIGHTNING(Items.LIGHTNING_ROD, e -> e instanceof Creeper || e instanceof Pig || e instanceof Villager || e instanceof MushroomCow),
    VENOM(Items.SPIDER_EYE, e -> false),
    SUN(Items.SUNFLOWER, BodyTrait::burnsByDay),
    SHADE(Items.LARGE_FERN, e -> !burnsByDay(e) && (has(e, FleeSunGoal.class) || has(e, RestrictSunGoal.class))),
    // A spider that also hunts people by a goal of its own (a hedge spider) does so by day too.
    DAYLIGHT(Items.CLOCK, e -> e instanceof Spider && goals(e).noneMatch(g -> g.getClass() == NearestAttackableTargetGoal.class)),
    WATER(Items.WATER_BUCKET, LivingEntity::isSensitiveToWater),
    FROST(Items.SNOWBALL, e -> e.getType().is(EntityTypeTags.FREEZE_IMMUNE_ENTITY_TYPES)),
    CHILL(Items.ICE, e -> e.getType().is(EntityTypeTags.FREEZE_HURTS_EXTRA_TYPES)),
    FIRE(Items.BLAZE_POWDER, LivingEntity::fireImmune),
    UNDEAD(Items.BONE, LivingEntity::isInvertedHealAndHarm),
    POISON(Items.MILK_BUCKET, e -> !e.isInvertedHealAndHarm() && !e.canBeAffected(new MobEffectInstance(MobEffects.POISON))),
    CLIMB(Items.LADDER, e -> e instanceof Mob m && m.getNavigation() instanceof WallClimberNavigation),
    LEAP(Items.RABBIT_FOOT, e -> has(e, LeapAtTargetGoal.class)),
    BREAK_DOORS(Items.IRON_AXE, e -> has(e, BreakDoorGoal.class)),
    OPEN_DOORS(Items.OAK_DOOR, e -> has(e, OpenDoorGoal.class)),
    ROOTED(Items.ANVIL, e -> e.getAttributes().hasAttribute(Attributes.KNOCKBACK_RESISTANCE) && e.getAttributeBaseValue(Attributes.KNOCKBACK_RESISTANCE) >= 1),
    SHOAL(Items.TROPICAL_FISH, e -> has(e, FollowFlockLeaderGoal.class)),
    CARAVAN(Items.LEAD, e -> has(e, LlamaFollowCaravanGoal.class)),
    CLAMOR(Items.GOAT_HORN, e -> goals(e).anyMatch(g -> g instanceof HurtByTargetGoal && ((HurtByGoalAccess) g).exile$callsItsKind())),
    NEUTRAL(Items.SHIELD, e -> e instanceof NeutralMob),
    RANGED(Items.BOW, e -> e instanceof RangedAttackMob),
    GRAZE(Items.SHORT_GRASS, e -> has(e, EatBlockGoal.class)),
    BREATH(Items.TURTLE_HELMET, e -> e.canBreatheUnderwater() && !e.isInvertedHealAndHarm() && !(e instanceof WaterAnimal)),
    STRAND(Items.COD, e -> e instanceof WaterAnimal),
    FLY(Items.FEATHER, BodyTrait::flies),
    FALL(Items.HAY_BLOCK, e -> e.getType().is(EntityTypeTags.FALL_DAMAGE_IMMUNE) && !flies(e)),
    TEMPT(Items.CARROT_ON_A_STICK, e -> has(e, TemptGoal.class)),
    YOUNG(Items.EGG, e -> has(e, FollowParentGoal.class)),
    PANIC(Items.LEATHER_BOOTS, e -> has(e, PanicGoal.class)),
    SHARD_SHOT(Items.AMETHYST_SHARD, e -> MobTraits.traits(e).contains(Variants.Trait.SHARD_SHOT)),
    SOURING_BOLT(Items.ECHO_SHARD, e -> MobTraits.traits(e).contains(Variants.Trait.SOURING_BOLT)),
    BURNING(Items.BLAZE_POWDER, e -> MobTraits.traits(e).contains(Variants.Trait.BURNING)),
    CHARGED(Items.LIGHTNING_ROD, e -> MobTraits.traits(e).contains(Variants.Trait.CHARGED)),
    SHIELDING(Items.SHIELD, e -> MobTraits.traits(e).contains(Variants.Trait.SHIELDING)),
    HUSHED(Items.SCULK_SENSOR, e -> MobTraits.traits(e).contains(Variants.Trait.HUSHED)),
    FRENZY(Items.NETHER_STAR, e -> MobTraits.traits(e).contains(Variants.Trait.FRENZY)),
    VENOMOUS(Items.SPIDER_EYE, e -> MobTraits.traits(e).contains(Variants.Trait.VENOMOUS)),
    BULWARK(Items.IRON_CHESTPLATE, e -> MobTraits.traits(e).contains(Variants.Trait.BULWARK)),
    RALLYING(Items.GOAT_HORN, e -> MobTraits.traits(e).contains(Variants.Trait.RALLYING)),
    SIPHONING(Items.REDSTONE, e -> MobTraits.traits(e).contains(Variants.Trait.SIPHONING)),
    DISPLACING(Items.ENDER_PEARL, e -> MobTraits.traits(e).contains(Variants.Trait.DISPLACING));

    private final ItemLike icon;
    private final Predicate<LivingEntity> read;
    private final TagKey<EntityType<?>> tag = TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "trait/" + id()));

    BodyTrait(ItemLike icon, Predicate<LivingEntity> read) {
        this.icon = icon;
        this.read = read;
    }

    public String id() { return name().toLowerCase(Locale.ROOT); }

    public ItemLike icon() { return icon; }

    /** Its scholarly name's lang key. */
    public String key() { return "exile_bestiary.trait." + id(); }

    public static Optional<BodyTrait> byId(String id) { return Arrays.stream(values()).filter(t -> t.id().equals(id)).findFirst(); }

    /** The traits of a creature, rarest first. Its goals are only there to read on the server. */
    static List<String> of(LivingEntity e) {
        return Arrays.stream(values()).filter(t -> e.getType().is(t.tag) || t.read.test(e)).map(BodyTrait::id).toList();
    }

    /** Every goal a creature has, hunting ones too. */
    static Stream<Goal> goals(LivingEntity e) {
        return e instanceof Mob m ? Stream.concat(m.goalSelector.getAvailableGoals().stream(), m.targetSelector.getAvailableGoals().stream())
                .map(g -> g.getGoal()) : Stream.empty();
    }

    private static boolean has(LivingEntity e, Class<? extends Goal> goal) { return goals(e).anyMatch(goal::isInstance); }

    private static boolean burnsByDay(LivingEntity e) {
        return e instanceof Zombie z && !e.fireImmune() && ((ZombieAccess) z).exile$burnsByDay()
                || e instanceof AbstractSkeleton && !e.fireImmune() || e instanceof Phantom;
    }

    private static boolean flies(LivingEntity e) {
        return e instanceof FlyingMob || e instanceof Mob m && m.getNavigation() instanceof FlyingPathNavigation;
    }
}
