package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_core.skills.Bravery;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.FrontierBoss;
import com.cybersicilian.exile_frontier.boss.ImpactNet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

/**
 * The drawn half of {@code BossImpact}: camera shakes and hit-stops.
 *
 * <p><b>Shakes</b> turn the camera (yaw, pitch, roll) by smooth noise of a few cycles a tick, each eased out over its
 * ticks. Several at once add as the root of their squares, capped at the biggest slam, so a barrage rumbles without
 * blowing up. They are scaled by vanilla's Screen Effect Scale and by Exile Core's Bravery
 * ({@link Bravery.ClientState#left}), as Monster Expansion's roars and Perception's shakes are. Our own hook on
 * {@link ViewportEvent.ComputeCameraAngles} rather than Monster Expansion's {@code RoarShakeHandler}: that one holds a
 * single shake (each new one replaces the last), jitters by a fresh random number every frame, and has no distance
 * or settings; Perception's shake answers loud sounds, not calls.
 *
 * <p><b>Hit-stops</b> hold a boss's GeckoLib clock ({@link #clock}, read by {@link FrontierBoss#getTick}) for their
 * ticks, so every controller holds its frame while the server holds its body; CutBlend reads the same clock, so a cut
 * easing off holds too. The struck player's view kicks away from the blow, scaled by Damage Tilt.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ImpactClient {
    /** Degrees the biggest slam turns the view at its peak: yaw, pitch, roll. */
    private static final float YAW = 2.2F, PITCH = 2.6F, ROLL = 1.8F;
    /** A struck view's kick at its peak, degrees: back (pitch) and aside (roll); it rises in a tick and settles. */
    private static final float KICK_PITCH = 5.0F, KICK_ROLL = 4.0F;
    private static final int KICK_SETTLE = 5;
    private static final int MOST_SHAKES = 24;

    private record Shake(float strength, int ticks, long born) {}

    private record Kick(float pitch, float roll, int ticks, long born) {}

    /** A boss's held clock: ticks held by hit-stops already over, and the one on (its start on the drawn clock). */
    private static final class Hold {
        double before;
        double from;
        double ticks;
    }

    private static final List<Shake> SHAKES = new ArrayList<>();
    private static final Map<FrontierBoss, Hold> HOLDS = new WeakHashMap<>();
    private static @Nullable Kick kick;
    /** Client ticks since startup: the shakes' clock. */
    private static long now;

    private ImpactClient() {
    }

    @SubscribeEvent
    static void setup(FMLClientSetupEvent event) {
        ImpactNet.onShake = ImpactClient::shake;
        ImpactNet.onStop = ImpactClient::stop;
        ImpactNet.clock = ImpactClient::clock;
        NeoForge.EVENT_BUS.addListener(ImpactClient::tick);
        NeoForge.EVENT_BUS.addListener(ImpactClient::camera);
    }

    private static void shake(ImpactNet.Shake msg) {
        if (SHAKES.size() >= MOST_SHAKES) SHAKES.remove(0);
        SHAKES.add(new Shake(Mth.clamp(msg.strength(), 0.0F, 1.0F), Math.max(1, msg.ticks()), now));
    }

    private static void stop(ImpactNet.Stop msg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !(mc.level.getEntity(msg.boss()) instanceof FrontierBoss boss)) return;
        Hold h = HOLDS.computeIfAbsent(boss, b -> new Hold());
        double drawn = boss.tickCount + partial();
        if (h.ticks > 0 && drawn < h.from + h.ticks) {
            h.ticks = Math.max(h.ticks, drawn - h.from + msg.ticks()); // a second blow in the same stop: the longer
        } else {
            h.before += h.ticks;
            h.from = drawn;
            h.ticks = msg.ticks();
        }
        if (msg.struck() && mc.player != null) kickAway(mc.player, boss, msg.ticks());
    }

    /** The struck view kicks away from the boss: back if it was faced, aside by where the blow came from. */
    private static void kickAway(Player player, FrontierBoss boss, int ticks) {
        float from = (float) (Mth.atan2(player.getZ() - boss.getZ(), player.getX() - boss.getX()) * Mth.RAD_TO_DEG) - 90.0F;
        double rel = Math.toRadians(Mth.wrapDegrees(from - player.getYRot()));
        kick = new Kick((float) Math.cos(rel) * KICK_PITCH, (float) -Math.sin(rel) * KICK_ROLL, ticks + KICK_SETTLE, now);
    }

    /**
     * GeckoLib's clock for {@code boss}: its age less the ticks hit-stops held it, standing still while one holds.
     * GeckoLib adds the frame's partial tick to this, so a held clock takes it off again.
     */
    private static double clock(FrontierBoss boss) {
        Hold h = HOLDS.get(boss);
        if (h == null) return boss.tickCount;
        float partial = partial();
        double drawn = boss.tickCount + partial;
        if (h.ticks > 0) {
            if (drawn < h.from + h.ticks) return h.from - h.before - partial;
            h.before += h.ticks;
            h.ticks = 0;
        }
        return boss.tickCount - h.before;
    }

    private static float partial() {
        return Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
    }

    private static void tick(ClientTickEvent.Post event) {
        now++;
        SHAKES.removeIf(s -> now - s.born() > s.ticks());
        if (kick != null && now - kick.born() > kick.ticks()) kick = null;
    }

    private static void camera(ViewportEvent.ComputeCameraAngles event) {
        if (SHAKES.isEmpty() && kick == null) return;
        Options options = Minecraft.getInstance().options;
        double t = now + event.getPartialTick();
        double sum = 0.0;
        for (Shake s : SHAKES) {
            double f = (t - s.born()) / s.ticks();
            if (f < 0.0 || f >= 1.0) continue;
            double a = s.strength() * (1.0 - f) * (1.0 - f);
            sum += a * a;
        }
        float amp = (float) Math.min(1.0, Math.sqrt(sum)) * options.screenEffectScale().get().floatValue()
                * Bravery.ClientState.left();
        float yaw = amp * YAW * wave(t, 0);
        float pitch = amp * PITCH * wave(t, 1);
        float roll = amp * ROLL * wave(t, 2);
        Kick k = kick;
        if (k != null) {
            double f = (t - k.born()) / k.ticks();
            double rise = 1.0 / k.ticks(); // up in about a tick, then it settles
            double e = f < 0.0 || f >= 1.0 ? 0.0 : f < rise ? f / rise : Math.pow(1.0 - (f - rise) / (1.0 - rise), 2.0);
            float tilt = options.damageTiltStrength().get().floatValue() * (float) e;
            pitch += k.pitch() * tilt; // hit from the front, cos = -1: the head snaps back, up
            roll += k.roll() * tilt;
        }
        event.setYaw(event.getYaw() + yaw);
        event.setPitch(event.getPitch() + pitch);
        event.setRoll(event.getRoll() + roll);
    }

    /** Smooth noise, -1..1, about 7 and 13 cycles a second, a different phase on each axis. */
    private static float wave(double t, int axis) {
        return (float) (Math.sin(t * 2.3 + axis * 1.7) * 0.6 + Math.sin(t * 4.1 + axis * 4.3) * 0.4);
    }
}
