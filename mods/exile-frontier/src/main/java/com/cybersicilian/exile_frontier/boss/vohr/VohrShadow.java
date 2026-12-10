package com.cybersicilian.exile_frontier.boss.vohr;

import com.cybersicilian.exile_frontier.boss.GroundLane;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * Vohr Ym Terat's shadow, the fight's verb (docs/bosses/24-vohr-ym-terat.md § Attacks, "Her shadow"): a lane on the
 * floor {@link #HALF_WIDTH} either side of a line from her feet away from the <b>key light</b>, the light within
 * {@link #REACH} blocks brightest by its light over the square of its distance. A placed light counts from
 * {@link #KEY_MIN}, a light held in either hand from {@link #HELD_MIN}, where it is held, so a player who carries a torch
 * round her turns her shadow with them. The lane is {@link #LENGTH} blocks long, shorter as the light climbs over her
 * head (her height over its height above hers, as a real shadow); with no light near, she points it at her target.
 * The reap comes down along it; in the second act the two brightest lights cast two.
 */
final class VohrShadow {
    /** Lights this near can cast her shadow. */
    static final double REACH = 16.0;
    /** A placed light's least brightness to count; a held one's. */
    static final int KEY_MIN = 12, HELD_MIN = 10;
    /** The lane: half its width, its longest length, and her height as the shadow casts it, in blocks. */
    static final double HALF_WIDTH = 1.5, LENGTH = 12.0, HEIGHT = 6.0;
    /** Two lights nearer each other than this cast one shadow. */
    private static final double APART = 2.5;
    /** Ticks between scans of the stage for placed lights. */
    private static final int SCAN_EVERY = 20;
    /** Lights out: every light this near dies; brightness from which a block counts as a light. */
    static final double SNUFF_RADIUS = 14.0;
    private static final int SNUFF_MIN = 6;
    /** In the dark a player is lit by a held light or by block light this bright where they stand. */
    static final int LIT_AT = 11;

    /** Her own particles (boss_particles/vohr_ym_terat.json): ink, mote, glint, reap, ash, pall, fare, gilt, snuff. */
    static final BossParticles.Set FX = BossParticles.of("vohr_ym_terat");
    /** A reap's tell draws its lane in {@link #TELL}; at rest her shadow sheds her own motes ({@code mote}). */
    static final ParticleOptions TELL = new DustParticleOptions(new Vector3f(0.03F, 0.0F, 0.06F), 2.2F);

    /** A light that casts her shadow: where it is, how bright, and its block if it is placed (null held). */
    record Light(Vec3 at, int level, @Nullable BlockPos block) {
    }

    /** One shadow lane, from her feet to its tip, on the ground. */
    record Lane(Vec3 from, Vec3 to) {
        boolean contains(Vec3 p) {
            double lx = to.x - from.x, lz = to.z - from.z;
            double len2 = lx * lx + lz * lz;
            if (len2 < 1.0E-6) return false;
            double t = ((p.x - from.x) * lx + (p.z - from.z) * lz) / len2;
            if (t < 0.0 || t > 1.0) return false;
            double cx = from.x + lx * t - p.x, cz = from.z + lz * t - p.z;
            return cx * cx + cz * cz <= HALF_WIDTH * HALF_WIDTH && Math.abs(p.y - from.y) < 4.0;
        }

        float yaw() {
            return (float) (Mth.atan2(to.z - from.z, to.x - from.x) * Mth.RAD_TO_DEG) - 90.0F;
        }

        GroundLane tell() {
            return new GroundLane(from, to, HALF_WIDTH, TELL);
        }
    }

    private final VohrYmTeratEntity her;
    private final List<BlockPos> placed = new ArrayList<>();
    private int scanIn;

    VohrShadow(VohrYmTeratEntity her) {
        this.her = her;
    }

    /** Server, every tick: rescans the stage for placed lights now and then. */
    void tick(ServerLevel level) {
        if (--scanIn <= 0) {
            scanIn = SCAN_EVERY;
            scan(level);
        }
    }

    private void scan(ServerLevel level) {
        placed.clear();
        BlockPos feet = her.blockPosition();
        int r = (int) REACH;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dy = -4; dy <= 12; dy++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    pos.set(feet.getX() + dx, feet.getY() + dy, feet.getZ() + dz);
                    if (level.getBlockState(pos).getLightEmission(level, pos) >= KEY_MIN) placed.add(pos.immutable());
                }
            }
        }
    }

    /** The light a held stack gives: its block's, for a torch, lantern or any other light that is a block. */
    static int held(ItemStack stack) {
        return stack.getItem() instanceof BlockItem item ? item.getBlock().defaultBlockState().getLightEmission() : 0;
    }

    static int heldBy(Player p) {
        return Math.max(held(p.getItemInHand(InteractionHand.MAIN_HAND)), held(p.getItemInHand(InteractionHand.OFF_HAND)));
    }

    /** Whether {@code p} stands in light: a light in hand, or a burning light near enough to light where they stand. */
    static boolean lit(ServerLevel level, Player p) {
        return heldBy(p) >= HELD_MIN || level.getBrightness(LightLayer.BLOCK, BlockPos.containing(p.getEyePosition())) >= LIT_AT;
    }

    /** The lights that cast her shadow now, brightest by light over distance squared first. */
    List<Light> lights(ServerLevel level) {
        List<Light> out = new ArrayList<>();
        for (BlockPos pos : placed) {
            int light = level.getBlockState(pos).getLightEmission(level, pos);
            if (light >= KEY_MIN) out.add(new Light(Vec3.atCenterOf(pos), light, pos)); // broken since the scan: gone
        }
        for (Player p : level.getEntitiesOfClass(Player.class, her.getBoundingBox().inflate(REACH),
                p -> p.isAlive() && !p.isSpectator())) {
            int light = heldBy(p);
            if (light >= HELD_MIN) out.add(new Light(p.getEyePosition().subtract(0, 0.6, 0), light, null));
        }
        Vec3 centre = her.position().add(0, HEIGHT / 2, 0);
        out.removeIf(l -> l.at.distanceToSqr(centre) > REACH * REACH);
        out.sort(Comparator.comparingDouble((Light l) -> -l.level / Math.max(1.0, l.at.distanceToSqr(centre))));
        return out;
    }

    /**
     * Her shadows now: one from each of the {@code count} brightest lights (lights nearer than {@link #APART} cast
     * one); in the dark, or short of lights, the rest point at the nearest players, the first at {@code target}.
     */
    List<Lane> lanes(ServerLevel level, int count, @Nullable LivingEntity target) {
        List<Lane> out = new ArrayList<>();
        List<Vec3> used = new ArrayList<>();
        for (Light l : lights(level)) {
            if (out.size() >= count) break;
            if (used.stream().anyMatch(u -> u.distanceToSqr(l.at) < APART * APART)) continue;
            used.add(l.at);
            out.add(from(l));
        }
        List<LivingEntity> marks = new ArrayList<>();
        if (target != null) marks.add(target);
        level.getEntitiesOfClass(Player.class, her.getBoundingBox().inflate(LENGTH + 4), p -> p.isAlive() && !p.isSpectator())
                .stream().sorted(Comparator.comparingDouble(her::distanceToSqr)).forEach(p -> {
                    if (!marks.contains(p)) marks.add(p);
                });
        for (LivingEntity m : marks) {
            if (out.size() >= count) break;
            out.add(toward(m.position()));
        }
        if (out.isEmpty()) out.add(toward(her.position().add(Vec3.directionFromRotation(0.0F, her.getYRot()))));
        return out;
    }

    /** The lane a light at {@code l} casts: away from it, shorter the higher it stands over her. */
    private Lane from(Light l) {
        Vec3 feet = her.position();
        double dx = feet.x - l.at.x, dz = feet.z - l.at.z, d = Math.sqrt(dx * dx + dz * dz);
        Vec3 dir = d < 0.3 ? Vec3.directionFromRotation(0.0F, her.getYRot()) : new Vec3(dx / d, 0, dz / d);
        double h = l.at.y - feet.y;
        double length = h > HEIGHT ? Mth.clamp(HEIGHT * d / (h - HEIGHT), 1.5, LENGTH) : LENGTH;
        return new Lane(feet, feet.add(dir.scale(length)));
    }

    private Lane toward(Vec3 at) {
        Vec3 feet = her.position();
        Vec3 run = new Vec3(at.x - feet.x, 0, at.z - feet.z);
        Vec3 dir = run.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0.0F, her.getYRot()) : run.normalize();
        return new Lane(feet, feet.add(dir.scale(LENGTH)));
    }

    /** Draws {@code lanes} in faint motes: her shadow is on the floor the whole fight. */
    static void draw(ServerLevel level, List<Lane> lanes, ParticleOptions particle, double step) {
        for (Lane lane : lanes) {
            Vec3 run = lane.to.subtract(lane.from);
            double length = run.horizontalDistance();
            if (length < 1.0E-3) continue;
            Vec3 along = run.scale(1.0 / length), side = new Vec3(-along.z, 0, along.x);
            for (double d = 1.0; d <= length; d += step) {
                double w = HALF_WIDTH * (1.0 - 0.35 * d / length); // it narrows to its tip
                for (double s : new double[] {-w, 0.0, w}) {
                    Vec3 p = lane.from.add(along.scale(d)).add(side.scale(s));
                    level.sendParticles(particle, p.x, p.y + 0.08, p.z, 1, 0.05, 0.0, 0.05, 0.0);
                }
            }
        }
    }

    /**
     * Lights out: every light within {@link #SNUFF_RADIUS} dies. A light that can be put out (a candle, a campfire, a
     * furnace) goes out; any other loose light (a torch, a lantern, glowstone) falls as its item, to be put back up;
     * fluids and lights with a block entity (a beacon) are left. Returns how many died.
     */
    int snuff(ServerLevel level) {
        int dead = 0;
        BlockPos feet = her.blockPosition();
        int r = (int) SNUFF_RADIUS;
        for (BlockPos pos : BlockPos.betweenClosed(feet.offset(-r, -r, -r), feet.offset(r, r, r))) {
            if (pos.distSqr(feet) <= SNUFF_RADIUS * SNUFF_RADIUS && kill(level, pos)) dead++;
        }
        BossSound.play(level, her.position(), "entity.vohr_ym_terat.gutter", 4.0F, 0.5F);
        placed.clear();
        scanIn = SCAN_EVERY;
        return dead;
    }

    /**
     * Hollow's counter: the key light dies, as lights out kills one, if it stands placed; a light carried in hand is
     * beyond her (the group's answer is a second light, or one carried). Her shadow then falls from the next light.
     * True if one died.
     */
    boolean snuffKey(ServerLevel level) {
        List<Light> lights = lights(level);
        BlockPos key = lights.isEmpty() ? null : lights.get(0).block();
        if (key == null || !kill(level, key)) return false;
        BossSound.play(level, Vec3.atCenterOf(key), "entity.vohr_ym_terat.snuff", 2.0F, 0.8F);
        placed.remove(key);
        return true;
    }

    /** One light dies: put out if it can be, else dropped as its item; a fluid or a block entity's light is left. */
    private static boolean kill(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getLightEmission(level, pos) < SNUFF_MIN || !state.getFluidState().isEmpty()) return false;
        if (state.hasProperty(BlockStateProperties.LIT)) {
            level.setBlock(pos, state.setValue(BlockStateProperties.LIT, false), 3);
        } else if (level.getBlockEntity(pos) == null && state.getDestroySpeed(level, pos) >= 0.0F) {
            level.destroyBlock(pos, true);
        } else {
            return false;
        }
        level.sendParticles(FX.get("snuff"), pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 4, 0.15, 0.15, 0.15, 0.01);
        return true;
    }
}
