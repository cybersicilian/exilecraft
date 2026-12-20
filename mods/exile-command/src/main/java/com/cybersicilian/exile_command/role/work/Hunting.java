package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.district.Districts;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A hunting ground's work as the world shows it (docs/townsfolk-jobs.md § Hunting ground, #3614). It is painted over
 * wild land and never fenced: the game on it is whatever wanders there. A hunter stalks to bowshot of one head, draws,
 * and looses; a hit kills it, and the hunter gathers what it drops into the ground's out crate (else leaves it for the
 * haulers). Aim comes with the trade: a new hunter misses half their shots, and a miss startles the animal.
 *
 * <p>The ground is never emptied. Of each kind of animal the hunter leaves {@link #KEEP} grown head (a breeding pair),
 * and never shoots young, tamed, named or leashed animals, or one standing on a pasture.
 */
final class Hunting {
    /** Grown head of a kind left on the ground. */
    static final int KEEP = 2;
    /** Ticks a hunter holds the draw, the fewest, and the ticks each level takes off. */
    static final int DRAW = 50, FASTEST = 20;
    /** A shot's chance to hit at level 1 and what each level adds, in percent. */
    static final int AIM = 50, AIM_PER_LEVEL = 1;
    /** How far a hunter shoots, and how far round the fall they gather. */
    static final double SHOT = 14, GATHER = 4;
    /** Ticks after the kill before the drops are picked up. */
    static final int SETTLE = 10;

    private Hunting() {}

    /** The grown wild game standing on the ground. */
    static List<Animal> game(ServerLevel level, Districts.District ground) {
        int[] b = Mining.box(ground);
        int y = Farming.spot(level, (b[0] + b[2]) / 2, (b[1] + b[3]) / 2).getY();
        AABB box = new AABB(b[0], y - 24, b[1], b[2] + 1, y + 24, b[3] + 1);
        return level.getEntitiesOfClass(Animal.class, box, a -> a.isAlive() && !a.isBaby() && !a.hasCustomName() && !a.isLeashed()
                && !a.isVehicle() && !a.isPassenger() && !(a instanceof TamableAnimal t && t.isTame())
                && ground.cells.contains(a.getBlockX(), a.getBlockZ()));
    }

    /** How many head the hunters may take today: every grown animal past its kind's {@link #KEEP}. */
    static long spare(ServerLevel level, Districts.District ground) {
        Map<EntityType<?>, Integer> byKind = new HashMap<>();
        for (Animal a : game(level, ground)) byKind.merge(a.getType(), 1, Integer::sum);
        long spare = 0;
        for (int n : byKind.values()) spare += Math.max(0, n - KEEP);
        return spare;
    }

    /** The next shot for a hunter at {@code from}: the nearest head of a kind with more than a pair; empty with none. */
    static Optional<DistrictJob> next(ServerLevel level, Districts.District ground, int tradeLevel, BlockPos from) {
        Map<EntityType<?>, Integer> byKind = new HashMap<>();
        List<Animal> game = game(level, ground);
        for (Animal a : game) byKind.merge(a.getType(), 1, Integer::sum);
        Animal best = null;
        for (Animal a : game) {
            if (byKind.get(a.getType()) <= KEEP) continue;
            if (best == null || a.distanceToSqr(Vec3.atCenterOf(from)) < best.distanceToSqr(Vec3.atCenterOf(from))) best = a;
        }
        return best == null ? Optional.empty() : Optional.of(new Shot(ground, best, tradeLevel));
    }

    /** One head: stalk, draw, loose, gather. */
    static final class Shot extends DistrictJob {
        private final Districts.District ground;
        private final Animal quarry;
        private final int level;
        private int draw;
        private BlockPos fell;
        private int settle;

        Shot(Districts.District ground, Animal quarry, int level) {
            this.ground = ground;
            this.quarry = quarry;
            this.level = level;
            this.draw = Math.max(FASTEST, DRAW - level);
        }

        /** The quarry while it lives (the goal's range is the bowshot), then where it fell. */
        @Override
        BlockPos at() {
            return fell != null ? fell : quarry.blockPosition();
        }

        @Override
        Stroke stroke(ServerLevel world, PathfinderMob hand) {
            if (fell != null) return gather(world, hand);
            if (!quarry.isAlive() || !ground.cells.contains(quarry.getBlockX(), quarry.getBlockZ())) return Stroke.NONE;   // it left the ground, or another took it
            hand.getLookControl().setLookAt(quarry, 30, 30);
            if (hand.distanceToSqr(quarry) > SHOT * SHOT || !hand.hasLineOfSight(quarry)) {
                draw = Math.max(FASTEST, DRAW - level);    // lost the shot: stalk nearer and draw again
                return hand.distanceToSqr(quarry) > SHOT * SHOT ? Stroke.WALK : close(hand);
            }
            hand.getNavigation().stop();                   // stand still to shoot
            if (--draw > 0) {
                if (draw == 15) world.playSound(null, hand.blockPosition(), SoundEvents.CROSSBOW_LOADING_MIDDLE.value(), SoundSource.NEUTRAL, 0.4f, 0.8f);
                return Stroke.WALK;
            }
            // Another hunter may already have taken this kind's last spare head during the draw.
            List<Animal> here = game(world, ground);
            if (!here.contains(quarry) || here.stream().filter(a -> a.getType() == quarry.getType()).count() <= KEEP)
                return Stroke.NONE;
            world.playSound(null, hand.blockPosition(), SoundEvents.ARROW_SHOOT, SoundSource.NEUTRAL, 0.8f, 1.1f);
            Vec3 from = hand.getEyePosition(), to = quarry.getBoundingBox().getCenter();
            for (int i = 1; i <= 6; i++) {                 // the arrow's line
                Vec3 p = from.lerp(to, i / 7.0);
                world.sendParticles(ParticleTypes.CRIT, p.x, p.y, p.z, 1, 0, 0, 0, 0);
            }
            if (world.random.nextInt(100) >= Math.min(95, AIM + AIM_PER_LEVEL * level)) {
                world.playSound(null, quarry.blockPosition(), SoundEvents.ARROW_HIT, SoundSource.NEUTRAL, 0.5f, 0.7f);
                quarry.setLastHurtByMob(hand);             // a miss startles it: it bolts as if struck
                draw = Math.max(FASTEST, DRAW - level);
                return Stroke.MORE;                        // an arrow spent, the bow worn, the trade trained
            }
            BlockPos hit = quarry.blockPosition();
            if (!quarry.hurt(world.damageSources().mobAttack(hand), Float.MAX_VALUE) || quarry.isAlive()) {
                draw = Math.max(FASTEST, DRAW - level);
                return Stroke.MORE;
            }
            fell = hit;
            settle = SETTLE;
            units++;
            return Stroke.MORE;
        }

        /** No clear line though in range: step toward it. Walking on is no stroke. */
        private Stroke close(PathfinderMob hand) {
            hand.getNavigation().moveTo(quarry, 1.0);
            return Stroke.WALK;
        }

        /** At the fall: what the animal dropped goes to the ground's out crate. */
        private Stroke gather(ServerLevel world, PathfinderMob hand) {
            if (hand.distanceToSqr(Vec3.atCenterOf(fell)) > 3 * 3) {
                hand.getNavigation().moveTo(fell.getX() + 0.5, fell.getY(), fell.getZ() + 0.5, 1.0);
                return Stroke.WALK;
            }
            if (--settle > 0) return Stroke.WALK;
            Optional<BlockPos> out = DistrictStock.outCrate(world, ground);
            List<ItemEntity> drops = new ArrayList<>(world.getEntitiesOfClass(ItemEntity.class, new AABB(fell).inflate(GATHER),
                    e -> e.isAlive() && e.getAge() < 200));
            for (ItemEntity e : drops) {
                made(e.getItem());
                DistrictStock.output(world, out, fell, e.getItem().copy());
                e.discard();
            }
            return Stroke.LAST;
        }
    }
}
