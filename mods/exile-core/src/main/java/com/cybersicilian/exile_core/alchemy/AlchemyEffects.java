package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.spellcraft.Stains;
import com.cybersicilian.exile.rules.spellcraft.Stain;

import com.cybersicilian.exile.rules.alchemy.AlchemyBrew;
import com.cybersicilian.exile.rules.alchemy.AlchemyConfig;
import com.cybersicilian.exile.rules.alchemy.AlchemyFinish;
import com.cybersicilian.exile.rules.alchemy.AlchemyMap;
import com.cybersicilian.exile.rules.alchemy.AlchemyPotency;
import com.cybersicilian.exile.rules.alchemy.BrewKind;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.TreeTonics;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.joml.Vector3f;

/**
 * What brewed effects do (Alchemy tab, the full roster). Each effect's JSON names its mechanisms: a vanilla status
 * effect, a temporary attribute modifier, healing (life flasks heal over 2 seconds unless Quick), mana, an instant
 * action (homing, scatter, fondness), or a custom effect that is only recorded on the player for its own system to
 * read through {@link #level}. Flasks carry combat verbs (Fury: your attacks can't be interrupted) as custom effects;
 * no brew raises a skill level (Skills and perks tab, third draft).
 */
public final class AlchemyEffects {
    public static final AlchemyConfig CFG = AlchemyConfig.DEFAULTS;
    /** A life flask heals over 2 seconds unless it is Quick. */
    public static final int FLASK_FLOW_TICKS = 40;
    public static final double SPLASH_RADIUS = 2.0;
    public static final double THROW_RANGE = 8.0;

    private AlchemyEffects() {}

    public static AlchemyData data(Player p) { return p.getData(AlchemyRegistry.DATA); }

    /** The grade of an active brewed effect on a player, 0 when none. Other systems read custom effects here. */
    public static int level(Player p, String effectId) { return data(p).level(effectId, p.level().getGameTime()); }

