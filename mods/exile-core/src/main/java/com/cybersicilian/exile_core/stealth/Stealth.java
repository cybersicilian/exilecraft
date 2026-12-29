package com.cybersicilian.exile_core.stealth;

import com.cybersicilian.exile.rules.stealth.Notice;
import com.cybersicilian.exile.rules.stealth.StealthEye;
import com.cybersicilian.exile.rules.stealth.StealthMeter;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.cue.Talker;
import com.cybersicilian.exile_core.motion.Wariness;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.Npc;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Stealth (#1429, docs/realms.md § R10): installs the real {@link com.cybersicilian.exile_core.api.Sight} and keeps the
 * Rogue's Stealth meter ({@link StealthMeter}, Throwing's Rogue branch). Once a second each player is looked at by the
 * watchers around (hostiles, townsfolk, any mob that talks): the meter fills or drains for those with
 * {@code throwing.stealth}, and a player hiding (crouched, or with the perk) hears their own heart jump the moment
 * someone plainly sees them. The meter shows only as the shadows deepening round the edge of the screen
 * ({@code client/StealthClient}); there is no gauge.
 *
 * <p>While a player crouches, twice a second the watchers round them are also read for the stealth eye
 * ({@link StealthEye}): shut while hidden, half open at caution, wide when detected, drawn over the crosshair. The
 * Sneaking skill's {@code sneaking.sight_range_hostiles} bonus dims every watcher's notice of a crouched player
 * (through {@link ExileServices#dampSight}), so the eye, pickpocketing, crime and hostiles all feel the skill.
 *
 * <p>Stealth Strike and Vanish ({@link StealthStrike}, #1446, #2421) call {@link #spend} and {@link #vanish}. The meter
 * lives in memory and starts empty after a relog.
 */
public final class Stealth {
    private Stealth() {}

    public static final String PERK = "throwing.stealth", STRIKE = "throwing.stealth_strike", VANISH = "throwing.vanish";
    /** Blocks round a player in which watchers are asked. */
    public static final double WATCH_RADIUS = 24;
    private static final int SECOND = 20, EYE_EVERY = 10;
    /** The Sneaking skill's bonus: up to this much less notice of a crouched player, from any watcher. */
    public static final String SNEAK_BONUS = "sneaking.sight_range_hostiles";

    static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, ExileCore.MODID);
    /** The hider's own heart jumping when someone sees them; only they hear it. */
    public static final Supplier<SoundEvent> NOTICED = SOUNDS.register("stealth.noticed",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "stealth.noticed")));

    /** One player's stealth now: the meter, whether they were plainly seen last second, their pace, and timers. */
    private static final class State {
        double meter;
        boolean seen;
        Vec3 last;
        double speed;
        long hurtAt = Long.MIN_VALUE / 2;
        long vanishedUntil;
        float sent = -1, sentEye = -1;
        double eye;
    }

    private static final Map<UUID, State> STATES = new ConcurrentHashMap<>();

    public static void init(IEventBus modBus) {
        ExileServices.installSight(new WorldSight());
        ExileServices.dampSight(Stealth::sneakDamp);
        SOUNDS.register(modBus);
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("2").playToClient(StealthSync.TYPE,
                StealthSync.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    StealthSync.client = msg.meter();
                    StealthSync.clientEye = msg.eye();
                })));
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer sp) tick(sp);
        });
        NeoForge.EVENT_BUS.addListener((LivingDamageEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer sp) state(sp).hurtAt = sp.level().getGameTime();
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> STATES.remove(e.getEntity().getUUID()));
        StealthStrike.init();
    }

    /** Whether {@code e} watches for hiders: hostiles, villagers and townsfolk (anything that talks). */
    public static boolean watcher(LivingEntity e) {
        return e instanceof Enemy || e instanceof Npc || e instanceof Talker;
    }

    /** The most any watcher round {@code p} notices them now, 0..1. */
    public static double noticed(ServerPlayer p) {
        double most = 0;
        var box = p.getBoundingBox().inflate(WATCH_RADIUS);
        for (Mob m : p.serverLevel().getEntitiesOfClass(Mob.class, box, m -> m.isAlive() && watcher(m))) {
            most = Math.max(most, ExileServices.sight().noticed(m, p));
            if (most >= 1) break;
        }
        return most;
    }

    private static void tick(ServerPlayer p) {
        State s = state(p);
        Vec3 now = p.position();
        if (s.last != null) s.speed = s.speed * 0.6 + 0.4 * Math.hypot(now.x - s.last.x, now.z - s.last.z);
        s.last = now;
        if (p.tickCount % EYE_EVERY != 0 || p.isSpectator()) return;
        boolean second = p.tickCount % SECOND == 0;
        boolean perk = ExileSkills.has(p, PERK), hiding = hiding(p);
        if (!perk && !hiding && s.meter == 0) {
            s.seen = false;
            s.eye = 0;
            sync(p, s);
            return;
        }
        if (!second && !hiding) return; // between seconds only the eye is read, and only while crouched
        double[] look = look(p);
        double noticed = look[0];
        s.eye = hiding ? look[1] : 0;
        if (second) {
            boolean seen = noticed >= Notice.SEEN;
            if (seen && !s.seen && (perk || hiding)) p.playNotifySound(NOTICED.get(), SoundSource.PLAYERS, 0.7f, 1f);
            s.seen = seen;
            int sinceHit = (int) Math.min(Integer.MAX_VALUE, (p.level().getGameTime() - s.hurtAt) / SECOND);
            s.meter = perk ? StealthMeter.step(s.meter, noticed, sinceHit) : 0;
        }
        sync(p, s);
    }

    /** Crouched (or at least holding sneak, as in a pocket view): the stance the eye shows for. */
    private static boolean hiding(ServerPlayer p) { return p.isCrouching() || p.isShiftKeyDown(); }

    /**
     * {most any watcher notices {@code p}, the stealth eye's level}: one pass over the watchers round them. The eye
     * also counts a hostile's alertness and one already hunting them ({@link StealthEye#watcher}).
     */
    static double[] look(ServerPlayer p) {
        double most = 0, eye = 0;
        var box = p.getBoundingBox().inflate(WATCH_RADIUS);
        for (Mob m : p.serverLevel().getEntitiesOfClass(Mob.class, box, m -> m.isAlive() && watcher(m))) {
            double n = ExileServices.sight().noticed(m, p);
            most = Math.max(most, n);
            boolean hunting = m.getTarget() == p;
            eye = Math.max(eye, StealthEye.watcher(n, m instanceof Enemy ? Wariness.alertness(m, p) : 0, hunting));
            if (eye >= 1) break;
        }
        return new double[] {most, eye};
    }

    /** The Sneaking skill: watchers notice a crouched player less, up to its bonus at 99. 1 for anyone else. */
    static double sneakDamp(LivingEntity observer, LivingEntity target) {
        if (!(target instanceof ServerPlayer p) || !p.isCrouching()) return 1;
        return 1 - Math.max(0, Math.min(1, ExileSkills.bonus(p, SNEAK_BONUS)));
    }

    private static void sync(ServerPlayer p, State s) {
        float m = (float) Math.round(s.meter * 20) / 20f, eye = (float) Math.round(s.eye * 20) / 20f;
        if ((m != s.sent || eye != s.sentEye) && ToClient.send(p, new StealthSync(m, eye))) {
            s.sent = m;
            s.sentEye = eye;
        }
    }

    private static State state(LivingEntity e) { return STATES.computeIfAbsent(e.getUUID(), k -> new State()); }

    /** The target's pace in blocks per tick: tracked for players (their motion comes from the client), motion for mobs. */
    static double speed(LivingEntity e) {
        State s = e instanceof ServerPlayer ? STATES.get(e.getUUID()) : null;
        if (s != null) return s.speed;
        Vec3 v = e.getDeltaMovement();
        return Math.hypot(v.x, v.z);
    }

    /** Whether {@code e} sneaks quieter (the Rogue's Stealth perk). */
    static boolean quiet(LivingEntity e) { return e instanceof ServerPlayer sp && (ExileSkills.has(sp, PERK) || com.cybersicilian.exile_core.skills.FieldSociety.quiet(sp)); }

    /** Whether a Vanish hides {@code e} from everyone right now. */
    public static boolean vanished(LivingEntity e) {
        State s = e instanceof ServerPlayer ? STATES.get(e.getUUID()) : null;
        return s != null && s.vanishedUntil > e.level().getGameTime();
    }

    /** {@code p}'s Stealth, 0..1 (0 without the perk). */
    public static double meter(ServerPlayer p) {
        State s = STATES.get(p.getUUID());
        return s == null ? 0 : s.meter;
    }

    public static boolean full(ServerPlayer p) { return StealthMeter.full(meter(p)); }

    /** Stealth Strike: spends a full meter and says so; false (nothing spent) without the perk or a full meter. */
    public static boolean spend(ServerPlayer p) {
        if (!ExileSkills.has(p, STRIKE) || !full(p)) return false;
        State s = state(p);
        s.meter = 0;
        sync(p, s);
        return true;
    }

    /** Vanish, on a stealth-strike kill: refills Stealth and hides {@code p} for a moment. Nothing without the perk. */
    public static boolean vanish(ServerPlayer p) {
        if (!ExileSkills.has(p, VANISH)) return false;
        State s = state(p);
        s.meter = 1;
        s.vanishedUntil = p.level().getGameTime() + StealthMeter.VANISH_TICKS;
        sync(p, s);
        return true;
    }

    /** Sets the meter directly (GameTests and commands). */
    public static void setMeter(ServerPlayer p, double meter) { state(p).meter = Math.max(0, Math.min(1, meter)); }
}
