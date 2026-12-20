package com.li64.tide.client;

import com.li64.tide.Tide;
import com.li64.tide.client.gui.overlays.CatchMinigameOverlay;
import com.li64.tide.registries.TideSoundEvents;
import com.li64.tide.registries.entities.misc.fishing.HookAccessor;
import com.li64.tide.registries.entities.misc.fishing.TideFishingHook;
import com.li64.tide.registries.entities.misc.fishing.TideFishingHookRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Exilecraft fork (FORK.md, change 21): the catch minigame shown on the water instead of on a bar (#3433). The game is
 * unchanged and still kept by {@link CatchMinigameOverlay} (its marker, window, clock and the click); only where it is
 * drawn moves, when the client config's {@code minigame.worldCues} is on:
 * <ul>
 *   <li>the hooked fish runs the angler's bobber from side to side across the line ({@link #SWING} blocks each way at
 *   the marker's ends) and the line, already taut (change 20), follows it;</li>
 *   <li>a ring of ripples around the spot where the bobber first sat is the catch window: strike while the bobber is
 *   inside it. The bobber is pulled under as it nears the middle, deepest dead centre (the perfect catch);</li>
 *   <li>the reel clicks each time the bobber comes into the ring;</li>
 *   <li>in first person the rod bows by the line's tension from the bite on ({@link #rodBow}, drawn by
 *   {@code ItemInHandRendererMixin}), trembling while the fish fights, and the line leaves the bowed tip
 *   ({@link #bowLine}).</li>
 * </ul>
 * Only the angler's own hook shows it: other players see the taut line. Client only; the hook calls {@link #tick} from
 * its client tick and its renderer asks {@link #pull}.
 */
public final class FightCues {
    private FightCues() {}

    /** How far the bobber runs to each side at the marker's ends, in blocks. */
    public static final float SWING = 0.75f;
    /** How far under the bobber is pulled dead centre, in blocks. */
    public static final float DIP = 0.18f;
    /** The ring is never drawn tighter than this, so a strong fish's window can still be seen. */
    private static final float LEAST_RING = 0.12f;

    private static boolean inside;

    /** Whether {@code hook} is the local angler's and its fight is shown in the world. */
    public static boolean on(TideFishingHook hook) {
        return Tide.CLIENT_CONFIG.minigame.worldCues && CatchMinigameOverlay.isActive()
                && hook.getPlayerOwner() == Minecraft.getInstance().player;
    }

    /** The level sideways direction across the line from {@code player} to {@code hook} (the angler's right). */
    private static Vec3 across(TideFishingHook hook, Player player) {
        double dx = hook.getX() - player.getX(), dz = hook.getZ() - player.getZ();
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len < 1.0E-4) return new Vec3(1, 0, 0);
        return new Vec3(-dz / len, 0, dx / len);
    }

    /** Where the bobber is drawn, from where the hook really floats: nothing unless its fight is shown. */
    public static Vec3 pull(TideFishingHook hook, Player player, float partialTick) {
        if (!on(hook)) return Vec3.ZERO;
        float pos = CatchMinigameOverlay.position();
        float window = Math.max(CatchMinigameOverlay.window(), 0.05f);
        float under = DIP * Mth.clamp(1f - Math.abs(pos) / window, 0f, 1f);
        return across(hook, player).scale(pos * SWING).add(0, -under, 0);
    }

    /** One client tick of a fought hook: lays the ring of ripples and clicks the reel as the bobber comes into it. */
    public static void tick(TideFishingHook hook) {
        if (!on(hook)) {
            inside = false;
            return;
        }
        float ring = Math.max(CatchMinigameOverlay.window() * SWING, LEAST_RING);
        ParticleOptions ripple = switch (CatchMinigameOverlay.medium()) {
            case 1 -> ParticleTypes.SMALL_FLAME;
            case 2 -> ParticleTypes.END_ROD;
            default -> ParticleTypes.FISHING;
        };
        double y = hook.getY() + 0.15;
        for (int i = 0; i < 3; i++) {
            float angle = hook.level().random.nextFloat() * Mth.TWO_PI;
            hook.level().addParticle(ripple, hook.getX() + Mth.cos(angle) * ring, y, hook.getZ() + Mth.sin(angle) * ring,
                    0, 0, 0);
        }
        boolean now = Math.abs(CatchMinigameOverlay.position()) < CatchMinigameOverlay.window();
        if (now && !inside) {
            hook.level().playLocalSound(hook.getX(), hook.getY(), hook.getZ(), TideSoundEvents.FISHING_REEL,
                    SoundSource.NEUTRAL, 0.35f, 1.5f, false);
        }
        inside = now;
    }

    /** How far a fully taut line bows the rod, and how far a fighting fish shakes it, in degrees. */
    public static final float BOW = 3.5f, TREMBLE = 0.6f;

    /** How far the rod in {@code stack} is bowed now, in degrees: by the line's tension, shaking while a fish fights. */
    public static float rodBow(Player player, ItemStack stack, float partialTick) {
        if (!Tide.CLIENT_CONFIG.minigame.worldCues || player != Minecraft.getInstance().player) return 0f;
        if (!TideFishingHookRenderer.isRod(stack)) return 0f;
        TideFishingHook hook = HookAccessor.getHook(player);
        if (hook == null) return 0f;
        float bow = BOW * hook.getLineTension(partialTick);
        if (on(hook)) bow += TREMBLE * Mth.sin((player.tickCount + partialTick) * 1.7f);
        return bow;
    }

    /**
     * {@code fromEye}, the line's start relative to the eye in first person, swung down with the bowed rod. The hand is
     * pitched about the eye by {@code bow} degrees in view space; here the same turn is made about the camera's left
     * axis in world space.
     */
    public static Vec3 bowLine(Vec3 fromEye, float bow) {
        if (bow == 0f) return fromEye;
        Vector3f left = Minecraft.getInstance().gameRenderer.getMainCamera().getLeftVector();
        Vector3f v = new Vector3f((float) fromEye.x, (float) fromEye.y, (float) fromEye.z)
                .rotateAxis(bow * Mth.DEG_TO_RAD, left.x, left.y, left.z);
        return new Vec3(v.x, v.y, v.z);
    }
}
