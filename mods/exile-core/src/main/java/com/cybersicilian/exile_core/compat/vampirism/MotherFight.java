package com.cybersicilian.exile_core.compat.vampirism;

import com.cybersicilian.exile_core.ExileCore;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

/**
 * The Mother's fight, our layer over Vampirism's (#3161, docs/bosses/31-mother.md § The fight). Vampirism wakes her
 * remains and puts a dummy creature ({@code vampirism:vulnerable_remains_dummy}) on each to be struck; this adds the
 * boss rules on top, by entity id (Exile Core does not compile against Vampirism):
 * <ul>
 *   <li><b>The pulse.</b> One remains at a time draws. A red sap pulse climbs to it for {@link #TELL} ticks with a
 *       heartbeat at it (the tell), then it is drawing for {@link #DRAW} ticks ({@link #DRAW_HALF} once half her
 *       remains are gone), and the pulse moves on, never to the remains struck last. With one left it never leaves.</li>
 *   <li><b>The lever.</b> A remains takes full damage only while it is drawing; a dormant one, or one the pulse is
 *       still climbing to, takes {@link #DORMANT}. Any damage counts, whatever the source.</li>
 *   <li><b>Root lash.</b> Her one blow: the floor roots lash where a player stands, {@link #LASH_TELL} ticks after
 *       the soil heaves and dark-red motes rise in a ring the size of the strike. A step dodges it.</li>
 *   <li><b>Gloamroot.</b> When her last remains is cut with players in the chamber, the root mass gives up
 *       {@link #GLOAMROOT_MIN} to {@link #GLOAMROOT_MAX} Gloamroot ({@code exile_tinkers:gloamroot}) beside
 *       Vampirism's own drops.</li>
 * </ul>
 * Her particles are her own: {@code exile_core:mother/pulse} and {@code exile_core:mother/lash}.
 */
