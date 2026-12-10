package com.cybersicilian.exile.compat.aether;

import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * What the Slider's fight shows and sounds (#732): the lit seam, the slide's lane and grind, the bite and the clang,
 * the cracks and the flinch, the Compactor's hum. All in the world, seen and heard by everyone in the hall, never as
 * text: the clang replaces the jar's chat line ("Perhaps I need to attack it with a Pickaxe?"). Our own sounds
 * ({@code exile_compat:entity.slider.*} in the plan) stand in as vanilla ones until they are made.
 */
final class SliderCues {
    private static final DustParticleOptions SEAM = new DustParticleOptions(new Vector3f(1f, 0.72f, 0.3f), 1.1f);
    private static final DustParticleOptions GRIT = new DustParticleOptions(new Vector3f(0.62f, 0.58f, 0.5f), 1.4f);

    private SliderCues() {}

    /** It wakes: lifts with a grinding drone, grit off every face. */
    static void arrive(ServerLevel level, Mob s) {
        sound(level, s.position(), SoundEvents.GRINDSTONE_USE, 2.5f, 0.5f);
        AABB b = s.getBoundingBox();
        level.sendParticles(GRIT, b.getCenter().x, b.minY + 0.2, b.getCenter().z, 40, b.getXsize() / 2, 0.1,
                b.getZsize() / 2, 0);
    }

    /** The slide's wind-up grind: once as the tell starts, a fourth higher halfway. */
    static void grind(ServerLevel level, Mob s, float rise) {
        sound(level, s.position(), SoundEvents.GRINDSTONE_USE, 2f, 0.6f * rise);
        AABB b = s.getBoundingBox();
        level.sendParticles(GRIT, b.getCenter().x, b.minY + 0.1, b.getCenter().z, 12, b.getXsize() / 2, 0.05,
                b.getZsize() / 2, 0);
    }

    /** The 3-wide lane from its front face to the wall; locked, a dust burst on the wall where it will hit. */
    static void lane(ServerLevel level, Mob s, Direction dir, double reach, boolean locked) {
        AABB b = s.getBoundingBox();
        Vec3 step = new Vec3(dir.getStepX(), 0, dir.getStepZ());
        Vec3 front = new Vec3(b.getCenter().x + step.x * b.getXsize() / 2, b.minY, b.getCenter().z + step.z * b.getZsize() / 2);
        QueenCues.lane(level, front, step, b.minY, SliderFight.LANE_WIDTH, reach, locked);
        if (locked) {
            Vec3 wall = front.add(step.scale(reach));
            level.sendParticles(GRIT, wall.x, wall.y + 1, wall.z, 6, Math.abs(step.z) * 1.2, 0.6, Math.abs(step.x) * 1.2, 0);
        }
    }

    /** The seam, lit down the middle of one side face. */
    static void seam(ServerLevel level, Mob s, Direction face) {
        AABB b = s.getBoundingBox();
        Vec3 c = b.getCenter();
        double x = c.x + face.getStepX() * (b.getXsize() / 2 + 0.06), z = c.z + face.getStepZ() * (b.getZsize() / 2 + 0.06);
        for (double y = b.minY + 0.2; y < b.maxY - 0.1; y += 0.45) level.sendParticles(SEAM, x, y, z, 1, 0, 0, 0, 0);
    }

    /** A pick on the seam: a clean chisel bite. */
    static void bite(ServerLevel level, Mob s, Direction face) {
        Vec3 at = facePoint(s, face);
        level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 10, 0.15, 0.4, 0.15, 0.2);
        sound(level, at, SoundEvents.STONE_BREAK, 1.2f, 1.35f);
    }

    /** Anything else: a dead ring and sparks where it struck. */
    static void clang(ServerLevel level, Mob s, Vec3 from) {
        AABB b = s.getBoundingBox();
        Vec3 c = b.getCenter();
        Vec3 out = new Vec3(from.x - c.x, 0, from.z - c.z);
        Vec3 at = out.lengthSqr() < 1.0E-4 ? new Vec3(c.x, b.maxY, c.z)
                : c.add(out.normalize().scale(b.getXsize() / 2 + 0.1)).add(0, Math.min(from.y + 1, b.maxY) - c.y, 0);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 8, 0.1, 0.1, 0.1, 0.25);
        sound(level, at, SoundEvents.ANVIL_LAND, 0.5f, 1.9f);
    }

    /** A crack goes into a face; deeper by the crack. */
    static void crack(ServerLevel level, Mob s, Direction face, int cracks) {
        Vec3 at = facePoint(s, face);
        level.sendParticles(GRIT, at.x, at.y, at.z, 4 * cracks, 0.1, 0.5, 0.1, 0);
        sound(level, at, SoundEvents.STONE_HIT, 1.5f, 0.7f + 0.1f * cracks);
    }

    /** A face cracks through: it judders still. */
    static void flinch(ServerLevel level, Mob s) {
        AABB b = s.getBoundingBox();
        level.sendParticles(GRIT, b.getCenter().x, b.getCenter().y, b.getCenter().z, 50, b.getXsize() / 2, b.getYsize() / 2,
                b.getZsize() / 2, 0);
        sound(level, s.position(), SoundEvents.GLASS_BREAK, 1.6f, 0.5f);
    }

    /** A quarter health: the Compactor starts, a hum an octave down. */
    static void compactor(ServerLevel level, Mob s) {
        sound(level, s.position(), SoundEvents.BEACON_DEACTIVATE, 3f, 0.5f);
        sound(level, s.position(), SoundEvents.GRINDSTONE_USE, 3f, 0.3f);
    }

    /** A wall slides a block in. */
    static void wallMoved(ServerLevel level, Vec3 at) {
        sound(level, at, SoundEvents.PISTON_EXTEND, 3f, 0.5f);
        sound(level, at, SoundEvents.DEEPSLATE_BREAK, 2.5f, 0.6f);
    }

    /** The wall's tell: a long low scrape. */
    static void wallGrind(ServerLevel level, Vec3 at) {
        sound(level, at, SoundEvents.GRINDSTONE_USE, 2.5f, 0.4f);
    }

    /** Someone caught between a moving wall and the Slider pops up on top of it. */
    static void pinned(ServerLevel level, Entity e) {
        level.sendParticles(GRIT, e.getX(), e.getY() + 0.5, e.getZ(), 20, 0.3, 0.3, 0.3, 0);
        sound(level, e.position(), SoundEvents.ANVIL_LAND, 1f, 0.6f);
    }

    private static Vec3 facePoint(Mob s, Direction face) {
        AABB b = s.getBoundingBox();
        Vec3 c = b.getCenter();
        return new Vec3(c.x + face.getStepX() * (b.getXsize() / 2 + 0.1), c.y, c.z + face.getStepZ() * (b.getZsize() / 2 + 0.1));
    }

    static void sound(ServerLevel level, Vec3 at, SoundEvent event, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, event, SoundSource.HOSTILE, volume, pitch);
    }
}
