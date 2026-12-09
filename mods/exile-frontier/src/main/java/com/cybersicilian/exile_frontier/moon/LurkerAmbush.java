package com.cybersicilian.exile_frontier.moon;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Mare Lurker's verb (#2654): <b>ambush from below</b>. Buried, it feels for anyone within {@link #SENSE} who has
 * stood still {@link #STILL} ticks. Then a ring of dust trembles round that spot for {@link #TREMBLE} ticks (the tell:
 * the ring and a low rumble), and it bursts up through the ring. Whoever is still in the ring takes its burst (half
 * with its maw destroyed) and is tossed up; whoever moved off is missed. It stays up {@link #UP} ticks, fighting where
 * it stands, then sinks for {@link #SINK} ticks and is gone under the dust again, a few blocks off.
 */
final class LurkerAmbush {
    static final int STILL = 40, TREMBLE = 20, UP = 120, SINK = 20;
    static final double SENSE = 10.0, RING = 1.6, STIR = 0.05, BURST = 1.5, TOSS = 0.7, ROAM = 6.0;

    private enum Phase { BURIED, TREMBLE, UP, SINK }

    private final LurkerEntity lurker;
    private Phase phase = Phase.BURIED;
    private int ticks;
    private Vec3 spot = Vec3.ZERO;
    private final Map<UUID, Vec3> last = new HashMap<>();
    private final Map<UUID, Integer> still = new HashMap<>();

    LurkerAmbush(LurkerEntity lurker) {
        this.lurker = lurker;
    }

    void tick(ServerLevel level) {
        switch (phase) {
            case BURIED -> feel(level);
            case TREMBLE -> {
                ringTell(level);
                if (--ticks <= 0) burst(level);
            }
            case UP -> {
                if (--ticks <= 0) sink();
            }
            case SINK -> {
                level.sendParticles(dust(), lurker.getX(), lurker.getY() + 0.2, lurker.getZ(), 6, 0.6, 0.1, 0.6, 0.02);
                if (--ticks <= 0) bury(level);
            }
        }
    }

    /** Buried: counts how long each player near has stood still, and trembles under the first one still enough. */
    private void feel(ServerLevel level) {
        Set<UUID> near = new HashSet<>();
        for (Player p : level.getEntitiesOfClass(Player.class, lurker.getBoundingBox().inflate(SENSE, 4.0, SENSE),
                p -> p.isAlive() && !p.isSpectator() && !p.getAbilities().invulnerable)) {
            UUID id = p.getUUID();
            near.add(id);
            Vec3 was = last.put(id, p.position());
            boolean stirred = was == null || Math.hypot(p.getX() - was.x, p.getZ() - was.z) > STIR;
            int n = stirred ? 0 : still.merge(id, 1, Integer::sum);
            if (stirred) still.remove(id);
            if (n >= STILL) {
                tremble(p.position());
                return;
            }
        }
        last.keySet().retainAll(near);
        still.keySet().retainAll(near);
    }

    /** The tell: the ring trembles round {@code at} for {@link #TREMBLE} ticks. Also the GameTests' way in. */
    void tremble(Vec3 at) {
        spot = at;
        phase = Phase.TREMBLE;
        ticks = TREMBLE;
        last.clear();
        still.clear();
        lurker.tell();
        lurker.level().playSound(null, BlockPos.containing(at), SoundEvents.WARDEN_DIG, lurker.getSoundSource(), 1.0F, 0.6F);
    }

    private void ringTell(ServerLevel level) {
        int points = 12;
        for (int i = 0; i < points; i++) {
            double a = Math.PI * 2.0 * (i + ticks * 0.3) / points;
            level.sendParticles(dust(), spot.x + Math.cos(a) * RING, spot.y + 0.05, spot.z + Math.sin(a) * RING,
                    1, 0.05, 0.05, 0.05, 0.02);
        }
    }

    /** The burst: up through the ring, striking whoever is still in it. */
    private void burst(ServerLevel level) {
        lurker.moveTo(spot.x, spot.y, spot.z, lurker.getYRot(), 0.0F);
        lurker.setBuried(false);
        lurker.act();
        lurker.playSound(SoundEvents.RAVAGER_ROAR, 1.5F, 0.7F);
        level.sendParticles(dust(), spot.x, spot.y + 0.5, spot.z, 50, RING * 0.6, 0.6, RING * 0.6, 0.15);
        float weight = (float) (lurker.broken(MoonParts.MAW) ? BURST / 2.0 : BURST);
        for (Player p : level.getEntitiesOfClass(Player.class, lurker.getBoundingBox().inflate(RING, 1.0, RING),
                p -> p.isAlive() && !p.isSpectator() && Math.hypot(p.getX() - spot.x, p.getZ() - spot.z) <= RING)) {
            if (!lurker.strike(p, weight)) continue;
            p.setDeltaMovement(p.getDeltaMovement().x, TOSS, p.getDeltaMovement().z);
            p.hasImpulse = true;
            p.hurtMarked = true;
        }
        phase = Phase.UP;
        ticks = UP;
    }

    private void sink() {
        phase = Phase.SINK;
        ticks = SINK;
        lurker.tell();
        lurker.playSound(SoundEvents.WARDEN_DIG, 1.0F, 0.8F);
    }

    /** Gone under the dust, a few blocks off. */
    private void bury(ServerLevel level) {
        lurker.setBuried(true);
        lurker.setTarget(null);
        double a = lurker.getRandom().nextDouble() * Math.PI * 2.0, r = lurker.getRandom().nextDouble() * ROAM;
        int x = (int) Math.floor(lurker.getX() + Math.cos(a) * r), z = (int) Math.floor(lurker.getZ() + Math.sin(a) * r);
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        if (Math.abs(y - lurker.getY()) <= 3) lurker.moveTo(x + 0.5, y, z + 0.5, lurker.getYRot(), 0.0F);
        phase = Phase.BURIED;
    }

    private static BlockParticleOption dust() {
        return new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GRAY_CONCRETE_POWDER.defaultBlockState());
    }

    /** GameTests: where it trembles, and what it is doing. */
    boolean trembling() {
        return phase == Phase.TREMBLE;
    }

    boolean up() {
        return phase == Phase.UP;
    }

    @Nullable Vec3 spot() {
        return phase == Phase.BURIED ? null : spot;
    }
}
