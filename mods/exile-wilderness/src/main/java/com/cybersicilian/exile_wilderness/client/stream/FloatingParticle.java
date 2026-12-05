package com.cybersicilian.exile_wilderness.client.stream;

import com.cybersicilian.exile_wilderness.block.StreamWaterBlock;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Optional;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleGroup;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * Something lying on the water: foam, a bubble, a leaf or a twig. It lies flat on the surface and rides the current
 * the way the water under it runs (a stream's stored heading, plain water's own flow), following the surface down a
 * ramp or a one-block step. Where the water ends under it, or falls away, it fades out. It never collides: it reads
 * the water under it every few ticks, and counts against its kind's cap.
 */
public final class FloatingParticle extends TextureSheetParticle {
    /**
     * One floating kind: its life in ticks, its size and how much it grows over that life, how fast it turns (radians a
     * tick), how fast the current carries it (blocks a tick), how opaque it is, whether its sprites play in order over
     * its life, and the cap on how many may exist at once.
     */
    public record Kind(int minLife, int maxLife, float size, float grow, float spin, float pace, float opacity,
                       boolean frames, ParticleGroup cap) {
    }

    /** How often, in ticks, it reads the water under it. */
    private static final int READ_EVERY = 4;
    /** Ticks it fades in over, and at most out over; where the water ends under it, it fades out in FADE_OUT. */
    private static final int FADE_IN = 6;
    private static final int FADE_OUT = 6;
    /** How far over the surface it lies, so the water's top face does not hide it. */
    private static final double LIFT = 0.02;
    /** How much of the way its drift turns to the current's, and its height to the surface's, each tick. */
    private static final double PULL = 0.06;
    private static final double SETTLE = 0.3;
    /** A flowing ramp runs faster than level water. */
    private static final float RAMP_PACE = 1.6F;
    /** The quad's turn, reused: particles render on one thread. */
    private static final Quaternionf FLAT = new Quaternionf();

    private final SpriteSet sprites;
    private final Kind kind;
    private final int phase;
    private final int fade;
    private final float size;
    private final float spin;
    private double surface;
    private double currentX;
    private double currentZ;
    private float pace;

    FloatingParticle(ClientLevel level, double x, double y, double z, double xd, double zd, SpriteSet sprites, Kind kind) {
        super(level, x, y, z);
        this.sprites = sprites;
        this.kind = kind;
        this.xd = xd;
        this.yd = 0;
        this.zd = zd;
        hasPhysics = false;
        lifetime = kind.minLife() + random.nextInt(kind.maxLife() - kind.minLife() + 1);
        fade = Math.max(FADE_OUT, lifetime * 3 / 10);
        size = kind.size() * (0.8F + random.nextFloat() * 0.4F);
        quadSize = size;
        spin = (random.nextFloat() * 2 - 1) * kind.spin();
        roll = oRoll = random.nextFloat() * Mth.TWO_PI;
        phase = random.nextInt(READ_EVERY);
        surface = y;
        if (!readWater()) {
            // Not lifetime = 0: the sprite for an age divides by the lifetime, and a zero there crashes the client.
            remove();
        }
        this.y = yo = surface + LIFT;
        alpha = 0;
        if (kind.frames() && lifetime > 0) { // with no lifetime (nothing to float on) the age frame divides by it
            setSpriteFromAge(sprites);
        } else {
            pickSprite(sprites);
        }
    }

    /** Whether it found water to lie on where it was spawned; a provider drops it if not. */
    boolean afloat() {
        return isAlive();
    }

    /** Tints it (a leaf takes the foliage's colour), as 0xRRGGBB. */
    void tint(int rgb) {
        setColor((rgb >> 16 & 255) / 255F, (rgb >> 8 & 255) / 255F, (rgb & 255) / 255F);
    }

    @Override
    public void tick() {
        xo = x;
        yo = y;
        zo = z;
        oRoll = roll;
        if (age++ >= lifetime) {
            remove();
            return;
        }
        if ((age + phase) % READ_EVERY == 0 && !readWater()) {
            lifetime = Math.min(lifetime, age + FADE_OUT);
        }
        double speed = kind.pace() * pace;
        xd += (currentX * speed - xd) * PULL;
        zd += (currentZ * speed - zd) * PULL;
        x += xd;
        z += zd;
        y += (surface + LIFT - y) * SETTLE;
        roll += spin;
        quadSize = size * (1 + kind.grow() * age / lifetime);
        alpha = kind.opacity() * Math.min(1F, (float) age / FADE_IN) * Math.min(1F, (float) (lifetime - age) / fade);
        if (kind.frames()) {
            setSpriteFromAge(sprites);
        }
    }

    /**
     * Reads the water under it: its surface, and which way and how fast it runs. False where there is none within a
     * block below, or it falls away.
     */
    private boolean readWater() {
        BlockPos pos = BlockPos.containing(x, y - LIFT - 0.05, z);
        BlockState state = level.getBlockState(pos);
        if (!state.getFluidState().is(FluidTags.WATER)) {
            pos = pos.below();
            state = level.getBlockState(pos);
        }
        FluidState fluid = state.getFluidState();
        if (!fluid.is(FluidTags.WATER) || StreamEffects.falling(fluid)) {
            return false;
        }
        surface = pos.getY() + fluid.getHeight(level, pos);
        Vec3 flow = state.getBlock() instanceof StreamWaterBlock ? StreamWaterBlock.flow(state) : fluid.getFlow(level, pos);
        currentX = flow.x;
        currentZ = flow.z;
        pace = fluid.isSource() ? 1F : RAMP_PACE;
        return true;
    }

    /** Lies flat, its face toward whichever side of the water the camera is on, turned by its spin. */
    @Override
    public void render(VertexConsumer buffer, Camera camera, float partialTicks) {
        boolean below = camera.getPosition().y < Mth.lerp(partialTicks, yo, y);
        FLAT.rotationY(Mth.lerp(partialTicks, oRoll, roll)).rotateX(below ? Mth.HALF_PI : -Mth.HALF_PI);
        renderRotatedQuad(buffer, camera, FLAT, partialTicks);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Override
    public Optional<ParticleGroup> getParticleGroup() {
        return Optional.of(kind.cap());
    }
}
