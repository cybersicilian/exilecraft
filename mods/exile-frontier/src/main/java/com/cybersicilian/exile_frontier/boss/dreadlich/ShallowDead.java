package com.cybersicilian.exile_frontier.boss.dreadlich;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Raise the Shallow (docs/bosses/28-dread-lich.md § Phase 1, § Adds; #3106): the dead of two open graves climb out as
 * skeletons, at most {@link #CAP} standing. Each belongs to its grave: shutting that lid draws its dead back in. Their
 * blows on him count for nothing, and they drop nothing. Gone with his staff, and all of them with him.
 *
 * <p>A raised skeleton carries its grave in its persistent data ({@link #GRAVE}), so a reload finds them again by a
 * look round the court rather than a saved list.
 */
final class ShallowDead {
    static final int CAP = 6, PER_RAISE = 2;
    static final String GRAVE = "exile_frontier.lich_grave";

    private final DreadLichEntity lich;

    ShallowDead(DreadLichEntity lich) {
        this.lich = lich;
    }

    /** Whether {@code e} is one of the dead he raised. */
    static boolean ours(@org.jetbrains.annotations.Nullable Entity e) {
        return e instanceof Skeleton s && s.getPersistentData().contains(GRAVE);
    }

    List<Skeleton> standing(ServerLevel level) {
        return level.getEntitiesOfClass(Skeleton.class, lich.getBoundingBox().inflate(DreadLichEntity.PRESENT, 12.0,
                DreadLichEntity.PRESENT), s -> s.isAlive() && ours(s));
    }

    /** Room for more, and an open grave for them to climb out of. */
    boolean can(ServerLevel level, GraveSet graves) {
        return graves.anyOpen() && standing(level).size() + PER_RAISE <= CAP;
    }

    /** The raise lands: the dead of up to two open graves (nearest the players first) climb out. */
    void raise(ServerLevel level, GraveSet graves) {
        List<Integer> open = new ArrayList<>();
        for (int g = 0; g < graves.size(); g++) if (graves.open(g)) open.add(g);
        List<Player> players = lich.players(DreadLichEntity.PRESENT);
        open.sort((a, b) -> Double.compare(nearest(graves.at(a), players), nearest(graves.at(b), players)));
        int room = CAP - standing(level).size();
        for (int i = 0; i < Math.min(PER_RAISE, Math.min(room, open.size())); i++) climbOut(level, graves, open.get(i));
    }

    private static double nearest(Vec3 at, List<Player> players) {
        double best = Double.MAX_VALUE;
        for (Player p : players) best = Math.min(best, p.distanceToSqr(at));
        return best;
    }

    private void climbOut(ServerLevel level, GraveSet graves, int grave) {
        Skeleton dead = EntityType.SKELETON.create(level);
        if (dead == null) return;
        Vec3 at = graves.at(grave);
        dead.moveTo(at.x, at.y, at.z, lich.getRandom().nextFloat() * 360.0F, 0.0F);
        dead.finalizeSpawn(level, level.getCurrentDifficultyAt(dead.blockPosition()), MobSpawnType.MOB_SUMMONED, null);
        dead.getPersistentData().putInt(GRAVE, grave);
        dead.setPersistenceRequired();
        for (var slot : net.minecraft.world.entity.EquipmentSlot.values()) dead.setDropChance(slot, 0.0F);
        Player near = level.getNearestPlayer(dead, DreadLichEntity.PRESENT);
        if (near != null && !near.isCreative() && !near.isSpectator()) dead.setTarget(near);
        level.addFreshEntity(dead);
        level.sendParticles(DreadLichRig.fx(DreadLichRig.P_DUST), at.x, at.y + 0.3, at.z, 16, 0.4, 0.3, 0.4, 0.04);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.SKELETON_AMBIENT, SoundSource.HOSTILE, 1.5F, 0.6F);
    }

    /** A lid shut: its dead are drawn back in. */
    void lidShut(ServerLevel level, int grave) {
        for (Skeleton s : standing(level)) {
            if (s.getPersistentData().getInt(GRAVE) == grave) sendBack(level, s);
        }
    }

    /** Every one of them back under (his staff broke, he fell, the court emptied). */
    void clear(ServerLevel level) {
        for (Skeleton s : standing(level)) sendBack(level, s);
    }

    private static void sendBack(ServerLevel level, Skeleton s) {
        level.sendParticles(DreadLichRig.fx(DreadLichRig.P_DUST), s.getX(), s.getY() + 1.0, s.getZ(), 12, 0.3, 0.6, 0.3, 0.03);
        s.discard();
    }
}
