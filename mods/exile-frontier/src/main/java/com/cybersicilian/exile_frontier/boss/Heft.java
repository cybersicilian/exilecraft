package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Heft: how far a push moves a heavy body (docs/bosses/26-selenarch.md § Lever; #1130's condition rule). A body is
 * <b>light</b> while it is in the air (off the ground, or flying a scripted leap its owner reports through
 * {@code aloft}) or for a few ticks it is given ({@link #lightFor}: the skid at a charge's end); at every other time it
 * is <b>braced</b> and takes {@link #BRACED} of any push. It never asks what pushed it.
 *
 * <p>One share for every source, applied where the body receives it rather than per source:
 * <ul>
 *   <li>a blow's knockback and a blast's push go through the body's own knockback resistances, which {@link #sync}
 *   sets from the share each tick (and its owner again just before a knockback lands);</li>
 *   <li>a bare impulse (vanilla's {@code Entity.push}, which no attribute governs) is scaled by {@link #scale} in its
 *   owner's {@code push} override.</li>
 * </ul>
 * It also remembers who pushed it last ({@link #lastPusher}), so a fall can be credited, and says whether a push was
 * enough to move it ({@link #pushed}: a finisher's verb). The Selenarch is its first consumer.
 */
public final class Heft {
    /** The share of a push a braced body takes; a light one takes all of it. */
    public static final float BRACED = 0.2F, LIGHT = 1.0F;
    /** How long the skid at a charge's end keeps a body light: in a group, and for a lone player. */
    public static final int SKID = 20, SKID_SOLO = 30;
    /** A push that moves the body at least this fast (blocks a tick, after its share) counts as moving it. */
    public static final double MOVES = 0.3;
    private static final ResourceLocation BRACE = ExileFrontier.id("heft_brace");
    private static final List<Holder<Attribute>> RESISTS =
            List.of(Attributes.KNOCKBACK_RESISTANCE, Attributes.EXPLOSION_KNOCKBACK_RESISTANCE);

    private final LivingEntity body;
    private final BooleanSupplier aloft;
    private long lightUntil = Long.MIN_VALUE;
    private @Nullable UUID lastPusher;
    private long pushedAt = Long.MIN_VALUE;

    /**
     * @param body the heavy body
     * @param aloft whether its owner has it in the air on a scripted path, where its ground flag goes stale
     */
    public Heft(LivingEntity body, BooleanSupplier aloft) {
        this.body = body;
        this.aloft = aloft;
    }

    private long now() {
        return body.level().getGameTime();
    }

    /** Light: in the air, or within a window it was given. */
    public boolean light() {
        return aloft.getAsBoolean() || !body.onGround() || now() < lightUntil;
    }

    /** The share of a push it takes now. */
    public float share() {
        return light() ? LIGHT : BRACED;
    }

    /** Keeps it light at least {@code ticks} more ticks. */
    public void lightFor(int ticks) {
        lightUntil = Math.max(lightUntil, now() + ticks);
    }

    /** The skid's light window: {@link #SKID} ticks, or {@link #SKID_SOLO} when one player fights it. */
    public void skid(boolean solo) {
        lightFor(skidTicks(solo));
    }

    public static int skidTicks(boolean solo) {
        return solo ? SKID_SOLO : SKID;
    }

    /** A bare impulse, scaled by its share. */
    public Vec3 scale(Vec3 push) {
        return push.scale(share());
    }

    /**
     * Sets the body's knockback resistances from its share, so every source that respects them takes it without a
     * branch of its own. Call it every tick and just before a knockback lands. Base resistances should be 0.
     */
    public void sync() {
        boolean braced = !light();
        for (Holder<Attribute> resist : RESISTS) {
            AttributeInstance inst = body.getAttribute(resist);
            if (inst == null) continue;
            boolean has = inst.hasModifier(BRACE);
            if (braced && !has) {
                inst.addTransientModifier(new AttributeModifier(BRACE, 1.0 - BRACED, AttributeModifier.Operation.ADD_VALUE));
            } else if (!braced && has) {
                inst.removeModifier(BRACE);
            }
        }
    }

    /**
     * A push reached it, felt at {@code felt} blocks a tick after its share, from {@code by} (null: unknown). True when
     * it was enough to move it.
     */
    public boolean pushed(@Nullable Entity by, double felt) {
        if (by != null && by != body) {
            lastPusher = by.getUUID();
            pushedAt = now();
        }
        return felt >= MOVES;
    }

    /** Who pushed it last, if within the last {@code within} ticks; else null. */
    public @Nullable UUID lastPusher(int within) {
        return lastPusher != null && now() - pushedAt <= within ? lastPusher : null;
    }
}
