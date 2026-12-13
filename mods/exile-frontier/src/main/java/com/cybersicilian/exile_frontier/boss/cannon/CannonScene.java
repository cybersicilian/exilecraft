package com.cybersicilian.exile_frontier.boss.cannon;

import com.cybersicilian.exile_core.scene.Scenes;
import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * S4 The Cannon (#3251; {@code docs/score-and-scenes.md}, moment 21; {@code data/exile_frontier/exile/scenes/
 * the_cannon.json}): the scene everyone at the Stellar Cannon sees the first time they watch it fire. The four
 * chargers light one at a time, each with its Reach's bell; the bore lights from the bottom of the world up and the
 * Vigil's dead lift off the crown as ash; the shot; the camera rides the beam up.
 *
 * <p>{@link CannonShot#fire} hands the shot over to {@link #play}. When the scene plays long enough to reach the shot
 * (someone there has not seen it), the scene's own {@code cannon_shot} event fires the beam at its 14th second;
 * otherwise (no scene file, or everyone has seen it) the beam goes up at once, as it did before the scene existed.
 * The world flag, the shot record and {@link StellarCannonFiredEvent} do not wait for the scene.
 *
 * <p>What the scene's end hands on to: {@link #afterShot}. The way into the Dark Realm is the Hollow Star's arena
 * work (#3200); until it registers here, the group stays on the crown under the open rift.
 */
public final class CannonScene {
    public static final ResourceLocation SCENE = id("the_cannon");
    /** The tick of the scene's {@code cannon_shot} event: a view shorter than this never reaches the shot. */
    static final int SHOT_AT = 280;
    /** The bore's lights rise in this many steps, from the pool at the bottom of the world to the muzzle. */
    private static final int BORE_STEPS = 6;
    /** How far below the muzzle the bore's floor lies (the crown walk at 119, the pool's top at -56). */
    private static final int BORE_DEPTH = 175;
    /** The bore's radius, and the crown's where the Vigil knelt. */
    private static final double BORE = 14.5, KNEELING_RING = 17.0;
    /** The four Reaches' bells are the Toll's four notes, D5, A4, G4, D4, as pitches of the one bell. */
    private static final float[] TOLL = {1.587F, 1.189F, 1.059F, 0.794F};

    private static @Nullable BiConsumer<ServerLevel, List<ServerPlayer>> afterShot;

    private CannonScene() {
    }

    /** Registers what the scene file's world events do. Call during setup. */
    public static void init() {
        for (int i = 0; i < CannonKey.values().length; i++) {
            int n = i;
            Scenes.on(id("cannon_charger_" + (i + 1)), (level, anchor, at, audience) -> charger(level, muzzle(anchor), n));
        }
        for (int i = 0; i < BORE_STEPS; i++) {
            int n = i;
            Scenes.on(id("cannon_bore_" + (i + 1)), (level, anchor, at, audience) -> bore(level, muzzle(anchor), n));
        }
        Scenes.on(id("cannon_ash"), (level, anchor, at, audience) -> ash(level, muzzle(anchor)));
        Scenes.on(id("cannon_shot"), (level, anchor, at, audience) -> CannonShot.blast(level, muzzle(anchor)));
    }

    /**
     * What happens to those who watched when the scene ends: the arrival in the Dark Realm (#3200 registers it). It
     * gets the Cannon's level and the watchers still connected. One handler; a second replaces the first.
     */
    public static void afterShot(BiConsumer<ServerLevel, List<ServerPlayer>> handler) {
        afterShot = handler;
    }

    /**
     * Plays S4 to the shot's audience, anchored on the bore's centre and facing whoever fired. Returns true when the
     * scene will fire the beam itself; false when the caller must (nobody is shown the scene as far as the shot).
     */
    static boolean play(ServerLevel level, BlockPos muzzle, ServerPlayer firer, List<ServerPlayer> audience) {
        if (!Scenes.exists(SCENE)) return false;
        Vec3 centre = new Vec3(muzzle.getX() + 0.5, muzzle.getY(), muzzle.getZ() + 0.5);
        float yaw = (float) (Mth.atan2(firer.getZ() - centre.z, firer.getX() - centre.x) * Mth.RAD_TO_DEG) - 90.0F;
        List<ServerPlayer> watching = new ArrayList<>(audience);
        int length = Scenes.play(SCENE, Scenes.Anchor.at(centre, yaw), watching, () -> {
            BiConsumer<ServerLevel, List<ServerPlayer>> next = afterShot;
            if (next != null) next.accept(level, watching.stream().filter(p -> !p.hasDisconnected()).toList());
        });
        return length > SHOT_AT;
    }

    private static BlockPos muzzle(Scenes.Anchor anchor) {
        return BlockPos.containing(anchor.x(), anchor.y(), anchor.z());
    }

    /** The {@code n}th loaded charger lights: its Reach's bell, and light standing up off its cradle. */
    private static void charger(ServerLevel level, BlockPos muzzle, int n) {
        List<Map.Entry<BlockPos, CannonKey>> loaded = new ArrayList<>(
                CannonData.get(level.getServer()).loadedNear(muzzle, CannonChargers.REACH).entrySet());
        loaded.sort(Comparator.comparing(e -> e.getValue().ordinal()));
        if (n >= loaded.size()) return;
        BlockPos cradle = loaded.get(n).getKey();
        float pitch = TOLL[Math.min(loaded.get(n).getValue().ordinal(), TOLL.length - 1)];
        level.playSound(null, cradle, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 6.0F, pitch);
        level.playSound(null, cradle, SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 4.0F, pitch);
        level.sendParticles(ParticleTypes.END_ROD, cradle.getX() + 0.5, cradle.getY() + 1.5, cradle.getZ() + 0.5,
                40, 0.3, 1.5, 0.3, 0.03);
        level.sendParticles(ParticleTypes.FLASH, cradle.getX() + 0.5, cradle.getY() + 1.5, cradle.getZ() + 0.5, 1, 0, 0, 0, 0);
    }

    /** One turn of the bore's lights, counted up from the bottom: a ring of light on its wall and a rising hum. */
    private static void bore(ServerLevel level, BlockPos muzzle, int step) {
        int band = BORE_DEPTH / BORE_STEPS;
        int bottom = muzzle.getY() - BORE_DEPTH + step * band;
        for (int y = bottom; y < bottom + band; y += 4) {
            for (int a = 0; a < 360; a += 20) {
                double x = muzzle.getX() + 0.5 + Math.cos(Math.toRadians(a)) * (BORE - 1);
                double z = muzzle.getZ() + 0.5 + Math.sin(Math.toRadians(a)) * (BORE - 1);
                level.sendParticles(ParticleTypes.END_ROD, x, y, z, 1, 0.2, 1.5, 0.2, 0.01);
            }
        }
        level.playSound(null, muzzle, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 8.0F, 0.5F + step * 0.25F);
    }

    /** The Vigil's dead lift off the Kneeling Ring as ash. */
    private static void ash(ServerLevel level, BlockPos muzzle) {
        for (int a = 0; a < 360; a += 6) {
            double x = muzzle.getX() + 0.5 + Math.cos(Math.toRadians(a)) * KNEELING_RING;
            double z = muzzle.getZ() + 0.5 + Math.sin(Math.toRadians(a)) * KNEELING_RING;
            level.sendParticles(ParticleTypes.WHITE_ASH, x, muzzle.getY() + 1.5, z, 12, 0.6, 1.5, 0.6, 0.02);
            level.sendParticles(ParticleTypes.ASH, x, muzzle.getY() + 3.0, z, 8, 0.6, 2.0, 0.6, 0.02);
        }
        level.playSound(null, muzzle, SoundEvents.SOUL_ESCAPE.value(), SoundSource.BLOCKS, 4.0F, 0.6F);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, path);
    }
}
