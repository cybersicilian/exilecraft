package com.cybersicilian.exile_core.forms;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.character.CharacterVerbs;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.sky.LocalSky;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player.BedSleepingProblem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.CanContinueSleepingEvent;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.SleepFinishedTimeEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The Vampire skill's level unlocks (#1108); its nodes are {@code skills/VampirePerks}.
 * <ul>
 *   <li>20 <b>Dark Sight</b>: wherever the sun does not reach you, you see as by day (the same ambient night vision
 *       as a species' darksight, {@link CharacterVerbs#darkEyes}).</li>
 *   <li>45 <b>Coffin Rest</b>: by day, a bed no daylight reaches takes you; you sleep the day through and rise at
 *       dusk. If everyone asleep is resting so, the clock runs on to that dusk and not to morning.</li>
 *   <li>70 <b>Bat Form</b>: at night, jump while crouched and you break into bats: for three seconds you are unseen
 *       and fly where you look, then come back together and drift down. Once every thirty seconds.</li>
 *   <li>99 <b>Daywalker</b>: bare-headed under the open sun you are weakened, not burnt ({@link Vampire#shrouded});
 *       covered, the sun does nothing to you, as before.</li>
 * </ul>
 * The unlocks hold whether the form is native or kept by Vampirism (#3056): none of them touches its sun or blood.
 */
public final class VampireUnlocks {
    public static final int DARK_SIGHT = 20, COFFIN_REST = 45, BAT_FORM = 70, DAYWALKER = 99;
    /** The bat flight: its length, the gap between flights, its speed in blocks a tick, and the bats that show it. */
    static final int FLIGHT_TICKS = 60;
    static final long FLIGHT_GAP = 600;
    static final double FLIGHT_SPEED = 0.7;
    static final int BATS = 5, DRIFT_TICKS = 100;
    /** The world tick each flying vampire's flight ends at. */
    private static final Map<UUID, Long> FLYING = new ConcurrentHashMap<>();
    /** The bats each flight let out, gone when it ends. */
    private static final Map<UUID, List<Bat>> SWARMS = new ConcurrentHashMap<>();
    /** Vampires asleep by day in a dark bed. */
    private static final Set<UUID> RESTING = ConcurrentHashMap.newKeySet();

    private VampireUnlocks() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(VampireUnlocks::onTick);
        NeoForge.EVENT_BUS.addListener(VampireUnlocks::onJump);
        NeoForge.EVENT_BUS.addListener(VampireUnlocks::onHurt);
        // after the storm sleep has had its say (it reads the same refusal)
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, VampireUnlocks::onTrySleep);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, VampireUnlocks::onContinueSleeping);
        // after the local sky has set everyone's morning
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, VampireUnlocks::onSleepFinished);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            UUID id = e.getEntity().getUUID();
            RESTING.remove(id);
            FLYING.remove(id);
            scatter(id);
        });
        CharacterVerbs.darkEyes(VampireUnlocks::darkSight);
    }

    /** The player's Vampire level (0 before the skill is known). */
    public static int level(ServerPlayer p) { return Skill.byId(Vampire.FORM).map(s -> ExileSkills.level(p, s)).orElse(0); }

    static boolean vampire(ServerPlayer p, int level) {
        return !(p instanceof FakePlayer) && Forms.has(p, Vampire.FORM) && level(p) >= level;
    }

    // ---- Dark Sight -------------------------------------------------------------------------------------------------

    /** Dark Sight: a vampire of 20 sees in the dark wherever open daytime sky does not reach its eyes. */
    public static boolean darkSight(ServerPlayer p) { return vampire(p, DARK_SIGHT) && !Vampire.underSun(p); }

    // ---- Daywalker --------------------------------------------------------------------------------------------------

    /** Daywalker: at 99 the sun only weakens. */
    public static boolean daywalker(ServerPlayer p) { return vampire(p, DAYWALKER); }

    // ---- Coffin Rest ------------------------------------------------------------------------------------------------

    /** Whether a bed is a coffin's: it is day over it and no daylight reaches it. */
    static boolean darkBedByDay(Level level, BlockPos bed) {
        return !level.dimensionType().hasFixedTime() && LocalSky.dayAt(level, bed) && level.getBrightness(LightLayer.SKY, bed) == 0;
    }

    /** Whether Coffin Rest lets this player into this bed now. */
    static boolean mayRest(ServerPlayer p, BlockPos bed) { return vampire(p, COFFIN_REST) && darkBedByDay(p.level(), bed); }

    private static void onTrySleep(CanPlayerSleepEvent e) {
        if (e.getProblem() != BedSleepingProblem.NOT_POSSIBLE_NOW || !mayRest(e.getEntity(), e.getPos())) return;
        boolean unsafe = monstersNear(e.getEntity(), e.getPos());
        e.setProblem(unsafe ? BedSleepingProblem.NOT_SAFE : null);
        if (!unsafe) RESTING.add(e.getEntity().getUUID());
    }

    private static void onContinueSleeping(CanContinueSleepingEvent e) {
        if (e.getProblem() != BedSleepingProblem.NOT_POSSIBLE_NOW || e.mayContinueSleeping()) return;
        if (!(e.getEntity() instanceof ServerPlayer p) || !RESTING.contains(p.getUUID())) return;
        if (p.getSleepingPos().map(bed -> darkBedByDay(p.level(), bed)).orElse(false)) e.setContinueSleeping(true);
    }

    /**
     * When the sleepers who end the day are resting vampires, the clock runs on to their dusk, not to morning: to the
     * latest dusk among them. A sleeper who is not resting (asleep through a daytime storm) keeps the morning.
     */
    private static void onSleepFinished(SleepFinishedTimeEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        long wait = -1;
        for (ServerPlayer p : level.players()) {
            if (!p.isSleeping()) continue;
            if (!RESTING.contains(p.getUUID())) return;
            wait = Math.max(wait, LocalSky.ticksToDuskAt(level, p.getSleepingPos().orElse(p.blockPosition())));
        }
        if (wait > 0) e.setTimeAddition(level.getDayTime() + wait);
    }

    /** A resting vampire rises once it is no longer day over its bed; one who has left the bed is no longer resting. */
    private static void rest(ServerPlayer p) {
        if (!p.isSleeping()) {
            RESTING.remove(p.getUUID());
            return;
        }
        BlockPos bed = p.getSleepingPos().orElse(p.blockPosition());
        if (LocalSky.dayAt(p.level(), bed)) return;
        RESTING.remove(p.getUUID());
        p.stopSleepInBed(true, true);
    }

    /** Vanilla's own check: a monster within 8 blocks across and 5 up or down of the bed keeps a survival player up. */
    private static boolean monstersNear(ServerPlayer player, BlockPos bed) {
        if (player.isCreative()) return false;
        Vec3 v = Vec3.atBottomCenterOf(bed);
        AABB box = new AABB(v.x - 8, v.y - 5, v.z - 8, v.x + 8, v.y + 5, v.z + 8);
        return !player.level().getEntitiesOfClass(Monster.class, box, m -> m.isPreventingPlayerRest(player)).isEmpty();
    }

    // ---- Bat Form ---------------------------------------------------------------------------------------------------

    private static void onJump(LivingEvent.LivingJumpEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && p.isShiftKeyDown() && !p.isSpectator()) takeWing(p);
    }

    /** Whether Bat Form would answer a crouched jump now: a vampire of 70, under the night, not already flying. */
    static boolean mayFly(ServerPlayer p) {
        return vampire(p, BAT_FORM) && LocalSky.isNightAt(p.level(), p.blockPosition()) && !flying(p);
    }

    /** Whether this player is in bat form now. */
    public static boolean flying(ServerPlayer p) {
        Long until = FLYING.get(p.getUUID());
        return until != null && p.level().getGameTime() < until;
    }

    /** Bat Form: breaks the vampire into bats for {@link #FLIGHT_TICKS}; false when it may not, or flew too lately. */
    static boolean takeWing(ServerPlayer p) {
        if (!mayFly(p) || !NicheActs.rationed(p, "vampire_bat_form", FLIGHT_GAP)) return false;
        ServerLevel level = p.serverLevel();
        FLYING.put(p.getUUID(), level.getGameTime() + FLIGHT_TICKS);
        p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, FLIGHT_TICKS, 0, true, false, false));
        List<Bat> swarm = new ArrayList<>();
        for (int i = 0; i < BATS; i++) {
            Bat bat = EntityType.BAT.spawn(level, p.blockPosition().above(), MobSpawnType.MOB_SUMMONED);
            if (bat == null) break;
            bat.setResting(false);
            bat.setInvulnerable(true);
            swarm.add(bat);
        }
        SWARMS.put(p.getUUID(), swarm);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, p.getX(), p.getY(0.5), p.getZ(), 24, 0.3, 0.6, 0.3, 0.02);
        level.playSound(null, p.blockPosition(), SoundEvents.BAT_TAKEOFF, SoundSource.PLAYERS, 1.5F, 0.8F);
        return true;
    }

    /** One tick of the flight: the vampire goes where it looks and its bats keep with it; at the end it comes together. */
    private static void fly(ServerPlayer p) {
        if (!flying(p) || !Forms.has(p, Vampire.FORM) || !p.isAlive()) {
            land(p);
            return;
        }
        Vec3 way = p.getLookAngle().scale(FLIGHT_SPEED);
        p.setDeltaMovement(way);
        p.hurtMarked = true;   // sends the motion to the flier's own client
        p.resetFallDistance();
        List<Bat> swarm = SWARMS.getOrDefault(p.getUUID(), List.of());
        for (int i = 0; i < swarm.size(); i++) {
            Bat bat = swarm.get(i);
            if (!bat.isAlive()) continue;
            double turn = (p.tickCount * 0.35) + i * (Math.PI * 2 / BATS);
            bat.setPos(p.getX() + Math.cos(turn) * 0.8, p.getY(0.5) + Math.sin(turn * 1.7) * 0.4, p.getZ() + Math.sin(turn) * 0.8);
            bat.setDeltaMovement(way);
        }
    }

    /** The flight's end: the bats are gone, the vampire is seen again and drifts down from wherever it is. */
    static void land(ServerPlayer p) {
        if (FLYING.remove(p.getUUID()) == null) return;
        scatter(p.getUUID());
        MobEffectInstance unseen = p.getEffect(MobEffects.INVISIBILITY);
        if (unseen != null && unseen.isAmbient()) p.removeEffect(MobEffects.INVISIBILITY);   // a drunk potion is kept
        p.resetFallDistance();
        p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, DRIFT_TICKS, 0, true, false, false));
        p.serverLevel().sendParticles(ParticleTypes.LARGE_SMOKE, p.getX(), p.getY(0.5), p.getZ(), 24, 0.3, 0.6, 0.3, 0.02);
        p.level().playSound(null, p.blockPosition(), SoundEvents.BAT_HURT, SoundSource.PLAYERS, 1F, 0.7F);
    }

    private static void scatter(UUID id) {
        List<Bat> swarm = SWARMS.remove(id);
        if (swarm != null) swarm.forEach(Bat::discard);
    }

    /** A blow that lands on a vampire in bat form ends the flight: the bats come together where it was struck. */
    private static void onHurt(LivingIncomingDamageEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && FLYING.containsKey(p.getUUID()) && e.getAmount() > 0) land(p);
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer) return;
        if (FLYING.containsKey(p.getUUID())) fly(p);
        if (p.tickCount % 20 == 0 && RESTING.contains(p.getUUID())) rest(p);
    }
}