    /**
     * A Gilded draught (#488): every other player within {@link AlchemyFinish#SHARED_RADIUS} gets its effects too.
     * Their sips go through {@link #apply} as {@code thrown}, so they don't count against their tolerance.
     */
    public static void share(LivingEntity drinker, AlchemyComponents.Brew brew) {
        double r = AlchemyFinish.SHARED_RADIUS;
        for (Player p : drinker.level().getEntitiesOfClass(Player.class, drinker.getBoundingBox().inflate(r),
                p -> p != drinker && p.isAlive() && !p.isSpectator() && p.distanceToSqr(drinker) <= r * r)) {
            apply(p, brew, true);
            p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.5f, 1.6f);   // shared: the gilt dust shows whose
        }
        if (drinker.level() instanceof ServerLevel level) {
            level.sendParticles(new DustParticleOptions(GILT_DUST, 1.0f), drinker.getX(), drinker.getY() + 1, drinker.getZ(),
                    SHARE_PARTICLES, r / 2, 0.5, r / 2, 0);
        }
    }

    private static final Vector3f GILT_DUST = new Vector3f(1.0f, 0.82f, 0.25f);
    private static final int SHARE_PARTICLES = 24;

    /** Applies a vial's effects to a target; {@code thrown} marks splash and lingering hits and shared sips. */
    public static void apply(LivingEntity target, AlchemyComponents.Brew brew, boolean thrown) {
        AlchemyFinish.Stats stats = brew.stats();
        for (AlchemyComponents.BrewEffect e : brew.effects()) {
            String id = e.id();
            int grade = e.grade();
            if (brew.sludge()) {
                AlchemyTables.MapEntry m = AlchemyTables.map(brew.map());
                if (m == null || m.map().nodes().isEmpty()) continue;
                AlchemyMap.Node pick = AlchemyBrew.sludgeEffect(m.map(), brew.seed());
                id = pick.id();
                grade = 1;
            }
            AlchemyTables.EffectSpec spec = AlchemyTables.effect(id);
            if (spec == null) {
                ExileCore.LOGGER.warn("No alchemy effect {}", id);
                continue;
            }
            applyOne(target, spec, grade, stats, brew.masterwork(), brew.lasting(), thrown, brew.finishes().contains("decanted"));
        }
    }

    static void applyOne(LivingEntity target, AlchemyTables.EffectSpec spec, int grade, AlchemyFinish.Stats stats,
                         boolean masterwork, boolean thrown) {
        applyOne(target, spec, grade, stats, masterwork, 1, thrown);
    }

    /** Armour that lengthens the brews its wearer takes when all four pieces are worn (Hexalia's Moonweave, #1497). */
    public static final TagKey<Item> LENGTHENS_BREWS = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "lengthens_brews"));
    /** How much longer a full {@link #LENGTHENS_BREWS} set makes a brew last (Hexalia's own figure). */
    static final double WORN_LASTING = 1.5;

    /** {@link #WORN_LASTING} when every armour slot holds a {@link #LENGTHENS_BREWS} piece, else 1. */
    static double wornLasting(LivingEntity target) {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.isArmor() && !target.getItemBySlot(slot).is(LENGTHENS_BREWS)) return 1;
        }
        return WORN_LASTING;
    }

    /** One effect of a vial; {@code lasting} is the brewer's lengthening ({@link AlchemyComponents.Brew#lasting}). */
    static void applyOne(LivingEntity target, AlchemyTables.EffectSpec spec, int grade, AlchemyFinish.Stats stats,
                         boolean masterwork, double lasting, boolean thrown) {
        applyOne(target, spec, grade, stats, masterwork, lasting, thrown, false);
    }

    private static void applyOne(LivingEntity target, AlchemyTables.EffectSpec spec, int grade, AlchemyFinish.Stats stats,
                                 boolean masterwork, double lasting, boolean thrown, boolean half) {
        Level level = target.level();
        long now = level.getGameTime();
        double str = stats.strengthMult();
        int ticks = spec.seconds() > 0 ? AlchemyPotency.durationTicks(spec.seconds(), stats.durationMult() * (half ? .5 : 1), masterwork,
                lasting * wornLasting(target), CFG) : 0;
        ServerPlayer player = target instanceof ServerPlayer sp ? sp : null;
        boolean recorded = false;

        if (spec.heal() > 0) {
            double amount = AlchemyPotency.magnitude(spec.heal(), grade, str, CFG);
            if (player == null) target.heal((float) amount);
            else if (stats.instant()) heal(player, amount);
            else data(player).healOver(amount, FLASK_FLOW_TICKS);
        }
        if (spec.mana() > 0 && player != null) data(player).addMana(AlchemyPotency.magnitude(spec.mana(), grade, str, CFG));
        if (spec.mobEffect() != null && ticks > 0) {
            mobEffect(spec.mobEffect()).ifPresent(h -> target.addEffect(
                    new MobEffectInstance(h, ticks, AlchemyPotency.amplifier(grade, str) + spec.amplifierBonus())));
        }
        if (player == null) {   // the rest are a player's; a creature takes thrown instants and custom effects itself
            if (spec.instant() != null) AlchemyInstants.creature(target, spec.instant(), grade);
            else if (spec.custom() && ticks > 0) DraughtVerbs.mark(target, spec.id(), ticks);
            return;
        }

        if (spec.attribute() != null && ticks > 0) {
            double amount = AlchemyPotency.magnitude(spec.attribute().amount(), grade, str, CFG);
            addModifier(player, spec, amount);
            data(player).activate(new AlchemyData.Active(spec.id(), spec.kind().id(), grade, amount, now + ticks,
                    countsTolerance(spec, stats, thrown), true));
            recorded = true;
        }
        // a thrown tree tonic or coaxing draught pours where it splashes (BrewItem.throwBrew), not round whoever stood in
        // the splash; a form is only ever taken by drinking it: a thrown Sanguine draught never turns the player it splashes
        if (spec.instant() != null && !(thrown && (TreeTonics.is(spec.instant()) || KeystoneHerbBlock.COAX.equals(spec.instant())
                || ReagentBrews.pours(spec.instant()) || com.cybersicilian.exile_core.forms.Forms.givesForm(spec.instant())))) {
            instant(player, spec.instant(), grade);
        }
        if (!recorded && ticks > 0) {
            data(player).activate(new AlchemyData.Active(spec.id(), spec.kind().id(), grade,
                    AlchemyPotency.magnitude(1, grade, str, CFG), now + ticks, countsTolerance(spec, stats, thrown), false));
        }
    }

    private static boolean countsTolerance(AlchemyTables.EffectSpec spec, AlchemyFinish.Stats stats, boolean thrown) {
        return spec.kind() == BrewKind.DRAUGHT && stats.countsTolerance() && !thrown;
    }

    // --- coatings --------------------------------------------------------------------------------------------

    /** A coated weapon's hit on a target: the oil smears on (Oiled, for fire words to burst), then its effect. */
    public static void coatingHit(LivingEntity target, AlchemyComponents.Coating coating) {
        Stains.apply(target, Stain.OILED);
        AlchemyTables.EffectSpec spec = AlchemyTables.effect(coating.effect());
        if (spec == null || spec.onHit() == null) return;
        AlchemyTables.OnHit hit = spec.onHit();
        double grow = 1 + CFG.potencyPerGrade() * (coating.grade() - 1);
        if (hit.mobEffect() != null && hit.seconds() > 0) {
            mobEffect(hit.mobEffect()).ifPresent(h -> target.addEffect(
                    new MobEffectInstance(h, (int) Math.round(hit.seconds() * 20 * grow), coating.grade() - 1)));
        }
        if (hit.ignite() > 0) target.setRemainingFireTicks(Math.max(target.getRemainingFireTicks(), (int) Math.round(hit.ignite() * 20 * grow)));
        if (hit.confetti() && target.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.FIREWORK, target.getX(), target.getY() + target.getBbHeight() / 2, target.getZ(),
                    12, 0.3, 0.3, 0.3, 0.1);
        }
    }

    /** A flask's heal on a player: through the body's flask treatment when First Aid is loaded. */
    private static void heal(ServerPlayer player, double amount) {
        if (!ExileBody.flask(player, amount)) player.heal((float) amount);
    }

    // --- ticking ---------------------------------------------------------------------------------------------

    /** Every player tick: flowing heals, expiry, and the effects that act over time (Smolder). */
    public static void tick(ServerPlayer player) {
        AlchemyData d = data(player);
        double heal = d.takeHeal();
        if (heal > 0) heal(player, heal);
        long now = player.level().getGameTime();
        if (now % 20 != 0) return;
        for (AlchemyData.Active a : d.expire(now)) if (a.attribute()) removeModifier(player, a.id());
        int smolder = d.level("smolder", now);
        if (smolder > 0) {
            double r = 2.5 + 0.5 * smolder;
            for (LivingEntity e : player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(r),
                    e -> e instanceof Enemy && e.isAlive())) {
                e.setRemainingFireTicks(Math.max(e.getRemainingFireTicks(), 40));
            }
        }
    }

    /** Transient modifiers are lost on logout; put the active ones back. */
    public static void restoreModifiers(ServerPlayer player) {
        long now = player.level().getGameTime();
        for (AlchemyData.Active a : data(player).active()) {
            if (!a.attribute() || a.untilTick() <= now) continue;
            AlchemyTables.EffectSpec spec = AlchemyTables.effect(a.id());
            if (spec != null && spec.attribute() != null) addModifier(player, spec, a.magnitude());
        }
    }

    // --- helpers ---------------------------------------------------------------------------------------------

    static Optional<? extends Holder<MobEffect>> mobEffect(String id) {
        try {
            return BuiltInRegistries.MOB_EFFECT.getHolder(ResourceLocation.parse(id));
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    static ResourceLocation modifierId(String effectId) {
        return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "alchemy/" + effectId);
    }

    private static void addModifier(ServerPlayer player, AlchemyTables.EffectSpec spec, double amount) {
        Optional<? extends Holder<Attribute>> attr = BuiltInRegistries.ATTRIBUTE.getHolder(spec.attribute().id());
        if (attr.isEmpty()) return;
        AttributeInstance inst = player.getAttribute(attr.get());
        if (inst == null) return;
        inst.addOrUpdateTransientModifier(new AttributeModifier(modifierId(spec.id()), amount, spec.attribute().operation()));
    }

    private static void removeModifier(ServerPlayer player, String effectId) {
        AlchemyTables.EffectSpec spec = AlchemyTables.effect(effectId);
        if (spec == null || spec.attribute() == null) return;
        BuiltInRegistries.ATTRIBUTE.getHolder(spec.attribute().id()).ifPresent(h -> {
            AttributeInstance inst = player.getAttribute(h);
            if (inst != null) inst.removeModifier(modifierId(effectId));
        });
    }

    /** Instant draughts. Tether and round-trip need the group and rift systems and only say so for now. */
    static void instant(ServerPlayer player, String action, int grade) {
        switch (action) {
            case "homing" -> {
                ServerLevel target = player.server.getLevel(player.getRespawnDimension());
                BlockPos at = player.getRespawnPosition();
                if (at == null) {   // no spawn set (a shallow grave sets none): the home's bed, if any
                    target = player.server.overworld();
                    at = com.cybersicilian.exile_core.house.Houses.homeBed(player, net.minecraft.world.level.Level.OVERWORLD).orElse(null);
                }
                if (target == null || at == null) {
                    target = player.server.overworld();
                    at = target.getSharedSpawnPos();
                }
                player.teleportTo(target, at.getX() + 0.5, at.getY() + 0.6, at.getZ() + 0.5, player.getYRot(), player.getXRot());
            }
            case "scatter" -> {
                if (level(player, DraughtVerbs.ANCHOR) > 0) {
                    Cue.no(player, Why.TURNED);   // anchored: nothing moves you, not even this
                    return;
                }
                Level level = player.level();
                for (int i = 0; i < 16; i++) {
                    double x = player.getX() + (player.getRandom().nextDouble() - 0.5) * 32;
                    double y = Mth.clamp(player.getY() + (player.getRandom().nextInt(32) - 16), level.getMinBuildHeight(),
                            level.getMinBuildHeight() + level.dimensionType().logicalHeight() - 1);
                    double z = player.getZ() + (player.getRandom().nextDouble() - 0.5) * 32;
                    if (player.randomTeleport(x, y, z, true)) break;
                }
            }
            case "fondness" -> {
                double r = 6 + 2 * grade;
                List<Animal> animals = player.level().getEntitiesOfClass(Animal.class, player.getBoundingBox().inflate(r));
                for (Animal a : animals) if (a.canFallInLove() && !a.isBaby()) a.setInLove(player);
            }
            default -> {
                if (!AlchemyInstants.run(player, action, grade)) Cue.no(player, Why.MISSING);   // an action this build does not know yet
            }
        }
    }
}
