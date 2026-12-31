package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.character.RescuePolicy;
import com.cybersicilian.exile_core.combat.RangedGear;
import com.cybersicilian.exile_core.event.EntityTicks;
import com.cybersicilian.exile.rules.body.Sickness;
import com.cybersicilian.exile_core.adrenaline.Adrenaline;
import com.cybersicilian.exile_core.body.SicknessSources;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.spellcraft.Concentrating;
import com.cybersicilian.exile_core.spellcraft.SpellBody;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import com.cybersicilian.exile_core.stamina.Stamina;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.Bee;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.event.entity.EntityStruckByLightningEvent;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.joml.Vector3f;

/**
 * Alchemy's second wave of verbs (#718): each reads its custom effect through {@link AlchemyEffects#level}, so the
 * roster decides who has it, or registers with the system it bends (stamina, adrenaline, skill XP, sickness,
 * concentration). One verb per brew:
 * <ul>
 *   <li>draw: bows and crossbows draw twice as fast. second_wind: a kill refills stamina. adrenal: adrenaline fills
 *       twice as fast. bloodrage: the lower your health, the faster you swing. focus: hits don't break concentration.
 *       ashen: once, a killing blow sets you alight at one heart instead. starfire: your hits leave fire water can't
 *       put out. recoil: knockback you take is stored and let go into your next hit. bulwark: your shield can't be
 *       knocked down (axes, shatter oil; DESIGN-CALLS alchemy).</li>
 *   <li>scholars: skills train a quarter faster. clearbreath and earthing: no lung or Resonance sickness builds.
 *       bats: darkness and blindness can't take your sight. anchor: nothing teleports you. lichs: the undead don't
 *       turn on you unless you strike them. stormproof: lightning can't hurt you. lodestar: your bed and last death
 *       show as stars on the horizon. bloodhound: what you've hit leaves a trail. hive: bees follow and pollinate
 *       what you pass.</li>
 *   <li>magnet: items come to you from farther. hush: half the natural spawns near you don't happen. musk: hostile
 *       creatures near turn on you first. flow: Resonance comes back faster. anglers and chum: fishing power and bite speed ({@code skills/Fishing}, #86).</li>
 *   <li>binding_curse, thrown: struck creatures can't teleport ({@link #mark}: a creature's custom effects).</li>
 * </ul>
 */
public final class DraughtVerbs {
    static final String DRAW = "draw", SECOND_WIND = "second_wind", ADRENAL = "adrenal", BLOODRAGE = "bloodrage",
            FOCUS = "focus", ASHEN = "ashen", STARFIRE = "starfire", RECOIL = "recoil", BULWARK = "bulwark",
            SCHOLARS = "scholars_draught", CLEARBREATH = "clearbreath_draught", EARTHING = "earthing_draught",
            BATS = "bats_draught", ANCHOR = "anchor_draught", LICHS = "lichs_draught", STORMPROOF = "stormproof_draught",
            LODESTAR = "lodestar_draught", BLOODHOUND = "bloodhound_draught", HIVE = "hive_draught",
            BINDING = "binding_curse", MAGNET = "magnet_draught", HUSH = "hush_draught", MUSK = "musk_draught", FLOW = "flow";
    static final String FEVER_TONIC = "fever_tonic";
    public static final String ANGLERS = "anglers_draught", CHUM = "chum";
    /** Flow: Resonance back on the one bar each second, per grade. */
    static final float FLOW_PER_GRADE = 2f;
    /** Hush turns away this share of natural spawns near the drinker. */
    static final double HUSH_SHARE = 0.5, HUSH_RANGE = 32, MUSK_RANGE = 16, MAGNET_RANGE = 6, MAGNET_PER_GRADE = 2;
    /** Angler's draught: fishing power added; chum: lure levels added while it lasts. */
    public static final double ANGLERS_POWER = 15;
    public static final int CHUM_LURE = 2;
    static final double SCHOLAR_BOOST = 1.25;
    /** Bloodrage at the brink of death swings this much faster (add-multiplied-base on attack speed). */
    static final double BLOODRAGE_MAX = 1.0;
    static final int STARFIRE_TICKS = 100, ASHEN_FIRE_SECONDS = 8, TRAIL_TICKS = 20 * 60;
    static final double STAR_DISTANCE = 24, BEE_RANGE = 16, POLLINATE_CHANCE = 0.15;
    private static final ResourceLocation BLOODRAGE_ID = AlchemyEffects.modifierId("bloodrage_swing");
    private static final Vector3f BLOOD = new Vector3f(0.6f, 0.05f, 0.05f);

