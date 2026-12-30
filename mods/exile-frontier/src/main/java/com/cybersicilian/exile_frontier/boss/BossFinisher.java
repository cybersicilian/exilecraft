package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_core.trial.FightLog;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.parts.PartedBoss;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;

/**
 * A boss's finisher ({@code docs/bosses/finishers.md}): a seize-and-kill it may use only on a spent player, with one
 * tell on every rung and the boss's own verb as a way out. {@link FrontierBoss} runs one per boss and looks its
 * {@link Spec} up in {@link BossFinishers}; a boss with none never finishes.
 * <ol>
 *   <li><b>Mark</b> ({@link Rung#tell}): a spent player (at or under {@link #SPENT} of max health, {@link #SPENT_DISSONANT}
 *   in Dissonant) inside its grip ring, in sight, not in the director's grace. A crimson ring fills on the ground and the
 *   marked player alone hears their heartbeat quicken. Ways out: leave the ring, heal over the line, hit the boss for
 *   {@link #FLINCH} of its max health, or work its verb ({@link #free}).</li>
 *   <li><b>Hold</b> ({@link Rung#hold}): still in the ring and still spent, they are gripped: pinned at the grip point,
 *   unable to walk, jump or fall, free to look and swing. Every way out above still works, and so does breaking a part
 *   that grips ({@link Spec#grips}).</li>
 *   <li><b>Kill</b>: on the hold's last tick, through armor and resistance, with the boss's own death line. Anything
 *   that cancels the death still saves them.</li>
 * </ol>
 * Broken, the boss staggers {@link #STAGGER} ticks (still, starting nothing); the freed player gets the director's grace
 * and is spared finishers for {@link #SPARE} ticks. Every finisher, landed or not, is {@link #COOLDOWN} ticks from the
 * next. While one runs the boss is {@link FrontierBoss#windingUp winding up}, so its own blows wait.
 *
 * <p>Each beat is an entity event ({@link #MARK} to {@link #BREAK}) that plays the boss's clip for it on its "action"
 * controller and its part hitboxes; a clip is cued so its impact frame meets the seize or the kill.
 *
 * <p>A boss whose finisher is done with other bosses' bodies (the Concord's crane lifts, its worm takes:
 * {@link FrontierBoss#finisherPartners}) lends each beat to them as well ({@link #SHARED_MARK} to {@link #SHARED_BREAK}):
 * each plays its own {@code shared_<beat>} clip, cued with the beat, so its impacts are the same ticks.
 */
public final class BossFinisher {
    /** Entity events: the mark, the seize, the kill and a break; each plays its clip from the boss's {@link Clips}. */
    public static final byte MARK = 100, SEIZE = 101, KILL = 102, BREAK = 103;
    /** Entity events on a boss lending its body to another's finisher: each plays its {@code shared_<beat>} clip. */
    public static final byte SHARED_MARK = 104, SHARED_SEIZE = 105, SHARED_KILL = 106, SHARED_BREAK = 107;
    /** Spent: at or under this share of max health. */
    static final float SPENT = 0.25F, SPENT_DISSONANT = 1.0F / 3.0F;
    /** Healed this far past the line, a marked or held player is out of it (so a regen tick doesn't flicker it). */
    static final float HEALED = 0.05F;
    /** Damage to the boss, as a share of its max health, that makes it flinch and let go. */
    static final float FLINCH = 0.03F;
    static final int STAGGER = 40, SPARE = 600, COOLDOWN = 400;
    /** How often an idle boss looks for someone to finish. */
    private static final int LOOK_EVERY = 5;
    /** A player this far above or below the ring's centre is out of it. */
    private static final double RING_HEIGHT = 3.0;
    /** The one tell no other attack is drawn in. */
    static final DustParticleOptions CRIMSON = new DustParticleOptions(new Vector3f(0.55F, 0.02F, 0.06F), 1.6F);
    private static final ResourceLocation HELD = ExileFrontier.id("finisher_hold");
    /** What a hold zeroes: walking, jumping and falling. */
    private static final List<Holder<Attribute>> PINNED =
            List.of(Attributes.MOVEMENT_SPEED, Attributes.JUMP_STRENGTH, Attributes.GRAVITY);

    /** Tell and hold, in ticks, by the boss's place on the ladder. */
    public enum Rung {
        EARLY(30, 60), MID(26, 50), LATE(22, 40);

        public final int tell, hold;

        Rung(int tell, int hold) {
            this.tell = tell;
            this.hold = hold;
        }
    }

