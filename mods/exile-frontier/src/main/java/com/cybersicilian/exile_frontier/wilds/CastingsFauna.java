package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

/**
 * The Castings (docs/plans/mob-rosters.md, Act 4): what the Sunken Foundry poured, five crude cast-iron figures, each
 * a {@link RingBeast} with one verb, held to the plan's "Mobs feel like Minecraft" rules.
 * <ul>
 *   <li><b>Cast Husk</b> ({@link CastHuskEntity}): an edge glances off its plate until a blunt blow dents it away.</li>
 *   <li><b>Pourer</b> ({@link PourerEntity}): tips molten metal into a puddle that burns, then cools into ore.</li>
 *   <li><b>Mouldmaker</b> ({@link MouldmakerEntity}): walks to where a Husk fell and stands a new one up.</li>
 *   <li><b>Clinker</b> ({@link ClinkerEntity}): a flake that re-plates a Husk, or clings to you and slows you.</li>
 *   <li><b>Drop Hammer</b> ({@link DropHammerEntity}): the Foundry's rare spawn; it comes down on where you stood.</li>
 * </ul>
 * This class also keeps the two short lists the family shares, both in memory only and pruned by game time: where
 * Husks <b>fell</b> lately ({@link #fell}, {@link #nearestFallen}), which the Mouldmaker reads, and the molten
 * <b>puddles</b> a Pourer leaves ({@link #pour}), which {@link #onTick} burns, quenches and cools. No block is ever
 * placed or changed. Spawns are the biome modifier {@code exile_frontier:castings_spawns} (a stand-in habitat) until
 * the Foundry's own rosters name them. Written 2026-12-15, not compiled.
 */