    /** Custom effects on creatures other than players (thrown brews): effect id to the game tick it ends. */
    private static final Map<LivingEntity, Map<String, Long>> MARKS = new WeakHashMap<>();
    /** Creatures burning with starfire, until the game tick. */
    private static final Map<LivingEntity, Long> STARFIRE_UNTIL = new WeakHashMap<>();
    /** Creatures a bloodhound drinker has hit: who hunts them, and until when. */
    private static final Map<LivingEntity, Map.Entry<UUID, Long>> HOUNDED = new WeakHashMap<>();
    /** Knockback a recoil drinker has stored. */
    private final Map<UUID, Float> stored = new HashMap<>();

    public DraughtVerbs() {
        EntityTicks.server(LivingEntity.class, DraughtVerbs::onEntityTick);
        Adrenaline.quickFill(p -> AlchemyEffects.level(p, ADRENAL) > 0);
        Concentrating.spellguard(p -> AlchemyEffects.level(p, FOCUS) > 0);
        ExileXp.boost(p -> AlchemyEffects.level(p, SCHOLARS) > 0 ? SCHOLAR_BOOST : 1);
        SicknessSources.ward(Sickness.INFECTION, p -> AlchemyEffects.level(p, FEVER_TONIC) > 0);
        SicknessSources.ward(Sickness.LUNG_SICKNESS, p -> AlchemyEffects.level(p, CLEARBREATH) > 0);
        // Thin air (#1608): the clearbreath draught counts as worn air, so it answers only sources cut by air supplies.
        SicknessSources.shielding(SicknessSources.AIR_SUPPLIES, p -> AlchemyEffects.level(p, CLEARBREATH) > 0);
        SicknessSources.ward(Sickness.RESONANCE_SICKNESS, p -> AlchemyEffects.level(p, EARTHING) > 0);
    }

    /** A thrown brew's custom effect on a creature that isn't a player. */
    static void mark(LivingEntity e, String id, int ticks) {
        MARKS.computeIfAbsent(e, k -> new HashMap<>()).put(id, e.level().getGameTime() + ticks);
    }

    static boolean marked(LivingEntity e, String id) {
        Map<String, Long> m = MARKS.get(e);
        return m != null && m.getOrDefault(id, 0L) > e.level().getGameTime();
    }

    private static boolean has(LivingEntity e, String id) {
        return e instanceof ServerPlayer p ? AlchemyEffects.level(p, id) > 0 : !MARKS.isEmpty() && marked(e, id);
    }

    // --- combat flasks ---------------------------------------------------------------------------------------

