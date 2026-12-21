package com.cybersicilian.exile_core.variant;

import com.cybersicilian.exile.rules.Scaling;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ExileAttachments;
import com.cybersicilian.exile_core.event.MobLevels;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Random;
import java.util.WeakHashMap;
import java.util.stream.StreamSupport;
import com.cybersicilian.exile_core.world.weather.SkyHooks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Mob variants in the world (#2182, rules in {@link Variants} and {@link VariantRules}). A monster's natural spawn
 * where a rule holds takes the rule's variant: its traits rolled from the shared table, a band up and a glow if the rule
 * says. All of it is written on the mob ({@value #TAG}), so it survives saves and later rule changes. The verbs run from
 * one server tick over the variant mobs alone (a weak set filled at spawn and on load), never over every entity.
 *
 * <p>The shard and the souring bolt are their own projectile ({@link VariantShot}), drawn as their items for now; the
 * glow is a ring of end-rod motes. A rule's {@code drop} is empty in our data: Resonant motes were dropped (#533 call 2).
 */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class MobTraits {
    /** The persistent-data compound a variant mob carries. */
    public static final String TAG = "exile_core:variant";
    private static final TagKey<EntityType<?>> BOSSES =
            TagKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("c", "bosses"));
    private static final int SHOT_EVERY = 60, BOLT_EVERY = 80;
    private static final double SHOT_MIN = 4, SHOT_MAX = 16;
    private static final Random RNG = new Random();
    /** The variant mobs alive in loaded chunks, with each one's tick count since it joined. */
    private static final Map<Mob, int[]> LIVE = new WeakHashMap<>();

    private MobTraits() {
    }

    @SubscribeEvent
    static void onReload(AddReloadListenerEvent e) {
        e.addListener(VariantRules.INSTANCE);
    }

    /** After the level is written ({@link MobLevels}), so a band up moves the level the place gave. */
    @SubscribeEvent(priority = EventPriority.LOW)
    static void onSpawn(FinalizeSpawnEvent event) {
        if (event.getSpawnType() != MobSpawnType.NATURAL) return;
        Mob mob = event.getEntity();
        if (!(mob instanceof Enemy) || mob.getType().is(BOSSES) || mob.getPersistentData().contains(TAG)) return;
        ServerLevel level = event.getLevel().getLevel();
        BlockPos pos = BlockPos.containing(event.getX(), event.getY(), event.getZ());
        VariantRules.INSTANCE.at(level, pos).ifPresent(r -> apply(mob, r, level));
    }

    /** Makes {@code mob} a variant of {@code rule} now, rolling affixes unlocked by its act (also the GameTests' way in). */
    public static void apply(Mob mob, VariantRules.Rule rule, ServerLevel level) {
        apply(mob, rule, Variants.rollForAct(rule.traits(), rule.traitActs(), actOf(mob), rule.rollsIn(level.getServer()), RNG));
    }

    /** The Exile act of {@code mob}'s level (defaults to Act 1 when un-leveled so Act 1 affixes are open). */
    public static int actOf(Mob mob) {
        return Math.max(1, Scaling.actForLevel(MobLevels.levelOf(mob).orElse(Scaling.ACT_BANDS[1][0])));
    }

    /** As {@link #apply(Mob, VariantRules.Rule, ServerLevel)} with the traits given. */
    public static void apply(Mob mob, VariantRules.Rule rule, List<Variants.Trait> traits) {
        CompoundTag t = new CompoundTag();
        t.putString("variant", rule.variant());
        ListTag list = new ListTag();
        for (Variants.Trait tr : traits) list.add(StringTag.valueOf(tr.id()));
        t.put("traits", list);
        t.putBoolean("glow", rule.glow());
        t.putString("split_into", rule.splitInto());
        t.putString("sours_to", rule.soursTo());
        t.putString("drop", rule.drop());
        mob.getPersistentData().put(TAG, t);
        if (rule.bandUp() > 0) {
            OptionalInt lv = MobLevels.levelOf(mob);
            if (lv.isPresent()) mob.getPersistentData().putInt(MobLevels.TAG, Variants.bandUp(lv.getAsInt(), rule.bandUp()));
        }
        syncTraits(mob, traits);
        LIVE.put(mob, new int[1]);
    }

    /**
     * Gives a variant mob {@code traits} in place of the ones it carries, its variant, level and glow kept (the
     * Eclipse leader's crater trick, #1166). A mob that is no variant is left alone.
     */
    public static void retrait(Mob mob, List<Variants.Trait> traits) {
        CompoundTag t = mob.getPersistentData().getCompound(TAG);
        if (!t.contains("variant")) return;
        ListTag list = new ListTag();
        for (Variants.Trait tr : traits) list.add(StringTag.valueOf(tr.id()));
        t.put("traits", list);
        mob.getPersistentData().put(TAG, t);
        syncTraits(mob, traits);
    }

    private static void syncTraits(Mob mob, List<Variants.Trait> traits) {
        mob.setData(ExileAttachments.VARIANT_AFFIX.get(), traits.isEmpty() ? "" : traits.getFirst().id());
        if (traits.contains(Variants.Trait.HUSHED)) mob.setSilent(true);
    }

    /** The variant a mob carries, if any. */
    public static Optional<String> variant(LivingEntity e) {
        CompoundTag t = e.getPersistentData().getCompound(TAG);
        return t.contains("variant") ? Optional.of(t.getString("variant")) : Optional.empty();
    }

    /** The traits a mob carries. */
    public static List<Variants.Trait> traits(LivingEntity e) {
        List<Variants.Trait> out = new ArrayList<>();
        for (Tag s : e.getPersistentData().getCompound(TAG).getList("traits", Tag.TAG_STRING)) {
            Variants.Trait.byId(s.getAsString()).ifPresent(out::add);
        }
        return out;
    }

    /** Primary affix shown as an overhead icon (reads synced attachment on clients, persistent data on server). */
    public static Optional<Variants.Trait> iconTrait(LivingEntity e) {
        List<Variants.Trait> local = traits(e);
        if (!local.isEmpty()) return Optional.of(local.getFirst());
        String synced = e.getData(ExileAttachments.VARIANT_AFFIX.get());
        return synced.isEmpty() ? Optional.empty() : Variants.Trait.byId(synced);
    }

    /** Icon item rendered overhead and in UI for {@code trait} (#3373). */
    public static Item iconItem(Variants.Trait trait) {
        return switch (trait) {
            case SHARD_SHOT -> Items.AMETHYST_SHARD;
            case SPLIT -> Items.SLIME_BALL;
            case SOURING_BOLT -> Items.ECHO_SHARD;
            case CLIMB -> Items.LADDER;
            case BURNING -> Items.BLAZE_POWDER;
            case CHARGED -> Items.LIGHTNING_ROD;
            case SHIELDING -> Items.SHIELD;
            case HUSHED -> Items.SCULK_SENSOR;
            case FRENZY -> Items.NETHER_STAR;
            case VENOMOUS -> Items.SPIDER_EYE;
            case BULWARK -> Items.IRON_CHESTPLATE;
            case RALLYING -> Items.GOAT_HORN;
            case SIPHONING -> Items.REDSTONE;
            case DISPLACING -> Items.ENDER_PEARL;
        };
    }

    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof Mob m && m.getPersistentData().contains(TAG)) {
            LIVE.putIfAbsent(m, new int[1]);
            syncTraits(m, traits(m));
        }
    }

    // --- the verbs ---

    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        if (LIVE.isEmpty()) return;
        for (Map.Entry<Mob, int[]> e : List.copyOf(LIVE.entrySet())) {
            Mob m = e.getKey();
            if (m.isRemoved() || !m.isAlive() || !(m.level() instanceof ServerLevel level)) {
                if (m.isRemoved()) LIVE.remove(m);
                continue;
            }
            int t = ++e.getValue()[0];
            List<Variants.Trait> traits = traits(m);
            CompoundTag tag = m.getPersistentData().getCompound(TAG);
            if (traits.contains(Variants.Trait.CLIMB) && m.horizontalCollision && m.getTarget() != null) {
                m.setDeltaMovement(m.getDeltaMovement().x, 0.2, m.getDeltaMovement().z);
                m.resetFallDistance();
            }
            if (t % 10 == 0) {
                // The tell at rest: Starborn glow; every variant gives off a spark now and then.
                if (tag.getBoolean("glow")) level.sendParticles(ParticleTypes.END_ROD, m.getX(), m.getY() + m.getBbHeight() * 0.6, m.getZ(), 2, 0.3, 0.4, 0.3, 0.0);
                else if (t % 40 == 0) level.sendParticles(ParticleTypes.ELECTRIC_SPARK, m.getX(), m.getY() + m.getBbHeight() * 0.6, m.getZ(), 2, 0.3, 0.3, 0.3, 0.0);
            }
            if (traits.contains(Variants.Trait.SHARD_SHOT) && t % SHOT_EVERY == 0) shoot(level, m, "");
            if (traits.contains(Variants.Trait.SOURING_BOLT) && t % BOLT_EVERY == BOLT_EVERY / 2) shoot(level, m, tag.getString("sours_to"));
            if (traits.contains(Variants.Trait.BURNING)) tickBurning(level, m, t);
            if (traits.contains(Variants.Trait.VENOMOUS) && t % 50 == 0) {
                level.sendParticles(ParticleTypes.SNEEZE, m.getX(), m.getY() + m.getBbHeight() * 0.6, m.getZ(), 4, 0.3, 0.3, 0.3, 0.01);
            }
            if (traits.contains(Variants.Trait.CHARGED)) tickCharged(level, m, t);
            if (traits.contains(Variants.Trait.BULWARK) && t % 80 == 0) {
                level.sendParticles(ParticleTypes.CRIT, m.getX(), m.getY() + m.getBbHeight() * 0.5, m.getZ(), 5, 0.35, 0.35, 0.35, 0.02);
            }
            if (traits.contains(Variants.Trait.SHIELDING)) tickShielding(level, m, t);
            if (traits.contains(Variants.Trait.RALLYING)) tickRallying(level, m, t);
            if (traits.contains(Variants.Trait.HUSHED) && t % 20 == 0) {
                m.setSilent(true);
                level.sendParticles(ParticleTypes.SCULK_CHARGE_POP, m.getX(), m.getY() + 0.3, m.getZ(), 2, 0.25, 0.2, 0.25, 0.01);
            }
            if (traits.contains(Variants.Trait.SIPHONING) && t % 50 == 25) {
                level.sendParticles(ParticleTypes.CRIMSON_SPORE, m.getX(), m.getY() + m.getBbHeight() * 0.6, m.getZ(), 6, 0.3, 0.3, 0.3, 0.02);
            }
            if (traits.contains(Variants.Trait.FRENZY) && !tag.getBoolean("frenzied") && m.getHealth() < m.getMaxHealth() / 2) {
                tag.putBoolean("frenzied", true);
                m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 600, 1));
                m.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 600, 0));
                level.sendParticles(ParticleTypes.ANGRY_VILLAGER, m.getX(), m.getY() + m.getBbHeight(), m.getZ(), 4, 0.3, 0.2, 0.3, 0.0);
                m.playSound(SoundEvents.RAVAGER_ROAR, 0.8F, 1.6F);
            }
            if (traits.contains(Variants.Trait.DISPLACING)) tickDisplacing(level, m, t);
        }
    }

    private static void tickBurning(ServerLevel level, Mob m, int t) {
        if (t % 60 == 40) {
            level.sendParticles(ParticleTypes.FLAME, m.getX(), m.getY() + m.getBbHeight() * 0.6, m.getZ(), 8, 0.35, 0.35, 0.35, 0.04);
            m.playSound(SoundEvents.BLAZE_SHOOT, 0.5F, 1.4F);
        } else if (t % 60 == 0) {
            LivingEntity target = m.getTarget();
            if (target != null && target.isAlive() && m.distanceTo(target) <= 3.5) {
                target.setRemainingFireTicks(Math.max(target.getRemainingFireTicks(), 60));
                target.hurt(level.damageSources().onFire(), 1.5F);
            }
        }
    }

    private static void tickCharged(ServerLevel level, Mob m, int t) {
        if (t % 80 == 60) {
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, m.getX(), m.getY() + m.getBbHeight() * 0.7, m.getZ(), 10, 0.4, 0.4, 0.4, 0.08);
            m.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.7F, 1.8F);
        } else if (t % 80 == 0) {
            LivingEntity target = m.getTarget();
            if (target != null && target.isAlive() && m.distanceTo(target) <= 6.0 && m.hasLineOfSight(target)
                    && StreamSupport.stream(target.getArmorSlots().spliterator(), false).anyMatch(SkyHooks::conductive)) {
                target.hurt(level.damageSources().lightningBolt(), 2.0F);
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getY() + target.getBbHeight() * 0.5,
                        target.getZ(), 12, 0.3, 0.4, 0.3, 0.1);
                m.playSound(SoundEvents.LIGHTNING_BOLT_THUNDER, 0.4F, 1.8F);
            }
        }
    }

    private static void tickShielding(ServerLevel level, Mob m, int t) {
        if (t % 100 == 80) {
            level.sendParticles(ParticleTypes.WAX_ON, m.getX(), m.getY() + m.getBbHeight() * 0.6, m.getZ(), 8, 0.5, 0.4, 0.5, 0.02);
            m.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.6F, 1.3F);
        } else if (t % 100 == 0) {
            for (Mob ally : level.getEntitiesOfClass(Mob.class, m.getBoundingBox().inflate(6.0),
                    a -> a != m && a instanceof Enemy && a.isAlive())) {
                ally.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 80, 0));
            }
        }
    }

    private static void tickRallying(ServerLevel level, Mob m, int t) {
        if (t % 100 == 80) {
            level.sendParticles(ParticleTypes.NOTE, m.getX(), m.getY() + m.getBbHeight() + 0.2, m.getZ(), 4, 0.4, 0.2, 0.4, 0.0);
            m.playSound(SoundEvents.RAID_HORN.value(), 0.5F, 1.4F);
        } else if (t % 100 == 0) {
            for (Mob ally : level.getEntitiesOfClass(Mob.class, m.getBoundingBox().inflate(8.0),
                    a -> a != m && a instanceof Enemy && a.isAlive())) {
                ally.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 80, 0));
                ally.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 80, 0));
            }
        }
    }

    private static void tickDisplacing(ServerLevel level, Mob m, int t) {
        if (t % 100 == 80) {
            level.sendParticles(ParticleTypes.PORTAL, m.getX(), m.getY() + m.getBbHeight() * 0.5, m.getZ(), 8, 0.35, 0.4, 0.35, 0.05);
        } else if (t % 100 == 0) {
            LivingEntity target = m.getTarget();
            if (target == null || !target.isAlive() || !m.hasLineOfSight(target)) return;
            double dist = m.distanceTo(target);
            if (dist < 4.0 || dist > 16.0) return;
            double dx = target.getX() - m.getX();
            double dz = target.getZ() - m.getZ();
            double tx = target.getX() - (dx / dist) * 2.0;
            double tz = target.getZ() - (dz / dist) * 2.0;
            if (level.noCollision(m, m.getBoundingBox().move(tx - m.getX(), target.getY() - m.getY(), tz - m.getZ()))) {
                m.teleportTo(tx, target.getY(), tz);
                m.playSound(SoundEvents.ENDERMAN_TELEPORT, 0.7F, 1.1F);
                level.sendParticles(ParticleTypes.PORTAL, tx, target.getY() + m.getBbHeight() * 0.5, tz, 12, 0.3, 0.4, 0.3, 0.05);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    static void onHit(LivingIncomingDamageEvent event) {
        if (event.isCanceled() || event.getAmount() <= 0 || event.getEntity().level().isClientSide()) return;
        if (event.getEntity() instanceof Mob victim && traits(victim).contains(Variants.Trait.BULWARK)
                && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            event.setAmount(event.getAmount() * 0.75F);
        }
        if (event.getSource().getEntity() instanceof Mob attacker && attacker != event.getEntity()) {
            List<Variants.Trait> attackerTraits = traits(attacker);
            if (attackerTraits.contains(Variants.Trait.VENOMOUS)) {
                event.getEntity().addEffect(new MobEffectInstance(MobEffects.POISON, 80, 0));
            }
            if (attackerTraits.contains(Variants.Trait.SIPHONING)) {
                attacker.heal(Math.max(1.0F, event.getAmount() * 0.35F));
                if (attacker.level() instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.HEART, attacker.getX(), attacker.getY() + attacker.getBbHeight() + 0.1,
                            attacker.getZ(), 2, 0.2, 0.2, 0.2, 0.0);
                }
            }
        }
    }

    @SubscribeEvent
    static void onKnockback(LivingKnockBackEvent event) {
        if (event.getEntity() instanceof Mob victim && traits(victim).contains(Variants.Trait.BULWARK)) {
            event.setStrength(event.getStrength() * 0.5F);
        }
    }

    /** A shard (or, with {@code soursTo}, a souring bolt, {@link VariantShot}) at its target when it is in range and in sight. */
    private static void shoot(ServerLevel level, Mob m, String soursTo) {
        LivingEntity target = m.getTarget();
        if (target == null || !m.hasLineOfSight(target)) return;
        double d = m.distanceTo(target);
        if (d < SHOT_MIN || d > SHOT_MAX) return;
        VariantShot shot = new VariantShot(level, m, soursTo);
        double dx = target.getX() - shot.getX(), dz = target.getZ() - shot.getZ();
        double dy = target.getY(0.5) - shot.getY() + Math.sqrt(dx * dx + dz * dz) * 0.05;
        shot.shoot(dx, dy, dz, 1.4F, 6F);
        level.addFreshEntity(shot);
        m.playSound(shot.bolt() ? SoundEvents.AMETHYST_BLOCK_RESONATE : SoundEvents.AMETHYST_CLUSTER_BREAK, 1.0F, 1.4F);
    }

    /** A splitter dies into two of its rule's kind; any variant leaves its rule's drop. */
    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Mob m) || !(m.level() instanceof ServerLevel level)) return;
        CompoundTag tag = m.getPersistentData().getCompound(TAG);
        if (!tag.contains("variant")) return;
        LIVE.remove(m);
        if (traits(m).contains(Variants.Trait.SPLIT)) {
            Optional<EntityType<?>> type = EntityType.byString(tag.getString("split_into"));
            for (int i = 0; i < 2 && type.isPresent(); i++) {
                if (!(type.get().create(level) instanceof Mob child)) break;
                child.moveTo(m.getX() + RNG.nextGaussian() * 0.4, m.getY(), m.getZ() + RNG.nextGaussian() * 0.4, RNG.nextFloat() * 360F, 0F);
                child.finalizeSpawn(level, level.getCurrentDifficultyAt(child.blockPosition()), MobSpawnType.MOB_SUMMONED, null);
                level.addFreshEntity(child);
            }
        }
        ResourceLocation drop = ResourceLocation.tryParse(tag.getString("drop"));
        if (drop != null && !tag.getString("drop").isEmpty()) {
            BuiltInRegistries.ITEM.getOptional(drop).ifPresent(i -> m.spawnAtLocation(new ItemStack(i)));
        }
    }
}
