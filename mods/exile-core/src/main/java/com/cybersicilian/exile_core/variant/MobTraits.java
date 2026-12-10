package com.cybersicilian.exile_core.variant;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.event.MobLevels;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Random;
import java.util.WeakHashMap;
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
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Mob variants in the world (#2182, rules in {@link Variants} and {@link VariantRules}). A monster's natural spawn
 * where a rule holds takes the rule's variant: its traits rolled from the shared table, a band up and a glow if the rule
 * says. All of it is written on the mob ({@value #TAG}), so it survives saves and later rule changes. The verbs run from
 * one server tick over the variant mobs alone (a weak set filled at spawn and on load), never over every entity.
 *
 * <p>Stand-ins: the shard and the resonance bolt fly as plain arrows (no pickup) until they have their own projectiles;
 * the glow is a ring of end-rod motes.
 */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class MobTraits {
    /** The persistent-data compound a variant mob carries. */
    public static final String TAG = "exile_core:variant";
    /** On a bolt: the block it sours what it strikes into. */
    private static final String SOURS = "exile_core:sours";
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

    /** Makes {@code mob} a variant of {@code rule} now (also the GameTests' and commands' way in). */
    public static void apply(Mob mob, VariantRules.Rule rule, ServerLevel level) {
        apply(mob, rule, Variants.roll(rule.traits(), rule.rollsIn(level.getServer()), RNG));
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

    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof Mob m && m.getPersistentData().contains(TAG)) {
            LIVE.putIfAbsent(m, new int[1]);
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
            if (traits.contains(Variants.Trait.FRENZY) && !tag.getBoolean("frenzied") && m.getHealth() < m.getMaxHealth() / 2) {
                tag.putBoolean("frenzied", true);
                m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 600, 1));
                m.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 600, 0));
                level.sendParticles(ParticleTypes.ANGRY_VILLAGER, m.getX(), m.getY() + m.getBbHeight(), m.getZ(), 4, 0.3, 0.2, 0.3, 0.0);
                m.playSound(SoundEvents.RAVAGER_ROAR, 0.8F, 1.6F);
            }
        }
    }

    /** A shard (or, with {@code soursTo}, a souring bolt) at its target when it is in range and in sight. */
    private static void shoot(ServerLevel level, Mob m, String soursTo) {
        LivingEntity target = m.getTarget();
        if (target == null || !m.hasLineOfSight(target)) return;
        double d = m.distanceTo(target);
        if (d < SHOT_MIN || d > SHOT_MAX) return;
        Arrow a = new Arrow(level, m, new ItemStack(Items.ARROW), null);
        a.pickup = AbstractArrow.Pickup.DISALLOWED;
        a.setBaseDamage(soursTo.isEmpty() ? 2.0 : 1.0);
        if (!soursTo.isEmpty()) a.getPersistentData().putString(SOURS, soursTo);
        double dx = target.getX() - m.getX(), dz = target.getZ() - m.getZ();
        double dy = target.getY(0.33) - a.getY() + Math.sqrt(dx * dx + dz * dz) * 0.2;
        a.shoot(dx, dy, dz, 1.4F, 6F);
        level.addFreshEntity(a);
        m.playSound(soursTo.isEmpty() ? SoundEvents.AMETHYST_CLUSTER_BREAK : SoundEvents.AMETHYST_BLOCK_RESONATE, 1.0F, 1.4F);
    }

    /** A souring bolt that strikes a block turns it to its rule's ground (never a block entity or an unbreakable block). */
    @SubscribeEvent
    static void onImpact(ProjectileImpactEvent event) {
        if (!(event.getProjectile().level() instanceof ServerLevel level)) return;
        String to = event.getProjectile().getPersistentData().getString(SOURS);
        if (to.isEmpty() || !(event.getRayTraceResult() instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
        ResourceLocation id = ResourceLocation.tryParse(to);
        Optional<Block> block = id == null ? Optional.empty() : BuiltInRegistries.BLOCK.getOptional(id);
        BlockPos p = hit.getBlockPos();
        var state = level.getBlockState(p);
        if (block.isEmpty() || state.hasBlockEntity() || state.getDestroySpeed(level, p) < 0 || state.isAir()) return;
        level.setBlockAndUpdate(p, block.get().defaultBlockState());
        level.playSound(null, p, SoundEvents.AMETHYST_BLOCK_CHIME, net.minecraft.sounds.SoundSource.HOSTILE, 1.0F, 0.7F);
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