    @SubscribeEvent
    public void onDraw(LivingEntityUseItemEvent.Tick e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getDuration() <= 1) return;
        ItemStack s = e.getItem();
        if (!RangedGear.launcher(s)) return;
        if (AlchemyEffects.level(p, DRAW) > 0) e.setDuration(e.getDuration() - 1);
    }

    /** First, so no other death listener (drops, kill cams, meters) acts on a death the ashen flask takes back. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onDeath(LivingDeathEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && RescuePolicy.rescuable(e) && AlchemyEffects.level(p, ASHEN) > 0) {
            e.setCanceled(true);   // once: alight at one heart instead
            AlchemyEffects.data(p).end(ASHEN);
            p.setHealth(2f);
            p.igniteForSeconds(ASHEN_FIRE_SECONDS);
            return;
        }
        if (e.getSource().getEntity() instanceof ServerPlayer killer && AlchemyEffects.level(killer, SECOND_WIND) > 0) {
            Stamina.refill(killer);
        }
    }

    @SubscribeEvent
    public void onKnockBack(LivingKnockBackEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && AlchemyEffects.level(p, RECOIL) > 0) {
            stored.merge(p.getUUID(), e.getStrength(), Float::sum);
            e.setCanceled(true);
        }
    }

    /** A drinker's own melee or arrow hit: starfire, a stored recoil, the bloodhound's mark. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onHit(LivingDamageEvent.Post e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || e.getEntity() == p) return;
        LivingEntity foe = e.getEntity();
        long now = p.level().getGameTime();
        if (AlchemyEffects.level(p, STARFIRE) > 0 && !foe.fireImmune()) {
            STARFIRE_UNTIL.put(foe, now + STARFIRE_TICKS);
            foe.igniteForSeconds(STARFIRE_TICKS / 20f);
        }
        Float push = e.getSource().getDirectEntity() == p ? stored.remove(p.getUUID()) : null;
        if (push != null && push > 0) foe.knockback(push, p.getX() - foe.getX(), p.getZ() - foe.getZ());
        if (AlchemyEffects.level(p, BLOODHOUND) > 0) HOUNDED.put(foe, Map.entry(p.getUUID(), now + TRAIL_TICKS));
    }

    // --- body and senses -------------------------------------------------------------------------------------

    @SubscribeEvent
    public void onEffect(MobEffectEvent.Applicable e) {
        var fx = e.getEffectInstance().getEffect();
        if ((fx.is(MobEffects.DARKNESS) || fx.is(MobEffects.BLINDNESS)) && e.getEntity() instanceof ServerPlayer p
                && AlchemyEffects.level(p, BATS) > 0) e.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
    }

    /** Anchor holds a drinker in place; a binding curse holds a struck creature (Endermen, rift-walkers). */
    @SubscribeEvent
    public void onTeleport(EntityTeleportEvent e) {
        if (e instanceof EntityTeleportEvent.TeleportCommand || e instanceof EntityTeleportEvent.SpreadPlayersCommand) return;
        if (e.getEntity() instanceof LivingEntity l && (has(l, ANCHOR) || has(l, BINDING))) e.setCanceled(true);
    }

    @SubscribeEvent
    public void onTarget(LivingChangeTargetEvent e) {
        if (!(e.getNewAboutToBeSetTarget() instanceof ServerPlayer p) || !(e.getEntity() instanceof Mob m)) return;
        if (m.getType().is(EntityTypeTags.UNDEAD) && AlchemyEffects.level(p, LICHS) > 0 && m.getLastHurtByMob() != p) e.setCanceled(true);
    }

    @SubscribeEvent
    public void onLightning(EntityStruckByLightningEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && AlchemyEffects.level(p, STORMPROOF) > 0) e.setCanceled(true);
    }

    @SubscribeEvent
    public void onIncoming(LivingIncomingDamageEvent e) {
        if (e.getSource().is(DamageTypes.LIGHTNING_BOLT) && e.getEntity() instanceof ServerPlayer p
                && AlchemyEffects.level(p, STORMPROOF) > 0) e.setCanceled(true);
    }

    // --- ticking ---------------------------------------------------------------------------------------------

    @SubscribeEvent
    public void onPlayerTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        if (AlchemyEffects.level(p, BULWARK) > 0) unblockShields(p);
        if (p.tickCount % 4 == 0 && AlchemyEffects.level(p, MAGNET) > 0) magnet(p, AlchemyEffects.level(p, MAGNET));
        if (p.tickCount % 10 != 0) return;
        bloodrage(p);
        if (p.tickCount % 20 != 0) return;
        if (AlchemyEffects.level(p, BATS) > 0) {
            p.removeEffect(MobEffects.DARKNESS);
            p.removeEffect(MobEffects.BLINDNESS);
        }
        if (AlchemyEffects.level(p, LODESTAR) > 0) lodestar(p);
        if (AlchemyEffects.level(p, HIVE) > 0) hive(p);
        int flow = AlchemyEffects.level(p, FLOW);
        if (flow > 0 && Spellcraft.body() != SpellBody.NONE) Spellcraft.body().addMana(p, FLOW_PER_GRADE * flow);
        if (AlchemyEffects.level(p, MUSK) > 0) {
            for (Mob m : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(MUSK_RANGE),
                    m -> m instanceof Enemy && m.getTarget() != p && m.hasLineOfSight(p))) m.setTarget(p);
        }
    }

    @SubscribeEvent
    public void onSpawn(MobSpawnEvent.PositionCheck e) {
        if (e.getSpawnType() != MobSpawnType.NATURAL || !(e.getLevel() instanceof ServerLevel level)) return;
        Player near = level.getNearestPlayer(e.getX(), e.getY(), e.getZ(), HUSH_RANGE, false);
        if (near instanceof ServerPlayer p && AlchemyEffects.level(p, HUSH) > 0 && level.getRandom().nextDouble() < HUSH_SHARE) {
            e.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
        }
    }

    /** Loose items within reach drift to the drinker. */
    private static void magnet(ServerPlayer p, int grade) {
        double r = MAGNET_RANGE + MAGNET_PER_GRADE * grade;
        for (ItemEntity item : p.serverLevel().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(r), i -> !i.hasPickUpDelay())) {
            Vec3 pull = p.position().add(0, 0.5, 0).subtract(item.position());
            if (pull.lengthSqr() > 1) item.setDeltaMovement(pull.normalize().scale(0.35));
        }
    }

    /** Starfire relights in water; a hounded creature leaves blood its hunter sees. */
    private static void onEntityTick(LivingEntity l, ServerLevel level) {
        if (STARFIRE_UNTIL.isEmpty() && HOUNDED.isEmpty()) return;
        long now = level.getGameTime();
        Long fire = STARFIRE_UNTIL.get(l);
        if (fire != null) {
            if (fire <= now || !l.isAlive()) STARFIRE_UNTIL.remove(l);
            else if (!l.isOnFire()) l.setRemainingFireTicks((int) (fire - now));
        }
        Map.Entry<UUID, Long> hunt = l.tickCount % 10 == 0 ? HOUNDED.get(l) : null;
        if (hunt == null) return;
        ServerPlayer hunter = level.getServer().getPlayerList().getPlayer(hunt.getKey());
        if (hunt.getValue() <= now || !l.isAlive() || hunter == null || AlchemyEffects.level(hunter, BLOODHOUND) <= 0) HOUNDED.remove(l);
        else show(hunter, new DustParticleOptions(BLOOD, 1.5f), l.position().add(0, 0.1, 0), 2);
    }

    private static void unblockShields(ServerPlayer p) {
        for (ItemStack s : new ItemStack[] {p.getMainHandItem(), p.getOffhandItem()}) {
            if (s.canPerformAction(ItemAbilities.SHIELD_BLOCK) && p.getCooldowns().isOnCooldown(s.getItem())) {
                p.getCooldowns().removeCooldown(s.getItem());
            }
        }
    }

    private static void bloodrage(ServerPlayer p) {
        AttributeInstance speed = p.getAttribute(Attributes.ATTACK_SPEED);
        if (speed == null) return;
        if (AlchemyEffects.level(p, BLOODRAGE) <= 0) {
            speed.removeModifier(BLOODRAGE_ID);
            return;
        }
        double missing = 1 - p.getHealth() / p.getMaxHealth();
        speed.addOrUpdateTransientModifier(new AttributeModifier(BLOODRAGE_ID, BLOODRAGE_MAX * missing,
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
    }

    /** Stars on the horizon toward the bed and the last death, in this dimension. */
    private static void lodestar(ServerPlayer p) {
        BlockPos bed = com.cybersicilian.exile_core.house.Houses.bed(p, p.level().dimension());
        if (bed != null) star(p, Vec3.atCenterOf(bed));
        Optional<GlobalPos> death = p.getLastDeathLocation();
        death.filter(g -> g.dimension() == p.level().dimension()).ifPresent(g -> star(p, Vec3.atCenterOf(g.pos())));
    }

    private static void star(ServerPlayer p, Vec3 toward) {
        Vec3 eye = p.getEyePosition();
        Vec3 flat = new Vec3(toward.x - eye.x, 0, toward.z - eye.z);
        if (flat.lengthSqr() < 1) return;
        show(p, ParticleTypes.END_ROD, eye.add(flat.normalize().scale(STAR_DISTANCE)).add(0, 6, 0), 3);
    }

    /** Bees close in on the drinker; near one, a crop the drinker passes may grow. */
    private static void hive(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        boolean near = false;
        for (Bee bee : level.getEntitiesOfClass(Bee.class, p.getBoundingBox().inflate(BEE_RANGE), b -> !b.isAngry())) {
            if (bee.distanceTo(p) > 4) bee.getNavigation().moveTo(p, 1.0);
            else near = true;
        }
        if (!near || p.getRandom().nextDouble() > POLLINATE_CHANCE) return;
        BlockPos at = p.blockPosition().offset(p.getRandom().nextInt(5) - 2, p.getRandom().nextInt(3) - 1, p.getRandom().nextInt(5) - 2);
        BlockState state = level.getBlockState(at);
        if (state.is(BlockTags.BEE_GROWABLES) && state.getBlock() instanceof BonemealableBlock b && b.isValidBonemealTarget(level, at, state)) {
            b.performBonemeal(level, p.getRandom(), at, state);
            level.levelEvent(2005, at, 0);   // the bone-meal sparkle
        }
    }

    /** Particles only {@code p} sees. */
    private static void show(ServerPlayer p, ParticleOptions what, Vec3 at, int n) {
        p.serverLevel().sendParticles(p, what, true, at.x, at.y, at.z, n, 0.1, 0.1, 0.1, 0);
    }
}
