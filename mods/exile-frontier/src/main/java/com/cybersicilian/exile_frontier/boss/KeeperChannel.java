package com.cybersicilian.exile_frontier.boss;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Keeper's Hall joins in (docs/bosses/06 § Arena; Ian, 2026-12-03, of the Slag Regent's organ: the place is part of
 * the fight): from phase two the Keeper stamps and the molten channel under the grates boils over where a player
 * stands near it. Every molten block of the hall's floor (the channel round the court, the casting pits) within
 * {@link #REACH} of that player glows for {@link #TELL} ticks, a mark on each, then spits iron up through its grate,
 * burning whoever stands over one. So the edge of the hall, where a player kites it, is no safe place either.
 *
 * <p>It reads the floor, not a map: it boils only where molten metal lies under it, so in an arena without a channel
 * (the Recurrence's) it never fires. One player is picked at a time, never one the director has in grace.
 */
final class KeeperChannel {
    /** Ticks between boil-overs, from phase two. */
    private static final int PERIOD = 240;
    /** Ticks the molten spots glow before they spit. */
    static final int TELL = 30;
    /** How far from the chosen player the floor boils, and how far it looks for molten metal at all. */
    private static final int REACH = 4;
    /** At least this many molten blocks near the player, or it waits. */
    private static final int LEAST = 4;
    /** Whoever stands within this of a boiling spot is burned. */
    private static final double HIT = 0.9;
    private static final float DAMAGE = 8.0F;

    private final FoundryKeeperEntity keeper;
    private int timer;

    KeeperChannel(FoundryKeeperEntity keeper) {
        this.keeper = keeper;
    }

    /** Server, each tick from phase two: when due, boils the floor under the player farthest from it that stands on it. */
    void tick(ServerLevel level) {
        if (++timer < PERIOD || keeper.windingUp() || keeper.heat().stands()) return;
        Player chosen = null;
        List<Vec3> spots = List.of();
        double far = -1.0;
        for (Player p : level.getEntitiesOfClass(Player.class, keeper.getBoundingBox().inflate(32.0),
                p -> !p.isCreative() && !p.isSpectator() && p.isAlive())) {
            List<Vec3> near = molten(level, p.blockPosition());
            double d = p.distanceToSqr(keeper);
            if (near.size() >= LEAST && d > far) {
                chosen = p;
                spots = near;
                far = d;
            }
        }
        if (chosen == null || !keeper.director().admit(chosen.getUUID(), level.getGameTime(), TELL)) return;
        timer = 0;
        List<Vec3> boil = spots;
        keeper.cue(FoundryKeeperEntity.STAMP_CUE); // it stamps, and the floor answers
        keeper.playSound(SoundEvents.LAVA_AMBIENT, 3.0F, 0.5F);
        keeper.windup(TELL, (lvl, progress) -> {
            for (Vec3 s : boil) lvl.sendParticles(FoundryKeeperEntity.FX.get("mark"), s.x, s.y + 0.05, s.z, 1, 0.25, 0.0, 0.25, 0.0);
        }, () -> erupt(level, boil));
    }

    /** The molten blocks within {@link #REACH} of {@code at}, one below its feet or level with them, as their tops. */
    private static List<Vec3> molten(ServerLevel level, BlockPos at) {
        List<Vec3> out = new ArrayList<>();
        for (int dx = -REACH; dx <= REACH; dx++) {
            for (int dz = -REACH; dz <= REACH; dz++) {
                if (dx * dx + dz * dz > REACH * REACH) continue;
                for (int dy = -2; dy <= 0; dy++) {
                    BlockPos p = at.offset(dx, dy, dz);
                    FluidState fluid = level.getFluidState(p);
                    if (!fluid.isEmpty() && !fluid.is(FluidTags.WATER)) { // molten metal: lava or bell-metal
                        out.add(new Vec3(p.getX() + 0.5, at.getY(), p.getZ() + 0.5));
                        break;
                    }
                }
            }
        }
        return out;
    }

    /** The iron spits up through the grates: a column at each spot, and whoever stands over one burns. */
    private void erupt(ServerLevel level, List<Vec3> spots) {
        if (keeper.heat().stands()) return; // quenched mid-tell: the channel settles
        keeper.playSound(SoundEvents.LAVA_POP, 3.0F, 0.5F);
        Vec3 middle = Vec3.ZERO;
        for (Vec3 s : spots) {
            level.sendParticles(FoundryKeeperEntity.FX.get("spatter"), s.x, s.y + 0.3, s.z, 3, 0.15, 0.4, 0.15, 0.12);
            level.sendParticles(FoundryKeeperEntity.FX.get("flare"), s.x, s.y + 0.6, s.z, 2, 0.15, 0.5, 0.15, 0.02);
            middle = middle.add(s);
        }
        BossImpact.shake(level, middle.scale(1.0 / spots.size()), 14.0, 0.3F, 8);
        AABB around = AABB.ofSize(middle.scale(1.0 / spots.size()), REACH * 2 + 2, 4.0, REACH * 2 + 2);
        for (Player p : level.getEntitiesOfClass(Player.class, around, p -> !p.isCreative() && !p.isSpectator())) {
            for (Vec3 s : spots) {
                if (Math.abs(p.getX() - s.x) <= HIT && Math.abs(p.getZ() - s.z) <= HIT && Math.abs(p.getY() - s.y) < 2.0) {
                    if (p.hurt(BossDamage.blow(keeper, "foundry_keeper_channel"), DAMAGE)) p.igniteForSeconds(3.0F);
                    break;
                }
            }
        }
    }
}
