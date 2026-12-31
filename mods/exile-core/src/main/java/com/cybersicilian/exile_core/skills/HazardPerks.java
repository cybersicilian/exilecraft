package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.body.Sickness;
import com.cybersicilian.exile.rules.resist.Resist;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.resist.Resistances;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The harm affinities' hit perks (#2421, docs/progression/skills-niche-9.md):
 * <ul>
 *   <li><b>Grounding's Overload</b>: a foe that shocks you takes the shock back.</li>
 *   <li><b>Grounding's Arc</b>: half of a shock you take jumps to the nearest foe within 6 blocks.</li>
 *   <li><b>Corrosion's Splash Back</b>: half of the acid you take spatters every foe within 2 blocks.</li>
 *   <li><b>Corrosion's Pitted</b>: for ten seconds after acid touches you, your hits eat a foe's armour.</li>
 *   <li><b>Emberskin's Forged</b>: come out of a fire alive and your next hit sets the foe alight.</li>
 *   <li><b>Emberskin's Trailblazer</b>: while you burn, whatever chases you within 4 blocks catches too.</li>
 *   <li><b>Antivenom's Venomous</b>: while you're poisoned, your bare-handed hits poison.</li>
 *   <li><b>Afterglow's Wash It Off</b>: standing in water clears the radiation dose you carry (not a sickness that has
 *       set in).</li>
 *   <li><b>Afterglow's Hot Touch</b>: while you carry a dose, your hits wither the foe and pass a tenth of it on.</li>
 * </ul>
 * A returned or passed-on harm keeps its own damage type, so the foe's resistances and affinities apply to it. Bosses
 * take the harm but none of the lingering effects.
 */
public final class HazardPerks {
    public static final String OVERLOAD = "grounding.overload", ARC = "grounding.arc",
            SPLASH_BACK = "corrosion.splash_back", PITTED = "corrosion.pitted",
            FORGED = "emberskin.forged", TRAILBLAZER = "emberskin.trailblazer",
            VENOMOUS = "antivenom.venomous", MILKING = "antivenom.milking",
            WASH_IT_OFF = "afterglow.wash_it_off", HOT_TOUCH = "afterglow.hot_touch";
    static final double ARC_RANGE = 6, SPLASH_RANGE = 2, TRAIL_RANGE = 4;
    static final float SHARE = 0.5F;
    static final int PITTED_TICKS = 200, ARMOUR_BITE = 4, TRAIL_FIRE = 3, FORGED_FIRE = 4, HOT_PASS_SHARE = 10;
    private static final String KEY = "exile_hazard_perks";

    /** Set while a perk passes a harm on, so a harm passed to a foe with the same perk doesn't bounce forever. */
    private static boolean passing;