public final class CastingsFauna {
    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ExileFrontier.MOD_ID);

    /** Held weapons whose blow glances off a Cast Husk's plate: swords, axes and the pack's other blades. */
    public static final TagKey<Item> GLANCES_OFF_PLATE = TagKey.create(Registries.ITEM, ExileFrontier.id("glances_off_plate"));
    /** What a cooled puddle leaves: one raw ore from this tag. */
    public static final TagKey<Item> POURED_ORE = TagKey.create(Registries.ITEM, ExileFrontier.id("poured_ore"));

    /** A fallen Husk is remembered for {@link #FALLEN_LIFE} ticks, {@link #FALLEN_KEPT} of them a dimension. */
    static final int FALLEN_LIFE = 1200, FALLEN_KEPT = 32;
    /** A puddle lasts {@link #PUDDLE} ticks and bites every {@link #BITE} for {@link #HARM}, with {@link #BURN} ticks of fire. */
    static final int PUDDLE = 100, BITE = 10, BURN = 60;
    static final float HARM = 3.0F;
    /** How far a splash of water reaches, to quench a puddle or wash a Clinker's scale off. */
    static final double SPLASH = 3.0;

    public static final DeferredHolder<EntityType<?>, EntityType<CastHuskEntity>> CAST_HUSK =
            monster("cast_husk", CastHuskEntity::new, 0.7F, 1.9F);
    public static final DeferredHolder<EntityType<?>, EntityType<PourerEntity>> POURER =
            monster("pourer", PourerEntity::new, 0.7F, 1.6F);
    public static final DeferredHolder<EntityType<?>, EntityType<MouldmakerEntity>> MOULDMAKER =
            monster("mouldmaker", MouldmakerEntity::new, 1.2F, 2.2F);
    public static final DeferredHolder<EntityType<?>, EntityType<ClinkerEntity>> CLINKER =
            monster("clinker", ClinkerEntity::new, 0.4F, 0.3F);
    public static final DeferredHolder<EntityType<?>, EntityType<DropHammerEntity>> DROP_HAMMER =
            monster("drop_hammer", DropHammerEntity::new, 1.4F, 2.4F);

    /** Marks the family: a puddle does not burn what the Foundry poured. */
    interface Cast {
    }

    record Fallen(BlockPos at, long when) {
    }

    record Puddle(BlockPos at, long until) {
    }

    private static final Map<ResourceKey<Level>, List<Fallen>> FALLEN = new HashMap<>();
    private static final Map<ResourceKey<Level>, List<Puddle>> PUDDLES = new HashMap<>();

    private CastingsFauna() {
    }

    /** Cast iron: fire and lava do nothing to it. */
    private static <T extends Mob> DeferredHolder<EntityType<?>, EntityType<T>> monster(String id, EntityType.EntityFactory<T> factory,
            float width, float height) {
        return ENTITIES.register(id, () -> EntityType.Builder.of(factory, MobCategory.MONSTER)
                .sized(width, height).fireImmune().clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":" + id));
    }

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        modBus.addListener(CastingsFauna::attributes);
        modBus.addListener(CastingsFauna::placements);
        NeoForge.EVENT_BUS.addListener(CastingsFauna::onTick);
        NeoForge.EVENT_BUS.addListener(CastingsFauna::onSplash);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(CAST_HUSK.get(), CastHuskEntity.castHusk().build());
        event.put(POURER.get(), PourerEntity.pourer().build());
        event.put(MOULDMAKER.get(), MouldmakerEntity.mouldmaker().build());
        event.put(CLINKER.get(), ClinkerEntity.clinker().build());
        event.put(DROP_HAMMER.get(), DropHammerEntity.dropHammer().build());
    }

    private static void placements(RegisterSpawnPlacementsEvent event) {
        place(event, CAST_HUSK.get());
        place(event, POURER.get());
        place(event, MOULDMAKER.get());
        place(event, CLINKER.get());
        place(event, DROP_HAMMER.get());
    }

    /** The Foundry's halls are lit by its own fires: the Castings come in any light. */
    private static <T extends Monster> void place(RegisterSpawnPlacementsEvent event, EntityType<T> type) {
        event.register(type, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, LandfallFauna::anyLight,
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }

    // ---- where Husks fell ----

    /** A Husk fell at {@code at}: a Mouldmaker may find it for {@link #FALLEN_LIFE} ticks. */
    static void fell(Level level, BlockPos at) {
        List<Fallen> list = FALLEN.computeIfAbsent(level.dimension(), key -> new ArrayList<>());
        list.add(new Fallen(at.immutable(), level.getGameTime()));
        if (list.size() > FALLEN_KEPT) list.remove(0);
    }

    /** The nearest place within {@code range} of {@code from} where a Husk fell lately, or null. */
    static @Nullable BlockPos nearestFallen(Level level, Vec3 from, double range) {
        List<Fallen> list = FALLEN.get(level.dimension());
        if (list == null) return null;
        long now = level.getGameTime();
        list.removeIf(f -> now - f.when() > FALLEN_LIFE || f.when() > now); // the second: left from another world
        BlockPos best = null;
        double near = range * range;
        for (Fallen f : list) {
            double d = f.at().distToCenterSqr(from);
            if (d <= near) {
                near = d;
                best = f.at();
            }
        }
        return best;
    }

    /** The Husk at {@code at} was stood up again (or given up on). */
    static void stood(Level level, BlockPos at) {
        List<Fallen> list = FALLEN.get(level.dimension());
        if (list != null) list.removeIf(f -> f.at().equals(at));
    }

    // ---- puddles ----

    /** The open block over the first solid floor at or up to three under {@code from}, or null. */
    static @Nullable BlockPos floor(Level level, BlockPos from) {
        BlockPos.MutableBlockPos at = from.mutable();
        for (int i = 0; i < 4; i++) {
            BlockPos under = at.below();
            if (level.getBlockState(under).isFaceSturdy(level, under, Direction.UP)) {
                return level.getBlockState(at).getCollisionShape(level, at).isEmpty() ? at.immutable() : null;
            }
            at.move(Direction.DOWN);
        }
        return null;
    }

    /** Molten metal lands on the floor at {@code at}: three blocks square, for {@link #PUDDLE} ticks. */
    static void pour(Level level, BlockPos at) {
        PUDDLES.computeIfAbsent(level.dimension(), key -> new ArrayList<>()).add(new Puddle(at.immutable(), level.getGameTime() + PUDDLE));
        level.playSound(null, at, SoundEvents.BUCKET_EMPTY_LAVA, SoundSource.HOSTILE, 1.0F, 0.8F);
    }

    /** GameTests: how many puddles lie in {@code level}. */
    static int puddles(Level level) {
        List<Puddle> list = PUDDLES.get(level.dimension());
        return list == null ? 0 : list.size();
    }

    /** Whether water touches the puddle at {@code at}: water in it or beside it, or rain on it. */
    static boolean wet(Level level, BlockPos at) {
        if (level.isRainingAt(at.above())) return true;
        for (BlockPos near : BlockPos.betweenClosed(at.offset(-2, 0, -2), at.offset(2, 1, 2))) {
            if (level.getFluidState(near).is(FluidTags.WATER)) return true;
        }
        return false;
    }

    /**
     * Every puddle, each tick: it spits, and every {@link #BITE} ticks whatever stands in it that the Foundry did not
     * pour takes {@link #HARM} as a hot floor (so Fire Resistance answers it) and catches fire. Water touching it
     * quenches it at once; either way it ends as one raw ore ({@link #POURED_ORE}) lying where it was.
     */
    private static void onTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        List<Puddle> list = PUDDLES.get(level.dimension());
        if (list == null || list.isEmpty()) return;
        long now = level.getGameTime();
        for (Iterator<Puddle> it = list.iterator(); it.hasNext();) {
            Puddle puddle = it.next();
            BlockPos at = puddle.at();
            if (puddle.until() - now > PUDDLE || !level.isLoaded(at)) { // left from another world, or out of reach
                it.remove();
                continue;
            }
            boolean quenched = wet(level, at);
            if (quenched || now >= puddle.until()) {
                it.remove();
                cool(level, at, quenched);
                continue;
            }
            if (now % 5 == 0) {
                level.sendParticles(ParticleTypes.LAVA, at.getX() + 0.5, at.getY() + 0.1, at.getZ() + 0.5, 3, 0.9, 0.0, 0.9, 0.0);
                level.sendParticles(ParticleTypes.FLAME, at.getX() + 0.5, at.getY() + 0.1, at.getZ() + 0.5, 6, 0.9, 0.0, 0.9, 0.0);
            }
            if (now % BITE == 0) {
                for (LivingEntity in : level.getEntitiesOfClass(LivingEntity.class, new AABB(at).inflate(1.0, 0.25, 1.0),
                        e -> e.isAlive() && !(e instanceof Cast))) {
                    if (in.hurt(level.damageSources().hotFloor(), HARM)) in.setRemainingFireTicks(Math.max(in.getRemainingFireTicks(), BURN));
                }
            }
        }
    }

    /** The puddle sets: a hiss of steam if water did it, and one raw ore left to take. */
    private static void cool(ServerLevel level, BlockPos at, boolean quenched) {
        Item ore = BuiltInRegistries.ITEM.getTag(POURED_ORE).flatMap(set -> set.getRandomElement(level.getRandom()))
                .map(Holder::value).orElse(Items.RAW_IRON);
        level.addFreshEntity(new ItemEntity(level, at.getX() + 0.5, at.getY() + 0.2, at.getZ() + 0.5, new ItemStack(ore)));
        level.playSound(null, at, quenched ? SoundEvents.FIRE_EXTINGUISH : SoundEvents.LAVA_EXTINGUISH, SoundSource.HOSTILE, 1.0F, 1.0F);
        level.sendParticles(quenched ? ParticleTypes.CLOUD : ParticleTypes.LARGE_SMOKE, at.getX() + 0.5, at.getY() + 0.3, at.getZ() + 0.5,
                quenched ? 20 : 8, 0.8, 0.2, 0.8, 0.02);
    }

    /**
     * A splash bottle of water breaks: every puddle within {@link #SPLASH} blocks is quenched and the slowing is
     * washed off whoever stands there. (Vanilla already hurts the Clinkers it wets: they are sensitive to water.)
     */
    private static void onSplash(ProjectileImpactEvent event) {
        if (!(event.getProjectile() instanceof ThrownPotion potion) || !(potion.level() instanceof ServerLevel level)
                || !potion.getItem().getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.WATER)) {
            return;
        }
        Vec3 hit = event.getRayTraceResult().getLocation();
        List<Puddle> list = PUDDLES.get(level.dimension());
        if (list != null) {
            for (Iterator<Puddle> it = list.iterator(); it.hasNext();) {
                Puddle puddle = it.next();
                if (puddle.at().distToCenterSqr(hit) > (SPLASH + 1.0) * (SPLASH + 1.0)) continue;
                it.remove();
                cool(level, puddle.at(), true);
            }
        }
        for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, new AABB(hit, hit).inflate(SPLASH),
                e -> !(e instanceof Cast))) {
            near.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        }
    }
}