    /**
     * Where a held player hangs: {@code forward} and {@code up} from the boss's feet along its facing, or, for a parted
     * boss, {@code bone}'s place on frame {@code tick} of {@code clip} ({@link com.cybersicilian.exile_frontier.boss.parts.BossParts#boneAt}).
     */
    public record Grip(double forward, double up, @Nullable String bone, @Nullable String clip, int tick) {
        public static Grip at(double forward, double up) {
            return new Grip(forward, up, null, null, 0);
        }

        public static Grip bone(String bone, String clip, int tick, double forward, double up) {
            return new Grip(forward, up, bone, clip, tick);
        }
    }

    /**
     * The boss's own clips on its "action" controller, any of them null for none: {@code mark} as the ring appears,
     * {@code seize} cued {@code seizeImpact} ticks before the grip lands, {@code kill} cued {@code killImpact} ticks
     * before the kill, {@code flinch} when it is broken.
     */
    public record Clips(@Nullable String mark, @Nullable String seize, int seizeImpact, @Nullable String kill,
            int killImpact, @Nullable String flinch) {
        @Nullable String of(byte beat) {
            return switch (beat) {
                case MARK -> mark;
                case SEIZE -> seize;
                case KILL -> kill;
                case BREAK -> flinch;
                default -> null;
            };
        }
    }

    /**
     * One boss's finisher. {@code id} names its death line ({@code death.exile_frontier.finisher.<id>}); {@code ring} is
     * the grip ring's radius, centred {@code ringForward} blocks before the boss on the marked player's level;
     * {@code grips} are the part zones that let go when broken; {@code landing} is what the kill throws off at the grip.
     */
    public record Spec(String id, Rung rung, double ring, double ringForward, Grip grip, Clips clips, List<String> grips,
            BiConsumer<ServerLevel, Vec3> landing) {
    }

    enum State { IDLE, MARK, HOLD, STAGGER }

    private final FrontierBoss boss;
    private @Nullable Spec spec;
    private boolean looked;
    private State state = State.IDLE;
    private int ticks;
    private @Nullable ServerPlayer victim;
    private Vec3 ringAt = Vec3.ZERO;
    /** The grip point less the boss's position, so a boss that drifts carries the held player with it. */
    private Vec3 gripOffset = Vec3.ZERO;
    private float lastHealth;
    private float struck;
    private boolean freed;
    private int nextBeat;
    private final Set<String> brokenBefore = new HashSet<>();
    private long readyAt;
    private final Map<UUID, Long> spared = new HashMap<>();

    BossFinisher(FrontierBoss boss) {
        this.boss = boss;
    }

    /** This boss's finisher, or null for none. */
    public @Nullable Spec spec() {
        if (!looked) {
            looked = true;
            spec = BossFinishers.of(boss.getType());
        }
        return spec;
    }

    /** True from the mark to the end of a stagger: the boss starts nothing of its own. */
    public boolean busy() {
        return state != State.IDLE;
    }

    State state() {
        return state;
    }

    @Nullable ServerPlayer victim() {
        return victim;
    }

    /** Who it has marked or holds, for a boss whose verb frees them from somewhere else (the Archon's Count). */
    public @Nullable ServerPlayer held() {
        return state == State.MARK || state == State.HOLD ? victim : null;
    }

    Vec3 gripAt() {
        return boss.position().add(gripOffset);
    }

    /** The boss's verb landed: a mark or a hold breaks on the next tick. */
    public void free() {
        if (state == State.MARK || state == State.HOLD) freed = true;
    }

    /** The spent line for this world's Resonance mode, as a share of max health. */
    static float line(ServerLevel level) {
        return Resonance.dissonant(level.getServer()) ? SPENT_DISSONANT : SPENT;
    }

    static boolean spent(ServerPlayer p, float line) {
        return p.getHealth() <= p.getMaxHealth() * line;
    }

    void tick(ServerLevel level) {
        if (spec() == null) return;
        long now = level.getGameTime();
        switch (state) {
            case IDLE -> {
                if (now >= readyAt && boss.tickCount % LOOK_EVERY == 0 && !boss.windingUp() && !boss.revealing()
                        && boss.canFinish()) look(level);
            }
            case MARK -> marking(level);
            case HOLD -> holding(level);
            case STAGGER -> {
                if (++ticks >= STAGGER) state = State.IDLE;
            }
        }
    }