    private HazardPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, HazardPerks::onTaken);
        NeoForge.EVENT_BUS.addListener(HazardPerks::onHit);
        ServerPerkTicks.add(HazardPerks::onTick);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,HazardPerks::onKill);
    }

    private static CompoundTag tag(ServerPlayer p) {
        CompoundTag root = PerkAction.state(p);
        if (!root.contains(KEY)) root.put(KEY, new CompoundTag());
        return root.getCompound(KEY);
    }

    /** Overload and Arc after resistances. Pitted weakens armour only on a direct follow-up. */
    private static void onTaken(LivingIncomingDamageEvent e) {
        if (!passing && !e.isCanceled() && e.getAmount()>0 && e.getSource().getDirectEntity() instanceof ServerPlayer hitter
                && pitting(hitter,e.getEntity()))
            e.addReductionModifier(DamageContainer.Reduction.ARMOR, (c, reduction) -> reduction * .5F);
        if (passing || e.isCanceled() || e.getAmount() <= 0 || !(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        Resist r = Resistances.against(e.getSource());
        if (r == Resist.LIGHTNING) {
            if (e.getSource().getEntity() instanceof LivingEntity foe && foe != p && !p.isAlliedTo(foe)
                    && !(foe instanceof ServerPlayer ally && com.cybersicilian.exile_core.company.Fellows.sameParty(p,ally))
                    && ExileSkills.has(p, OVERLOAD)) {
                pass(p, foe, e.getSource(), e.getAmount());
            }
            if (ExileSkills.has(p, ARC)) {
                Mob near = nearestFoe(p, ARC_RANGE);
                if (near != null) {
                    float half = e.getAmount() * SHARE;
                    e.setAmount(e.getAmount() - half);
                    pass(p, near, e.getSource(), half);
                    p.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, near.getX(), near.getY(0.5), near.getZ(), 10, 0.3, 0.4, 0.3, 0.1);
                }
            }
        }
    }

    private static boolean pitting(ServerPlayer p, LivingEntity foe) {
        if (!NicheActs.real(p) || foe == p || p.isAlliedTo(foe) || !ExileSkills.has(p,PITTED)) return false;
        var t=tag(p);
        long elapsed=p.level().getGameTime()-t.getLong("acid");
        return t.contains("acid") && elapsed >= 0 && elapsed <= PITTED_TICKS;
    }

    private static void splashed(ServerPlayer p, DamageSource source, float taken) {
        tag(p).putLong("acid", p.level().getGameTime());
        if (!ExileSkills.has(p, SPLASH_BACK)) return;
        for (Mob m : PerkAction.near(p, Mob.class, SPLASH_RANGE))
            if (m instanceof Enemy && !p.isAlliedTo(m) && p.hasLineOfSight(m)) pass(p,m,source,taken*SHARE);
    }

    /** The same harm, now dealt by the player. */
    private static void pass(ServerPlayer p, LivingEntity foe, DamageSource from, float amount) {
        passing = true;
        try {
            foe.hurt(new DamageSource(from.typeHolder(), p), amount);
        } finally {
            passing = false;
        }
    }

    static Mob nearestFoe(ServerPlayer p, double range) {
        Mob best = null;
        for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(range), m -> m instanceof Enemy
                && m.isAlive() && !p.isAlliedTo(m) && m.distanceToSqr(p) <= range * range && p.hasLineOfSight(m))) {
            if (best == null || m.distanceToSqr(p) < best.distanceToSqr(p)) best = m;
        }
        return best;
    }

    /** Pitted, Forged, Venomous, Hot Touch: what a player's own blow carries. */
    private static void onHit(LivingDamageEvent.Post e) {
        if (passing || e.getNewDamage() <= 0) return;
        if (e.getEntity() instanceof ServerPlayer victim && NicheActs.real(victim) && Resistances.against(e.getSource()) == Resist.ACID)
            splashed(victim, e.getSource(), e.getNewDamage());
        if (!(e.getSource().getDirectEntity() instanceof ServerPlayer p) || e.getEntity() == p || !NicheActs.real(p)) return;
        LivingEntity foe = e.getEntity();
        boolean boss = foe.getType().is(Tags.EntityTypes.BOSSES);
        CompoundTag t = tag(p);
        if (pitting(p,foe)) {
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                if (!slot.isArmor()) continue;
                ItemStack worn = foe.getItemBySlot(slot);
                if (!worn.isEmpty() && worn.isDamageableItem()) worn.hurtAndBreak(ARMOUR_BITE, foe, slot);
            }
        }
        if (t.getBoolean("forged")) {
            t.remove("forged");
            if (ExileSkills.has(p,FORGED)) foe.igniteForSeconds(FORGED_FIRE);
        }
        if (p.getMainHandItem().isEmpty() && p.hasEffect(MobEffects.POISON) && ExileSkills.has(p, VENOMOUS)) {
            foe.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 0), p);
        }
        var body = ExileBody.data(p).sicknesses();
        double dose = body.exposure(Sickness.RADIATION_SICKNESS);
        if ((dose > 0 || body.active(Sickness.RADIATION_SICKNESS)) && ExileSkills.has(p, HOT_TOUCH)) {
            if (!boss) foe.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 0), p);
            if (dose > 0) {
                double given = dose / HOT_PASS_SHARE;
                body.ease(Sickness.RADIATION_SICKNESS, given, 0);
                if (foe instanceof ServerPlayer other) ExileBody.expose(other, Sickness.RADIATION_SICKNESS, given);
            }
        }
    }

    /** Forged's watch on the fire, Trailblazer's embers, Wash It Off's water. Twice a second. */
    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 10 != 0 || !NicheActs.real(p)) return;
        CompoundTag t = tag(p);
        boolean burning = p.isOnFire();
        if (!p.isAlive()) {
            t.remove("burned");
            t.remove("forged");
            return;
        }
        if (burning) {
            if (ExileSkills.has(p,FORGED)) t.putBoolean("burned", true);
            if (ExileSkills.has(p, TRAILBLAZER)) {
                Vec3 ahead = p.getLookAngle().multiply(1, 0, 1);
                for (Mob m : MovePerks.chasers(p)) {
                    if (m.distanceTo(p) > TRAIL_RANGE || m.position().subtract(p.position()).dot(ahead) > 0) continue;   // behind you
                    m.igniteForSeconds(TRAIL_FIRE);
                }
                p.serverLevel().sendParticles(ParticleTypes.LAVA, p.getX(), p.getY(0.2), p.getZ(), 2, 0.2, 0.1, 0.2, 0);
            }
        } else if (t.getBoolean("burned")) {
            t.remove("burned");
            if (p.isAlive() && ExileSkills.has(p, FORGED)) t.putBoolean("forged", true);
        }
        if (p.isInWater() && p.tickCount % 20 == 0 && ExileSkills.has(p, WASH_IT_OFF)) {
            var body = ExileBody.data(p).sicknesses();
            double dose = body.exposure(Sickness.RADIATION_SICKNESS);
            if (dose > 0) body.ease(Sickness.RADIATION_SICKNESS, dose, 0);
        }
    }

    /** Milking: killing a venomous beast drops a vial of its venom. */
    private static void onKill(net.neoforged.neoforge.event.entity.living.LivingDeathEvent e) {
        if (e.getEntity() instanceof ServerPlayer dead) PerkAction.state(dead).remove(KEY);
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || !ExileSkills.has(p, MILKING)) return;
        LivingEntity prey = e.getEntity();
        if (!venomous(prey)) return;
        ItemStack venom = net.minecraft.world.item.alchemy.PotionContents.createItemStack(
                net.minecraft.world.item.Items.POTION, net.minecraft.world.item.alchemy.Potions.POISON);
        prey.spawnAtLocation(venom);
    }

    static boolean venomous(LivingEntity e) {
        if (e instanceof net.minecraft.world.entity.monster.Spider || e instanceof net.minecraft.world.entity.animal.Bee
                || e instanceof net.minecraft.world.entity.animal.Pufferfish) return true;
        String path = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath();
        return path.contains("spider") || path.contains("viper") || path.contains("snake") || path.contains("scorpion")
                || path.contains("venom") || path.contains("wasp") || path.contains("hornet") || path.contains("basilisk")
                || path.contains("cockatrice");
    }
}
