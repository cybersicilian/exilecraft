package com.cybersicilian.exile_core.body;

import com.cybersicilian.exile.rules.body.Sickness;
import com.cybersicilian.exile.rules.body.Sicknesses;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Resonance sickness's hallucinations (#2421, Ian's call: for everyone). The sicker a player is, the more often they
 * hear and see what isn't there, and only they do: every sound and figure is a packet sent to that player alone, so no
 * one beside them hears or sees a thing, and no client code is needed.
 * <ul>
 *   <li><b>Sounds</b>: footsteps closing in from behind (on whatever the player stands on), a mob's call, a door
 *       opening, a whisper at the ear.</li>
 *   <li><b>Figures</b>: once the sickness has set in, a still shape stands at the edge of sight, facing the player. It
 *       is a fake entity only that client knows of (a negative id no real entity has); it goes in a wisp of smoke when
 *       looked at directly, walked up to, or after a few seconds.</li>
 * </ul>
 * Faint signs (whispers, far calls) start once exposure passes half, before the sickness sets in. It is rate-limited:
 * one vision every {@link #GAP} ticks at most, {@link #MAX_FIGURES} figures at once. Warding's Soothe ({@link #calm})
 * stops them for a while. Never chat or actionbar text (docs/feedback.md).
 */
public final class ResonanceVisions {
    static final Sickness RESONANCE = Sickness.RESONANCE_SICKNESS;
    /** Exposure past which faint signs begin, and the severity a set-in sickness starts from. */
    static final double EARLY = 0.5, SET_IN = 0.4;
    /** Chances a second, at full severity, of a sound and of a figure. */
    static final double SOUND_CHANCE = 0.09, FIGURE_CHANCE = 0.035;
    static final int GAP = 60, MAX_FIGURES = 2, WATCH_EVERY = 2;
    /** A figure stands this long (ticks, before severity stretches it), this far off (blocks). */
    static final int FIGURE_TICKS = 50, FIGURE_TICKS_MORE = 50;
    static final double NEAR = 7, FAR = 15, TOO_CLOSE = 4, GAZE = 0.96;
    /** Fake ids count down from here, far below anything the server hands out. */
    private static final int ID_BASE = -0x40000000;
    private static final AtomicInteger NEXT = new AtomicInteger();

    /** Figures that may stand there: still, facing you. */
    private static final List<EntityType<?>> SHAPES = List.of(EntityType.ENDERMAN, EntityType.ZOMBIE, EntityType.SKELETON,
            EntityType.HUSK, EntityType.WITCH);
    private static final List<SoundEvent> CALLS = List.of(SoundEvents.ZOMBIE_AMBIENT, SoundEvents.SKELETON_AMBIENT,
            SoundEvents.SPIDER_AMBIENT, SoundEvents.ENDERMAN_AMBIENT, SoundEvents.WITCH_CELEBRATE);

    private record Figure(int id, ResourceKey<Level> level, Vec3 at, long until) {}

    /** Footsteps walking up from behind, one every few ticks. */
    private static final class Steps {
        Vec3 from;
        int left;
        long next;
        SoundEvent sound;
    }

    /** One sick mind: when it is calm until, when the next vision may come, and what stands or walks there now. */
    private static final class Mind {
        long calmUntil, nextVision;
        final List<Figure> figures = new ArrayList<>();
        Steps steps;

        boolean idle(long now) { return figures.isEmpty() && steps == null && now >= calmUntil; }
    }

    private static final Map<UUID, Mind> MINDS = new ConcurrentHashMap<>();

    private ResonanceVisions() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(ResonanceVisions::onTick);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> MINDS.remove(e.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> {
            Mind m = MINDS.get(e.getEntity().getUUID());
            if (m != null) m.figures.clear();   // the client dropped the old level and every figure in it
        });
    }

    /**
     * How sick with Resonance the player is, 0 to 1: up to 0.3 while exposure builds past half, then from 0.4 to 1 once
     * it has set in, highest when fresh, easing as it wears off.
     */
    public static double severity(ServerPlayer p) {
        Sicknesses s = ExileBody.data(p).sicknesses();
        if (s.active(RESONANCE)) {
            double share = s.remaining(RESONANCE) / Math.max(1, ExileBody.cfg().sicknessSeconds());
            return SET_IN + (1 - SET_IN) * Mth.clamp(share, 0, 1);
        }
        double e = s.exposure(RESONANCE);
        return e > EARLY ? (e - EARLY) * 0.6 : 0;
    }

    /** Stops the player's visions for {@code ticks}: every figure goes and the footsteps stop (Warding's Soothe). */
    public static void calm(ServerPlayer p, int ticks) {
        long now = p.level().getGameTime();
        Mind m = MINDS.computeIfAbsent(p.getUUID(), k -> new Mind());
        m.calmUntil = Math.max(m.calmUntil, now + ticks);
        m.steps = null;
        for (Figure f : m.figures) vanish(p, f, false);
        m.figures.clear();
    }

    /** Whether the player's visions are calmed now. */
    public static boolean calmed(ServerPlayer p) {
        Mind m = MINDS.get(p.getUUID());
        return m != null && p.level().getGameTime() < m.calmUntil;
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.connection == null) return;
        long now = p.level().getGameTime();
        Mind m = MINDS.get(p.getUUID());
        if (m != null && p.tickCount % WATCH_EVERY == 0) watch(p, m, now);
        if (p.tickCount % 20 != 7) return;
        double s = p.isAlive() && !p.isSpectator() ? severity(p) : 0;
        if (s <= 0) {
            if (m != null && m.idle(now)) MINDS.remove(p.getUUID());
            return;
        }
        if (m == null) MINDS.put(p.getUUID(), m = new Mind());
        if (now < m.calmUntil || now < m.nextVision) return;
        RandomSource r = p.getRandom();
        boolean seen = s >= SET_IN && m.figures.size() < MAX_FIGURES && r.nextDouble() < FIGURE_CHANCE * s && figure(p, m, s, now);
        if (seen || (r.nextDouble() < SOUND_CHANCE * s && sound(p, m, s, now))) m.nextVision = now + GAP;
    }

    /** Walks the footsteps closer, and lets figures go when looked at, walked up to, or out of time. */
    private static void watch(ServerPlayer p, Mind m, long now) {
        Steps st = m.steps;
        if (st != null && now >= st.next) {
            Vec3 toward = p.position().subtract(st.from).multiply(1, 0, 1);
            st.from = st.from.add(toward.normalize().scale(Math.min(0.9, toward.length() * 0.3)));
            play(p, BuiltInRegistries.SOUND_EVENT.wrapAsHolder(st.sound), SoundSource.HOSTILE, st.from, 0.5f, 0.9f);
            st.left--;
            st.next = now + 7 + p.getRandom().nextInt(3);
            if (st.left <= 0) m.steps = null;
        }
        if (m.figures.isEmpty()) return;
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        for (Iterator<Figure> it = m.figures.iterator(); it.hasNext(); ) {
            Figure f = it.next();
            if (f.level() != p.level().dimension()) {
                it.remove();
                continue;
            }
            Vec3 to = f.at().add(0, 1.4, 0).subtract(eye);
            boolean gazed = to.lengthSqr() > 1e-4 && to.normalize().dot(look) > GAZE;
            if (now < f.until() && !gazed && f.at().distanceTo(p.position()) > TOO_CLOSE) continue;
            vanish(p, f, gazed);
            it.remove();
        }
    }

    /** A sound only this player hears: steps behind, a mob's call, a door, a whisper at the ear. */
    private static boolean sound(ServerPlayer p, Mind m, double s, long now) {
        RandomSource r = p.getRandom();
        Vec3 back = Vec3.directionFromRotation(0, p.getYRot()).scale(-1);
        int pick = s < SET_IN ? 3 + r.nextInt(2) : r.nextInt(5);   // faint signs: whispers and far calls only
        switch (pick) {
            case 0 -> {
                if (m.steps != null) return false;
                Steps st = new Steps();
                st.from = p.position().add(back.scale(6 + r.nextInt(3)));
                st.left = 3 + r.nextInt(3);
                st.next = now;
                BlockPos under = p.blockPosition().below();
                st.sound = p.level().getBlockState(under).getSoundType().getStepSound();
                m.steps = st;
            }
            case 1 -> play(p, BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.WOODEN_DOOR_OPEN), SoundSource.BLOCKS,
                    around(p, r, 6, 12), 0.8f, 0.8f + r.nextFloat() * 0.2f);
            case 2 -> play(p, BuiltInRegistries.SOUND_EVENT.wrapAsHolder(s > 0.8 && r.nextInt(4) == 0 ? SoundEvents.CREEPER_PRIMED
                    : CALLS.get(r.nextInt(CALLS.size()))), SoundSource.HOSTILE, around(p, r, 4, 9), 0.9f, 0.9f + r.nextFloat() * 0.2f);
            case 3 -> play(p, r.nextBoolean() ? SoundEvents.SOUL_ESCAPE : BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.ENDERMAN_AMBIENT),
                    SoundSource.AMBIENT, p.getEyePosition().add(back.scale(1.2)), 0.35f, 0.5f);   // a whisper at the ear
            default -> play(p, SoundEvents.AMBIENT_CAVE, SoundSource.AMBIENT, around(p, r, 8, 14), 0.6f, 0.8f + r.nextFloat() * 0.2f);
        }
        return true;
    }

    /** A figure at the edge of sight, standing on ground, facing the player; false if no place was found. */
    private static boolean figure(ServerPlayer p, Mind m, double s, long now) {
        ServerLevel level = p.serverLevel();
        RandomSource r = p.getRandom();
        for (int tries = 0; tries < 6; tries++) {
            float side = (r.nextBoolean() ? 1 : -1) * (70 + r.nextInt(80));   // off to one side or behind, never ahead
            Vec3 dir = Vec3.directionFromRotation(0, p.getYRot() + side);
            Vec3 flat = p.position().add(dir.scale(NEAR + r.nextDouble() * (FAR - NEAR)));
            BlockPos at = ground(level, BlockPos.containing(flat.x, p.getY() + 3, flat.z), 8);
            if (at == null) continue;
            Vec3 foot = Vec3.atBottomCenterOf(at);
            float yaw = (float) (Mth.atan2(p.getZ() - foot.z, p.getX() - foot.x) * Mth.RAD_TO_DEG) - 90f;
            int id = ID_BASE - (NEXT.getAndIncrement() & 0x0FFFFFFF);
            EntityType<?> shape = SHAPES.get(r.nextInt(SHAPES.size()));
            p.connection.send(new ClientboundAddEntityPacket(id, UUID.randomUUID(), foot.x, foot.y, foot.z, 0f, yaw, shape, 0, Vec3.ZERO, yaw));
            m.figures.add(new Figure(id, level.dimension(), foot, now + FIGURE_TICKS + (long) (FIGURE_TICKS_MORE * s)));
            return true;
        }
        return false;
    }

    /** The first standing place at or below {@code from}, at most {@code down} blocks down: sturdy floor, room for two. */
    private static BlockPos ground(ServerLevel level, BlockPos from, int down) {
        if (!level.isLoaded(from)) return null;
        BlockPos.MutableBlockPos at = from.mutable();
        for (int i = 0; i < down; i++, at.move(Direction.DOWN)) {
            BlockPos below = at.below();
            if (level.getBlockState(below).isFaceSturdy(level, below, Direction.UP) && open(level, at) && open(level, at.above())) {
                return at.immutable();
            }
        }
        return null;
    }

    private static boolean open(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() && level.getFluidState(pos).isEmpty();
    }

    /** A point {@code near} to {@code far} blocks off in any direction, about head height. */
    private static Vec3 around(ServerPlayer p, RandomSource r, double near, double far) {
        Vec3 dir = Vec3.directionFromRotation(0, r.nextFloat() * 360f);
        return p.position().add(dir.scale(near + r.nextDouble() * (far - near))).add(0, 1, 0);
    }

    private static void play(ServerPlayer p, Holder<SoundEvent> sound, SoundSource source, Vec3 at, float volume, float pitch) {
        p.connection.send(new ClientboundSoundPacket(sound, source, at.x, at.y, at.z, volume, pitch, p.getRandom().nextLong()));
    }

    /** Takes a figure away from the one client that sees it; one looked at goes in a wisp of smoke only they see. */
    private static void vanish(ServerPlayer p, Figure f, boolean puff) {
        if (p.connection == null) return;
        p.connection.send(new ClientboundRemoveEntitiesPacket(f.id()));
        if (puff && f.level() == p.level().dimension()) {
            p.serverLevel().sendParticles(p, ParticleTypes.SMOKE, false, f.at().x, f.at().y + 1, f.at().z, 10, 0.25, 0.7, 0.25, 0.01);
        }
    }
}