    /** Marks the nearest spent player in reach, if any may be. */
    private void look(ServerLevel level) {
        float line = line(level);
        double reach = spec.ring() + spec.ringForward() + 1.0;
        ServerPlayer best = null;
        for (ServerPlayer p : level.getPlayers(p -> p.distanceToSqr(boss) < Mth.square(reach + RING_HEIGHT))) {
            if (candidate(level, p, line) && (best == null || p.distanceToSqr(boss) < best.distanceToSqr(boss))) best = p;
        }
        if (best != null) mark(level, best);
    }

    private boolean candidate(ServerLevel level, ServerPlayer p, float line) {
        long now = level.getGameTime();
        return p.isAlive() && !p.isCreative() && !p.isSpectator() && spent(p, line)
                && spared.getOrDefault(p.getUUID(), Long.MIN_VALUE) <= now
                && !boss.director().inGrace(p.getUUID(), now) && boss.hasLineOfSight(p)
                && inRing(p, ringFor(p));
    }

    /** Where the ring stands for a mark on {@code p}: before the boss, toward them, on their level. */
    private Vec3 ringFor(ServerPlayer p) {
        Vec3 toward = new Vec3(p.getX() - boss.getX(), 0.0, p.getZ() - boss.getZ());
        Vec3 dir = toward.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0.0F, boss.getYRot()) : toward.normalize();
        return new Vec3(boss.getX() + dir.x * spec.ringForward(), p.getY(), boss.getZ() + dir.z * spec.ringForward());
    }

    private boolean inRing(ServerPlayer p, Vec3 ring) {
        return Mth.square(p.getX() - ring.x) + Mth.square(p.getZ() - ring.z) <= spec.ring() * spec.ring()
                && Math.abs(p.getY() - ring.y) <= RING_HEIGHT;
    }

    /** Starts a mark on {@code p}; false if they may not be marked now (the director, or not a candidate). */
    public boolean mark(ServerLevel level, ServerPlayer p) {
        long now = level.getGameTime();
        if (spec() == null || busy() || !candidate(level, p, line(level))
                || !boss.director().admit(p.getUUID(), now, spec.rung().tell)) return false;
        victim = p;
        ringAt = ringFor(p);
        float yaw = (float) (Mth.atan2(p.getZ() - boss.getZ(), p.getX() - boss.getX()) * Mth.RAD_TO_DEG) - 90.0F;
        boss.setYRot(yaw);
        boss.setYBodyRot(yaw);
        boss.setYHeadRot(yaw);
        boss.faceFor(yaw);
        state = State.MARK;
        ticks = 0;
        nextBeat = 0;
        struck = 0.0F;
        freed = false;
        lastHealth = boss.getHealth();
        brokenBefore.clear();
        if (boss instanceof PartedBoss parted) {
            for (String zone : spec.grips()) if (parted.parts().broken(zone)) brokenBefore.add(zone);
        }
        readyAt = now + COOLDOWN;
        cue(level, MARK);
        FightLog.note(boss, "finisher.mark", p);
        return true;
    }

    private void marking(ServerLevel level) {
        ServerPlayer p = victim;
        if (gone(level, p)) {
            end();
            return;
        }
        ticks++;
        int tell = spec.rung().tell;
        if (outs(level, p)) {
            broken(level, p);
            return;
        }
        double progress = (double) ticks / tell;
        if (ticks % 2 == 0) new GroundMark(ringAt, spec.ring(), CRIMSON).draw(level, progress);
        if (ticks >= nextBeat) { // only they hear it, quickening as the ring fills
            p.playNotifySound(SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 1.2F, 0.9F + 0.4F * (float) progress);
            nextBeat = ticks + Math.max(4, (int) Math.round(10.0 - 6.0 * progress));
        }
        Clips clips = spec.clips();
        if (clips.seize() != null && ticks == Math.max(1, tell - clips.seizeImpact())) cue(level, SEIZE);
        if (ticks < tell) return;
        if (inRing(p, ringAt) && !com.cybersicilian.exile_core.skills.SentinelGuard.anchored(p)) {
            seize(level, p);
        } else { // stepped out: the grip closes on nothing
            victim = null;
            state = State.IDLE;
        }
    }

    private void seize(ServerLevel level, ServerPlayer p) {
        state = State.HOLD;
        ticks = 0;
        Vec3 at = gripPoint();
        gripOffset = at.subtract(boss.position());
        p.stopRiding();
        p.stopFallFlying();
        for (Holder<Attribute> a : PINNED) {
            AttributeInstance inst = p.getAttribute(a);
            if (inst != null && !inst.hasModifier(HELD)) {
                inst.addTransientModifier(new AttributeModifier(HELD, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
        }
        pin(p, at);
        FightLog.note(boss, "finisher.seize", p);
        if (spec.clips().seize() == null) cue(level, SEIZE);
        boss.playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 2.0F, 0.5F);
    }

    /** Where they hang: the grip's bone or offset, never below the ring (a low-hanging Ring doesn't bury them). */
    private Vec3 gripPoint() {
        Grip g = spec.grip();
        Vec3 at = null;
        if (g.bone() != null && g.clip() != null && boss instanceof PartedBoss parted) {
            at = parted.parts().boneAt(g.clip(), g.tick(), g.bone());
        }
        if (at == null) {
            at = boss.position().add(Vec3.directionFromRotation(0.0F, boss.yBodyRot).scale(g.forward())).add(0.0, g.up(), 0.0);
        }
        return new Vec3(at.x, Math.max(at.y, ringAt.y), at.z);
    }

    private void holding(ServerLevel level) {
        ServerPlayer p = victim;
        if (gone(level, p)) {
            end();
            return;
        }
        ticks++;
        if (outs(level, p) || gripBroken()) {
            broken(level, p);
            return;
        }
        pin(p, gripAt());
        int hold = spec.rung().hold;
        Clips clips = spec.clips();
        if (clips.kill() != null && ticks == Math.max(1, hold - clips.killImpact())) cue(level, KILL);
        if (ticks >= hold) kill(level, p);
    }

    /** Whether a way out was taken since the mark: healed over the line, a hard hit on the boss, or its verb. */
    private boolean outs(ServerLevel level, ServerPlayer p) {
        float health = boss.getHealth();
        struck += Math.max(0.0F, lastHealth - health);
        lastHealth = health;
        return freed || struck >= boss.getMaxHealth() * FLINCH
                || p.getHealth() > p.getMaxHealth() * (line(level) + HEALED);
    }

    private boolean gripBroken() {
        if (!(boss instanceof PartedBoss parted)) return false;
        for (String zone : spec.grips()) if (!brokenBefore.contains(zone) && parted.parts().broken(zone)) return true;
        return false;
    }

    /** Holds {@code p} at {@code at}: their view stays theirs. */
    private static void pin(ServerPlayer p, Vec3 at) {
        p.setDeltaMovement(Vec3.ZERO);
        p.resetFallDistance();
        if (p.position().distanceToSqr(at) < 0.02) return;
        if (p instanceof FakePlayer) {
            p.moveTo(at.x, at.y, at.z, p.getYRot(), p.getXRot());
        } else {
            p.connection.teleport(at.x, at.y, at.z, 0.0F, 0.0F, EnumSet.of(RelativeMovement.X_ROT, RelativeMovement.Y_ROT));
        }
    }

    private void kill(ServerLevel level, ServerPlayer p) {
        Vec3 at = gripAt();
        release(p);
        state = State.IDLE;
        victim = null;
        spec.landing().accept(level, at);
        FightLog.note(boss, "finisher.kill", p);
        p.hurt(death(level), Float.MAX_VALUE);
        if (p.isAlive()) { // something cheated death for them: they drop where they hung, spared
            p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 60, 0, false, false));
            spared.put(p.getUUID(), level.getGameTime() + SPARE);
        }
    }

    /** A way out was taken: it lets go and staggers. */
    private void broken(ServerLevel level, ServerPlayer p) {
        long now = level.getGameTime();
        boolean held = state == State.HOLD;
        FightLog.note(boss, held ? "finisher.broken" : "finisher.escaped", p);
        release(p);
        spared.put(p.getUUID(), now + SPARE);
        boss.director().grace(p.getUUID(), now);
        victim = null;
        state = State.STAGGER;
        ticks = 0;
        cue(level, BREAK);
        boss.playSound(SoundEvents.SHIELD_BREAK, 2.0F, 0.6F);
        if (held && p.getY() - ringAt.y > 2.5) p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 60, 0, false, false));
    }

    /** Whether {@code p} is pinned by a hold, for tests. */
    public static boolean pinned(ServerPlayer p) {
        AttributeInstance gravity = p.getAttribute(Attributes.GRAVITY);
        return gravity != null && gravity.hasModifier(HELD);
    }

    private static void release(ServerPlayer p) {
        for (Holder<Attribute> a : PINNED) {
            AttributeInstance inst = p.getAttribute(a);
            if (inst != null) inst.removeModifier(HELD);
        }
    }

    private boolean gone(ServerLevel level, @Nullable ServerPlayer p) {
        return p == null || !p.isAlive() || p.isRemoved() || p.level() != level || p.isCreative() || p.isSpectator();
    }

    /** Ends any finisher without a stagger (the boss died or left, the player left): a held player drops, spared. */
    void end() {
        if ((state == State.MARK || state == State.HOLD) && boss.level() instanceof ServerLevel level) {
            for (FrontierBoss partner : boss.finisherPartners()) lend(level, partner, BREAK); // they let go too
        }
        ServerPlayer p = victim;
        if (p != null && state == State.HOLD) {
            release(p);
            p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 60, 0, false, false));
        }
        victim = null;
        state = State.IDLE;
    }

    /** The finisher's death: through everything, with the boss's own line. */
    private DamageSource death(ServerLevel level) {
        Holder<DamageType> kill = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(DamageTypes.GENERIC_KILL);
        String key = "death." + ExileFrontier.MOD_ID + ".finisher." + spec.id();
        FrontierBoss by = boss;
        return new DamageSource(kill, by, by) {
            @Override
            public Component getLocalizedDeathMessage(LivingEntity dead) {
                return Component.translatable(key, dead.getDisplayName(), by.getDisplayName());
            }
        };
    }

    /** Server: plays a beat's clip on every client and on the boss's part hitboxes. */
    private void cue(ServerLevel level, byte beat) {
        level.broadcastEntityEvent(boss, beat);
        String clip = boss.finisherClip(spec.clips().of(beat));
        if (clip != null && boss instanceof PartedBoss parted) parted.parts().play(clip);
        for (FrontierBoss partner : boss.finisherPartners()) lend(level, partner, beat);
    }

    /** Server: plays a beat's {@code shared_} clip on a boss lending its body to this finisher, and its hitboxes. */
    private static void lend(ServerLevel level, FrontierBoss partner, byte beat) {
        if (partner.isRemoved() || !partner.isAlive()) return;
        level.broadcastEntityEvent(partner, (byte) (beat - MARK + SHARED_MARK));
        if (partner instanceof PartedBoss parted) parted.parts().play(shared(beat));
    }

    /** A lent body's clip for a beat: {@code shared_mark} to {@code shared_break}. */
    static String shared(byte beat) {
        return SHARED + switch (beat) {
            case MARK -> "mark";
            case SEIZE -> "seize";
            case KILL -> "kill";
            default -> "break";
        };
    }

    /** Client: plays a beat's clip on the boss's "action" controller; false if {@code id} is no finisher beat. */
    static boolean onEvent(FrontierBoss boss, byte id) {
        if (id >= SHARED_MARK && id <= SHARED_BREAK) {
            byte beat = (byte) (id - SHARED_MARK + MARK);
            String clip = shared(beat);
            if (boss instanceof GeoEntity geo) {
                own(boss, geo, clip, beat);
                geo.triggerAnim("action", clip);
            }
            return true;
        }
        if (id < MARK || id > BREAK) return false;
        Spec s = boss.finisher().spec();
        String clip = s == null ? null : boss.finisherClip(s.clips().of(id));
        if (clip != null && boss instanceof GeoEntity geo) {
            if (clip.startsWith(OWN)) own(boss, geo, clip, id);
            geo.triggerAnim("action", clip);
        }
        return true;
    }

    /** A finisher's own clips are named {@code finisher_mark} to {@code finisher_break} (tools/textures/boss_drafts/boss_finishers.py). */
    static final String OWN = "finisher_";
    /** A lent body's clips are named {@code shared_mark} to {@code shared_break} (its own moves script). */
    static final String SHARED = "shared_";

    /**
     * Client: puts a finisher's own clip on the boss's "action" controller, so a boss's class needn't list them: from
     * {@code animation.<its entity type's path>.<clip>}, the mark and the seize held on their last frame (the seize's
     * is the grip, kept through the hold), the kill and the break played once.
     */
    private static void own(FrontierBoss boss, GeoEntity geo, String clip, byte beat) {
        AnimationController<?> action = geo.getAnimatableInstanceCache().getManagerForId(boss.getId())
                .getAnimationControllers().get("action");
        if (action == null) return;
        String name = "animation." + BuiltInRegistries.ENTITY_TYPE.getKey(boss.getType()).getPath() + "." + clip;
        action.triggerableAnim(clip, beat == MARK || beat == SEIZE
                ? RawAnimation.begin().thenPlayAndHold(name) : RawAnimation.begin().thenPlay(name));
    }
}
