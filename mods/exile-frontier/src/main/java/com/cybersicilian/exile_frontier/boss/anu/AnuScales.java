package com.cybersicilian.exile_frontier.boss.anu;

import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.anu.AnuRig.Act;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Anu's scales, his lever (docs/bosses/27-anu.md § Lever, a condition per #1130): every blow lands on his left or his
 * right (by where it struck, against his facing), and the beam leans toward the side that took more over the last
 * {@link #WINDOW} ticks. It never asks who struck: a sword, an arrow, a spell, a servant, a revived beast all count.
 *
 * <p>At full lean (one side took {@link #RATIO} more than the other in phase one, {@link #RATIO_LATE} from phase two,
 * and at least {@link #LEAST} of his health) that side's pan grounds. The heart's pan: he is stunned {@link #STUN_HEART}
 * ticks and takes ×{@link #STUNNED}, the heart spills for {@link #SPILL} ticks (×2.5 on it), then he regathers it. The
 * feather's pan: stunned {@link #STUN_FEATHER} ticks, no spill. Which pan holds the heart is {@link #heartLeft()}: the
 * left from the start, swapped by the Dissonant phase after each grounding and by Hollow's counter.
 *
 * <p>The lean is synced to clients ({@code AnuEntity.LEAN}, -1 to 1, positive with his left pan down), which turns the
 * beam on the model: the visible tell across the hall.
 */
final class AnuScales {
    /** Ticks a blow counts toward the lean. */
    static final int WINDOW = 120;
    /** How much more the heavy side must have taken than the light one, phase one and from phase two. */
    static final float RATIO = 0.6F, RATIO_LATE = 0.5F;
    /** The least the heavy side must have taken, as a share of his health. */
    static final float LEAST = 0.04F;
    static final int STUN_HEART = 60, STUN_FEATHER = 40, SPILL = 100;
    /** Blows on him while he is grounded. */
    static final float STUNNED = 1.5F;
    /** Weigh the Living: a marked player's blows count this many times on the beam. */
    static final float WEIGHED = 2.0F;

    /** One blow on the beam: when it landed, on which side, and how much. */
    private record Blow(long at, boolean left, float amount) {
    }

    enum State { LEVEL, GROUNDED, SPILLED, REGATHER }

    private final AnuEntity anu;
    private final Deque<Blow> blows = new ArrayDeque<>();
    private State state = State.LEVEL;
    private int ticks;
    /** The pan grounded last held the heart. */
    private boolean heartDown;
    private boolean heartLeft = true;
    private int groundingsThisPhase;
    private @Nullable UUID weighed;
    private long weighedUntil;
    /** The Last Weighing: the window it gives, its tick, and whether it was won. */
    private int lastWeighing = -1;
    private @Nullable UUID lastHeartHitter;

    AnuScales(AnuEntity anu) {
        this.anu = anu;
    }

    State state() {
        return state;
    }

    /** True while his heart lies spilled on the floor: the one time it can be struck. */
    boolean spilled() {
        return state == State.SPILLED;
    }

    /** True while a grounding holds him (stunned, spilled or regathering): he starts nothing. */
    boolean down() {
        return state != State.LEVEL;
    }

    /** True while blows on him take ×{@link #STUNNED}: a pan on the floor. */
    boolean stunned() {
        return state == State.GROUNDED || state == State.SPILLED;
    }

    boolean heartLeft() {
        return heartLeft;
    }

    /** The player who last struck his heart's side: he turns to face them, which swings that side away. */
    @Nullable UUID lastHeartHitter() {
        return lastHeartHitter;
    }

    /** Weigh the Living: {@code player}'s blows count double on the beam for {@code ticks}. */
    void weigh(UUID player, int ticks) {
        weighed = player;
        weighedUntil = anu.level().getGameTime() + ticks;
    }

    @Nullable UUID weighed() {
        return weighed != null && anu.level().getGameTime() < weighedUntil ? weighed : null;
    }

    /** The Last Weighing has begun: the window is open, the beam level, the count from nothing. */
    void openLastWeighing(int ticks) {
        blows.clear();
        lastWeighing = ticks;
    }

    boolean weighing() {
        return lastWeighing > 0;
    }

    /** Ticks the Last Weighing's count still has to run (0 when none is open): what the Assessors' eyes count down. */
    int weighingLeft() {
        return Math.max(0, lastWeighing);
    }

    /**
     * Server: a blow that took {@code dealt} off him, struck from {@code from} (the striker, the arrow, the part it
     * met). Which side it fell on is read against his facing. Nothing counts while a pan is down.
     */
    void struck(Vec3 from, float dealt, @Nullable Entity by) {
        if (dealt <= 0.0F || state != State.LEVEL) return;
        Vec3 hand = Vec3.directionFromRotation(0.0F, anu.getYRot() - 90.0F); // facing turned a quarter: his left hand
        Vec3 off = from.subtract(anu.position());
        boolean left = off.x * hand.x + off.z * hand.z > 0.0;
        float amount = dealt * (by != null && by.getUUID().equals(weighed()) ? WEIGHED : 1.0F);
        blows.addLast(new Blow(anu.level().getGameTime(), left, amount));
        if (by != null && left == heartLeft) lastHeartHitter = by.getUUID();
    }

    /** Server, every tick: ages the window, eases the lean, and grounds a pan at full lean. */
    void tick(ServerLevel level) {
        long now = level.getGameTime();
        while (!blows.isEmpty() && now - blows.peekFirst().at() > WINDOW) blows.removeFirst();
        if (lastWeighing > 0 && --lastWeighing == 0) anu.lastWeighingLost(level);
        switch (state) {
            case LEVEL -> {
                float lean = lean();
                anu.setLean(Mth.approach(anu.lean(), lean, 0.08F));
                if (Math.abs(lean) >= 1.0F) ground(level, lean > 0.0F);
            }
            case GROUNDED -> {
                if (--ticks <= 0) {
                    if (heartDown) spill(level);
                    else regather(level);
                }
            }
            case SPILLED -> {
                if (--ticks <= 0) regather(level);
            }
            case REGATHER -> {
                anu.setLean(Mth.approach(anu.lean(), 0.0F, 0.05F));
                if (--ticks <= 0) {
                    state = State.LEVEL;
                    anu.setLean(0.0F);
                }
            }
        }
    }

    /**
     * The lean the window gives, -1 to 1 (positive: his left pan down): full only when the heavy side has taken
     * {@link #RATIO} more than the light one and at least {@link #LEAST} of his health.
     */
    float lean() {
        float l = 0.0F, r = 0.0F;
        for (Blow b : blows) {
            if (b.left()) l += b.amount();
            else r += b.amount();
        }
        float heavy = Math.max(l, r), light = Math.min(l, r);
        if (heavy <= 0.0F) return 0.0F;
        float ratio = anu.phase() >= 2 ? RATIO_LATE : RATIO;
        float byRatio = light <= 0.0F ? 1.0F : Mth.clamp((heavy / light - 1.0F) / ratio, 0.0F, 1.0F);
        float byAmount = Mth.clamp(heavy / (LEAST * anu.getMaxHealth()), 0.0F, 1.0F);
        float lean = Math.min(byRatio, byAmount);
        return l >= r ? lean : -lean;
    }

    private void ground(ServerLevel level, boolean left) {
        blows.clear();
        anu.setLean(left ? 1.0F : -1.0F);
        boolean heart = left == heartLeft;
        heartDown = heart;
        state = State.GROUNDED;
        ticks = heart ? AnuRig.GROUND_TICKS : STUN_FEATHER;
        anu.act(heart ? Act.GROUND_HEART : Act.GROUND_FEATHER);
        anu.groundedFor(heart ? STUN_HEART + SPILL : STUN_FEATHER);
        Vec3 pan = anu.panAt(left);
        level.playSound(null, pan.x, pan.y, pan.z, SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 3.0F, 0.5F);
        level.sendParticles(AnuRig.fx(AnuRig.P_ASH), pan.x, pan.y + 0.2, pan.z, 40, 1.2, 0.2, 1.2, 0.08);
        BossImpact.shake(level, pan, 24.0, 0.5F, 16);
        if (!heart) anu.finisher().free(); // the feather's side down: whoever lay in his heart's pan is thrown out
        if (lastWeighing > 0 && heart) {
            lastWeighing = -1;
            anu.lastWeighingWon(level);
        }
        if (heart && ++groundingsThisPhase == 2 && anu.hollow()) swapAfter(level); // Hollow's counter
        else if (anu.phase() >= 4) swapAfter(level); // Dissonant: Swapped Weights
    }

    /** The heart rolls out of its pan onto the floor, tethered by its resin thread: ×2.5 on it till he regathers it. */
    private void spill(ServerLevel level) {
        state = State.SPILLED;
        ticks = anu.weighingWindow() > 0 ? anu.weighingWindow() : SPILL;
        anu.act(Act.SPILL);
        Vec3 pan = anu.panAt(heartLeft);
        level.sendParticles(AnuRig.fx(AnuRig.P_RESIN), pan.x, pan.y, pan.z, 20, 0.4, 0.2, 0.4, 0.02);
        level.playSound(null, pan.x, pan.y, pan.z, SoundEvents.HONEY_BLOCK_FALL, SoundSource.HOSTILE, 2.0F, 0.5F);
    }

    private void regather(ServerLevel level) {
        state = State.REGATHER;
        ticks = AnuRig.REGATHER_TICKS;
        anu.act(Act.REGATHER);
        level.playSound(null, anu.getX(), anu.getY(), anu.getZ(), SoundEvents.CHAIN_PLACE, SoundSource.HOSTILE, 2.0F, 0.6F);
    }

    /** The heart moves to the other pan once he has regathered: shown by the swap clip, never silent. */
    private void swapAfter(ServerLevel level) {
        anu.queueSwap();
    }

    /** The beam turned round over his head: the heart now hangs on the other side. */
    void swap() {
        heartLeft = !heartLeft;
        anu.setHeartLeft(heartLeft);
    }

    /** A new phase: the count of groundings Hollow watches starts again. */
    void phaseBegan() {
        groundingsThisPhase = 0;
    }

    void reset() {
        blows.clear();
        state = State.LEVEL;
        ticks = 0;
        lastWeighing = -1;
        anu.setLean(0.0F);
    }

    void save(CompoundTag tag) {
        tag.putBoolean("AnuHeartLeft", heartLeft);
    }

    void load(CompoundTag tag) {
        if (tag.contains("AnuHeartLeft")) heartLeft = tag.getBoolean("AnuHeartLeft");
        anu.setHeartLeft(heartLeft);
    }
}