public final class MotherFight {
    static final int TELL = 40, DRAW = 120, DRAW_HALF = 80;
    static final int LASH_TELL = 20, LASH_EVERY = 100, LASH_EVERY_HALF = 60;
    static final float DORMANT = 0.25F, LASH_SHARE = 0.12F;
    static final double CHAMBER = 48.0, NEAR = 32.0, LASH_RADIUS = 2.0;
    static final int GLOAMROOT_MIN = 3, GLOAMROOT_MAX = 6;
    static final ResourceLocation GLOAMROOT = ResourceLocation.fromNamespaceAndPath("exile_tinkers", "gloamroot");
    static final ResourceKey<DamageType> LASH_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "mother_lash"));

    public static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, ExileCore.MODID);
    /** Red sap motes climbing the roots to the remains that draws. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> PULSE =
            PARTICLES.register("mother/pulse", () -> new SimpleParticleType(true));
    /** Soil and root splinters where a lash will strike, and where it does. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> LASH =
            PARTICLES.register("mother/lash", () -> new SimpleParticleType(true));

    private static final List<Chamber> CHAMBERS = new ArrayList<>();
    /** Remains whose blow the mixin already weighed, and the tick it did: the damage event must not weigh it again. */
    private static final Map<Entity, Long> WEIGHED = new WeakHashMap<>();

    private MotherFight() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(MotherFight::joined);
        NeoForge.EVENT_BUS.addListener(MotherFight::levelTick);
        NeoForge.EVENT_BUS.addListener(MotherFight::damaged);
    }

    static boolean isRemains(Entity entity) {
        return MotherReveal.DUMMY.equals(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()));
    }

    // ---- one chamber ----

    private static final class Chamber {
        final ResourceKey<Level> dim;
        final List<Entity> remains = new ArrayList<>();
        /** The most remains seen awake at once: "half gone" is counted against it. */
        int most;
        /** How many were cut with players near, and where the last one was. */
        int cut;
        Vec3 lastAt = Vec3.ZERO;
        /** The remains the pulse is on, the one struck last, and ticks into this beat (the tell, then the draw). */
        @Nullable Entity drawing, lastStruck;
        int clock;
        /** The lash winding up: where, and ticks left; and ticks to the next one. */
        @Nullable Vec3 lashAt;
        int lashLeft, lashIn = LASH_EVERY;

        Chamber(ResourceKey<Level> dim) {
            this.dim = dim;
        }

        Vec3 centre() {
            if (remains.isEmpty()) return lastAt;
            Vec3 c = Vec3.ZERO;
            for (Entity r : remains) c = c.add(r.position());
            return c.scale(1.0 / remains.size());
        }

        boolean holds(Level level, Vec3 at) {
            return dim.equals(level.dimension()) && centre().distanceToSqr(at) < CHAMBER * CHAMBER;
        }

        boolean halfGone() {
            return remains.size() * 2 <= most;
        }

        boolean draws(Entity r) {
            return r == drawing && clock > TELL;
        }
    }

    private static @Nullable Chamber of(Entity remains) {
        for (Chamber c : CHAMBERS) if (c.remains.contains(remains)) return c;
        return null;
    }

    private static void joined(EntityJoinLevelEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level) || !isRemains(e.getEntity()) || of(e.getEntity()) != null) return;
        Vec3 at = e.getEntity().position();
        Chamber chamber = null;
        for (Chamber c : CHAMBERS) if (c.holds(level, at)) chamber = c;
        if (chamber == null) CHAMBERS.add(chamber = new Chamber(level.dimension()));
        chamber.remains.add(e.getEntity());
        chamber.most = Math.max(chamber.most, chamber.remains.size());
    }

    // ---- the lever ----

    /**
     * {@code amount} of damage aimed at {@code remains}, as the pulse lets it land: whole while it draws, a quarter
     * otherwise. Called from the remains' own {@code hurt} (mixin {@code MotherRemainsHurtMixin}), which notes that it
     * weighed the blow so {@link #damaged} leaves it alone.
     */
    public static float weigh(Entity remains, float amount) {
        if (remains.level().isClientSide) return amount;
        WEIGHED.put(remains, remains.level().getGameTime());
        return weighed(remains, amount);
    }

    private static float weighed(Entity remains, float amount) {
        Chamber c = of(remains);
        if (c == null) return amount;
        c.lastStruck = remains;
        return c.draws(remains) ? amount : amount * DORMANT;
    }

    /** The same rule for a remains whose {@code hurt} the mixin did not reach (another build of Vampirism). */
    private static void damaged(LivingIncomingDamageEvent e) {
        Entity remains = e.getEntity();
        if (remains.level().isClientSide || !isRemains(remains)) return;
        Long at = WEIGHED.get(remains);
        if (at != null && at == remains.level().getGameTime()) return;
        e.setAmount(weighed(remains, e.getAmount()));
    }

    // ---- every tick ----

    private static void levelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level) || CHAMBERS.isEmpty()) return;
        for (Iterator<Chamber> it = CHAMBERS.iterator(); it.hasNext(); ) {
            Chamber c = it.next();
            if (c.dim.equals(level.dimension()) && !tick(level, c)) it.remove();
        }
    }

    /** One chamber's tick. False when it has no remains left: the chamber is done with. */
    private static boolean tick(ServerLevel level, Chamber c) {
        Vec3 centre = c.centre();
        List<ServerPlayer> players = level.getPlayers(p -> p.isAlive() && !p.isSpectator()
                && p.position().distanceToSqr(centre) < NEAR * NEAR);
        for (Iterator<Entity> it = c.remains.iterator(); it.hasNext(); ) {
            Entity r = it.next();
            if (r.isAlive() && !r.isRemoved()) continue;
            it.remove();
            if (!players.isEmpty()) { // cut, not put back to sleep by an empty chamber
                c.cut++;
                c.lastAt = r.position();
                burst(level, r.position(), 24);
            }
            if (c.drawing == r) c.drawing = null;
            if (c.lastStruck == r) c.lastStruck = null;
        }
        if (c.remains.isEmpty()) {
            if (c.cut > 0 && !players.isEmpty()) fell(level, c);
            return false;
        }
        if (players.isEmpty()) { // nobody here: she rests, and the next arrival starts the pulse afresh
            c.drawing = null;
            c.clock = 0;
            c.lashAt = null;
            c.lashIn = LASH_EVERY;
            return true;
        }
        pulse(level, c);
        lash(level, c, players);
        return true;
    }

    // ---- the pulse ----

    private static void pulse(ServerLevel level, Chamber c) {
        int window = c.halfGone() ? DRAW_HALF : DRAW;
        boolean over = c.clock >= TELL + window && c.remains.size() > 1; // with one left it never leaves it
        if (c.drawing == null || over) {
            c.drawing = next(level.getRandom(), c);
            c.clock = 0;
        }
        Entity at = c.drawing;
        c.clock++;
        Vec3 top = at.position().add(0.0, at.getBbHeight() * 0.5, 0.0);
        if (c.clock <= TELL) { // the tell: the pulse climbs its roots, a heartbeat at it
            double rise = c.clock / (double) TELL;
            Vec3 p = top.add(0.0, -3.0 * (1.0 - rise), 0.0);
            level.sendParticles(PULSE.get(), p.x, p.y, p.z, 3, 0.25, 0.1, 0.25, 0.0);
            if (c.clock % 10 == 1) beat(level, top, 0.6F + 0.4F * (float) rise);
            if (c.clock == TELL) {
                level.sendParticles(PULSE.get(), top.x, top.y, top.z, 20, 0.4, 0.4, 0.4, 0.02);
                beat(level, top, 1.2F);
            }
            return;
        }
        if (c.clock % 4 == 0) level.sendParticles(PULSE.get(), top.x, top.y, top.z, 2, 0.3, 0.3, 0.3, 0.01);
        if (c.clock % (c.halfGone() ? 12 : 20) == 0) beat(level, top, c.halfGone() ? 1.3F : 1.0F); // it quickens as they fall
    }

    /** The remains the pulse moves to: any but the one it is on and the one struck last, where there is a choice. */
    private static Entity next(RandomSource random, Chamber c) {
        List<Entity> pool = new ArrayList<>(c.remains);
        if (pool.size() > 1) pool.remove(c.drawing);
        if (pool.size() > 1) pool.remove(c.lastStruck);
        return pool.get(random.nextInt(pool.size()));
    }

    private static void beat(ServerLevel level, Vec3 at, float pitch) {
        level.playSound(null, at.x, at.y, at.z, SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 3.0F, pitch);
    }

    private static void burst(ServerLevel level, Vec3 at, int count) {
        level.sendParticles(LASH.get(), at.x, at.y + 0.5, at.z, count, 0.5, 0.5, 0.5, 0.08);
    }

    // ---- the root lash ----

    private static void lash(ServerLevel level, Chamber c, List<ServerPlayer> players) {
        if (c.lashAt == null) {
            if (--c.lashIn > 0) return;
            ServerPlayer target = players.get(level.getRandom().nextInt(players.size()));
            if (target.isCreative()) return; // try again next tick: she doesn't lash at someone she can't hurt
            c.lashAt = target.position();
            c.lashLeft = LASH_TELL;
            c.lashIn = c.halfGone() ? LASH_EVERY_HALF : LASH_EVERY;
            level.playSound(null, c.lashAt.x, c.lashAt.y, c.lashAt.z, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.HOSTILE, 2.0F, 0.6F);
        }
        Vec3 at = c.lashAt;
        if (c.lashLeft-- > 0) { // the soil heaves: dark-red motes rise in a ring the size of the strike
            for (int k = 0; k < 6; k++) {
                double a = (k / 6.0 + c.lashLeft * 0.03) * Math.PI * 2.0;
                level.sendParticles(LASH.get(), at.x + Math.cos(a) * LASH_RADIUS, at.y + 0.1, at.z + Math.sin(a) * LASH_RADIUS,
                        1, 0.05, 0.0, 0.05, 0.02);
            }
            return;
        }
        c.lashAt = null;
        burst(level, at, 30);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.ROOTS_BREAK, SoundSource.HOSTILE, 3.0F, 0.5F);
        DamageSource source = new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(LASH_DAMAGE));
        for (ServerPlayer p : players) {
            double dx = p.getX() - at.x, dz = p.getZ() - at.z;
            if (dx * dx + dz * dz > LASH_RADIUS * LASH_RADIUS || Math.abs(p.getY() - at.y) > 2.5) continue;
            if (p.hurt(source, Math.max(2.0F, p.getMaxHealth() * LASH_SHARE))) {
                p.push(0.0, 0.45, 0.0);
                p.hurtMarked = true;
            }
        }
    }

    // ---- her fall ----

    /** The last remains is cut: the root mass gives up its heartwood where it fell. */
    private static void fell(ServerLevel level, Chamber c) {
        Item gloamroot = BuiltInRegistries.ITEM.getOptional(GLOAMROOT).orElse(null);
        if (gloamroot == null) return; // Exile Tinkers isn't here: Vampirism's drops stand alone
        int count = GLOAMROOT_MIN + level.getRandom().nextInt(GLOAMROOT_MAX - GLOAMROOT_MIN + 1);
        ItemEntity drop = new ItemEntity(level, c.lastAt.x, c.lastAt.y + 0.5, c.lastAt.z, new ItemStack(gloamroot, count));
        drop.setDefaultPickUpDelay();
        level.addFreshEntity(drop);
        burst(level, c.lastAt, 40);
    }
}
