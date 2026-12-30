package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.event.CombatEvents;
import com.cybersicilian.exile_core.world.weather.Sky;
import java.util.Comparator;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/**
 * Throwing's perks on a thrown weapon's flight and hit (#2421). A spear is a thrown polearm (entity tag
 * {@code exile_core:projectiles/polearms}: the trident, a thrown Tinkers tool).
 * <ul>
 *   <li><b>Hobble</b>: a thrown hit low on a foe (its lower third) slows it, four seconds.</li>
 *   <li><b>Ricochet</b>: a thrown spear that hits bounces on to the nearest other hostile within 6 blocks, for half
 *       the blow.</li>
 *   <li><b>Tether</b>: crouch as your thrown spear lands, within 32 blocks, and it pulls you to it.</li>
 *   <li><b>Thunderspear</b>: a thrown spear that hits a foe under an open, thundering sky calls lightning on it.</li>
 *   <li><b>Volley Throw</b>: a thrown weapon flies with a twin a little to its side; the twin can't be picked up and
 *       is gone once it lands.</li>
 * </ul>
 * Bosses are never slowed by Hobble; Ricochet and Thunderspear strike them as anything else.
 */
public final class ThrowPerks {
    public static final String HOBBLE = "throwing.hobble", RICOCHET = "throwing.ricochet", TETHER = "throwing.tether",
            THUNDERSPEAR = "throwing.thunderspear", VOLLEY = "throwing.volley_throw";
    static final TagKey<EntityType<?>> SPEARS = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "projectiles/polearms"));
    static final double BOUNCE = 6, TETHER_REACH = 32, LOW = 0.34;
    static final float BOUNCE_SHARE = 0.5F, TWIN_TURN = 0.14F;
    static final int HOBBLED = 80;
    private static final String TWIN = "exile_volley_twin", CALLED = "exile_thunderspear";
    /** Ricochet's own bounce, so it never bounces again. */
    private static boolean bouncing;
    private static final ResourceLocation STORMWIRE = ResourceLocation.parse("exile_frontier:strikefields");

    private ThrowPerks() {}

    private static final java.util.Map<ServerPlayer,Long> volleys = new java.util.WeakHashMap<>();
    public static boolean stormReady(ServerPlayer p) { return !volleys.containsKey(p); }
    public static void spendStorm(ServerPlayer p) { volleys.put(p,p.level().getGameTime()); }
    static void maintainStorm(ServerPlayer p,long now) {
        Long last = volleys.get(p);
        if (last == null) return;
        if (HornPerks.fighting(p)) volleys.put(p,now);
        else if (now - last >= 100) volleys.remove(p);
    }

    // Tinkers sends knives, chakrams and spears as the same thrown_tool entity.
    static boolean spear(Projectile shot) {
        if (!shot.getType().is(SPEARS)) return false;
        if (!(shot instanceof AbstractArrow arrow)) return true;
        var item = arrow.getPickupItemStackOrigin();
        return item.is(net.minecraft.world.item.Items.TRIDENT) || "polearm".equals(CombatEvents.meleeKind(item))
                || PerkAction.is(item, ".*(spear|javelin|trident|lance|pike)");
    }

    static boolean blade(AbstractArrow shot) {
        var item = shot.getPickupItemStackOrigin();
        return item.is(com.cybersicilian.exile_core.combat.KnifeBandolier.KNIVES)
                || item.is(CHAKRAMS) || PerkAction.is(item,".*(chakram|knife|throwing_axe|dagger)");
    }

    private static final TagKey<net.minecraft.world.item.Item> CHAKRAMS = TagKey.create(Registries.ITEM,
            ResourceLocation.parse("exile_tinkers:artefacts/chakram"));

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ThrowPerks::onHit);
        NeoForge.EVENT_BUS.addListener(ThrowPerks::onImpact);
        NeoForge.EVENT_BUS.addListener(ThrowPerks::onJoin);
    }

    /** The thrower behind a thrown weapon, or null. */
    private static ServerPlayer thrower(Entity direct) {
        if (!(direct instanceof Projectile shot) || !(shot.getOwner() instanceof ServerPlayer p)) return null;
        return CombatEvents.shotSkill(shot, p) == Skill.THROWING ? p : null;
    }

    /** Hobble, Ricochet, Thunderspear. */
    private static void onHit(LivingDamageEvent.Post e) {
        if (bouncing || !(e.getSource().getDirectEntity() instanceof Projectile shot)) return;
        ServerPlayer p = thrower(shot);
        if (p == null || e.getEntity() == p) return;
        LivingEntity foe = e.getEntity();
        boolean spear = spear(shot);
        if (shot.getY() < foe.getY() + foe.getBbHeight() * LOW && !foe.getType().is(Tags.EntityTypes.BOSSES)
                && ExileSkills.has(p, HOBBLE)) {
            foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, HOBBLED, 1), p);
        }
        if (spear && ExileSkills.has(p, RICOCHET)) bounce(p, shot, foe, e.getNewDamage() * BOUNCE_SHARE);
        if (spear && foe.level() instanceof ServerLevel level && (level.dimension().location().equals(STORMWIRE)
                || Sky.thunderingNear(level, foe.blockPosition()) && level.canSeeSky(foe.blockPosition()))
                && !shot.getPersistentData().getBoolean(CALLED) && ExileSkills.has(p, THUNDERSPEAR)) {
            shot.getPersistentData().putBoolean(CALLED, true);
            LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
            if (bolt != null) {
                bolt.moveTo(Vec3.atBottomCenterOf(foe.blockPosition()));
                bolt.setCause(p);
                level.addFreshEntity(bolt);
            }
        }
    }

    private static void bounce(ServerPlayer p, Projectile shot, LivingEntity from, float amount) {
        if (amount <= 0 || !(from.level() instanceof ServerLevel level)) return;
        LivingEntity next = level.getEntitiesOfClass(LivingEntity.class, from.getBoundingBox().inflate(BOUNCE),
                        o -> o != from && o != p && o.isAlive() && o instanceof Enemy && from.hasLineOfSight(o)).stream()
                .min(Comparator.comparingDouble(o -> o.distanceToSqr(from))).orElse(null);
        if (next == null) return;
        Vec3 a = from.getEyePosition(), b = next.getEyePosition();
        for (int i = 1; i < 8; i++) {
            Vec3 at = a.lerp(b, i / 8.0);
            level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        }
        bouncing = true;
        try {
            next.hurt(p.damageSources().thrown(shot, p), amount);
        } finally {
            bouncing = false;
        }
    }

    /** Tether, and a twin's end once it lands. */
    private static void onImpact(ProjectileImpactEvent e) {
        Projectile shot = e.getProjectile();
        if (!(shot.level() instanceof ServerLevel level)) return;
        if (shot.getPersistentData().getBoolean(TWIN)) {
            MinecraftServer server = level.getServer();
            server.tell(new TickTask(server.getTickCount() + 1, shot::discard));
            return;
        }
        ServerPlayer p = thrower(shot);
        if (p == null || !spear(shot) || !p.isShiftKeyDown() || p.level() != level
                || !ExileSkills.has(p, TETHER)) return;
        Vec3 to = e.getRayTraceResult().getLocation().subtract(p.position());
        double far = to.length();
        if (far > TETHER_REACH || far < 2) return;
        Vec3 pull = to.normalize().scale(Math.min(2.5, far * 0.25)).add(0, 0.4, 0);
        p.setDeltaMovement(pull);
        p.hurtMarked = true;
        p.fallDistance = 0;
        level.playSound(null, p.blockPosition(), SoundEvents.FISHING_BOBBER_RETRIEVE, SoundSource.PLAYERS, 1.0F, 0.8F);
    }

    /** Volley Throw: a fresh thrown weapon gets its twin, a tick later (never added inside the join itself). */
    private static void onJoin(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() || !(e.getEntity() instanceof AbstractArrow shot) || !(e.getLevel() instanceof ServerLevel level)
                || shot.getPersistentData().getBoolean(TWIN)) return;
        ServerPlayer p = thrower(shot);
        if (p == null || !spear(shot) || !ExileSkills.has(p, VOLLEY)) return;
        MinecraftServer server = level.getServer();
        server.tell(new TickTask(server.getTickCount() + 1, () -> twin(level, shot)));
    }

    private static void twin(ServerLevel level, AbstractArrow shot) {
        if (shot.isRemoved()) return;
        Entity made = shot.getType().create(level);
        if (!(made instanceof AbstractArrow copy)) return;
        CompoundTag tag = shot.saveWithoutId(new CompoundTag());
        tag.remove("UUID");
        copy.load(tag);
        copy.setUUID(UUID.randomUUID());
        copy.setOwner(shot.getOwner());
        copy.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
        copy.getPersistentData().putBoolean(TWIN, true);
        Vec3 v = shot.getDeltaMovement().yRot(TWIN_TURN);
        copy.setDeltaMovement(v);
        copy.setPos(shot.position().add(v.normalize().yRot((float) Math.PI / 2).scale(0.4)));
        level.addFreshEntity(copy);
    }
}
