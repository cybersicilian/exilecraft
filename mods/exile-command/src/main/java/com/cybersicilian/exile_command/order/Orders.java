package com.cybersicilian.exile_command.order;

import com.cybersicilian.exile_command.CommandRegistries;
import com.cybersicilian.exile_command.compat.CommonsRoles;
import com.cybersicilian.exile_command.compat.CoreWork;
import com.cybersicilian.exile_command.logic.Formation;
import com.cybersicilian.exile_command.logic.Stance;
import com.cybersicilian.exile_command.post.PostRules;
import com.cybersicilian.exile_command.post.Sessions;
import com.cybersicilian.exile_command.role.RoleKind;
import com.cybersicilian.exile_command.role.Roles;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/**
 * Server side of the view's commands: checks each unit and the target against what the commander can see from the
 * post, then saves the orders (stamped with who gave them) or sets the roles.
 */
public final class Orders {
    /** Formation spacing in blocks: an iron golem is 1.4 wide. */
    private static final int SPACING = 2;

    private Orders() {
    }

    public static int issue(ServerLevel level, BlockPos post, int range, Player player, List<Integer> ids,
                            OrderKind kind, BlockPos target, int targetEntity) {
        return issue(level, post, range, player, ids, kind, target, targetEntity, false, null);
    }

    /**
     * Orders the units with these entity ids. Units that can't be ordered (not commandable, not this player's,
     * out of range or out of sight) are skipped; an order whose target is out of sight orders nobody. With
     * {@code queue}, a MOVE or ATTACK_MOVE is added after a unit's current waypoints instead of replacing them.
     * STANCE sets {@code stance} on each unit's order (a unit with none holds where it stands). Returns how many
     * units took the order.
     */
    public static int issue(ServerLevel level, BlockPos post, int range, Player player, List<Integer> ids,
                            OrderKind kind, BlockPos target, int targetEntity, boolean queue, @Nullable Stance stance) {
        Lookout look = PostRules.lookout(level, player, post, range);
        List<PathfinderMob> units = units(level, look, player, ids);
        if (units.isEmpty()) return 0;
        switch (kind) {
            case RELEASE -> units.forEach(u -> {
                u.removeData(CommandRegistries.ORDER);
                Roles.unassign(u);
            });
            case WORK -> {
                List<PathfinderMob> hands = units.stream().filter(Orders::canWork).toList();
                if (hands.isEmpty() || !CoreWork.loaded() || !CoreWork.isStation(level, target)
                        || !look.reachesBlock(level, target)) return 0;
                hands.forEach(u -> Roles.assign(u, target, player.getUUID()));
                return hands.size();
            }
            case HOLD -> units.forEach(u -> put(u, Order.hold(u.blockPosition()).withStance(stanceOf(u)), player));
            case STANCE -> units.forEach(u -> put(u, (u.hasData(CommandRegistries.ORDER) ? u.getData(CommandRegistries.ORDER)
                    : Order.hold(u.blockPosition())).withStance(stance == null ? Stance.DEFENSIVE : stance), player));
            case ATTACK -> {
                Entity t = level.getEntity(targetEntity);
                if (!(t instanceof LivingEntity living) || !living.isAlive() || units.contains(t) || !look.sees(level, t)) return 0;
                units.forEach(u -> put(u, Order.attack(u.blockPosition(), t.getUUID()).withStance(stanceOf(u)), player));
            }
            case MOVE, ATTACK_MOVE, PATROL -> {
                Vec3 to = Vec3.atCenterOf(target);
                if (!look.reaches(level, to)) return 0;
                spread(level, units, kind, target, queue, player);
            }
        }
        return units.size();
    }

    /** Townspeople work stations; golems and servants keep their own duties. */
    private static boolean canWork(PathfinderMob u) {
        return ModList.get().isLoaded("exile_commons") && CommonsRoles.isTownsperson(u);
    }

    /**
     * Sets the role of each unit the commander may order; refused (0) without an open session at a post, and for
     * WORKER, which only a WORK order on a station sets.
     */
    public static int setRole(ServerLevel level, Player player, List<Integer> ids, RoleKind role) {
        Sessions.Session s = Sessions.get(player.getUUID());
        if (s == null || s.dimension() != level.dimension() || !role.pickable()) return 0;
        List<PathfinderMob> units = units(level, PostRules.lookout(level, player, s.post(), s.range()), player, ids);
        units.forEach(u -> Roles.set(u, role));
        return units.size();
    }

    private static List<PathfinderMob> units(ServerLevel level, Lookout look, Player player, List<Integer> ids) {
        List<PathfinderMob> units = new ArrayList<>();
        for (int id : ids) {
            Entity e = level.getEntity(id);
            if (e != null && Sight.commandable(e, player) && look.sees(level, e)) units.add((PathfinderMob) e);
        }
        return units;
    }

    /** Spreads a move-like order over the units in a formation round the point, each queued or fresh. */
    private static void spread(ServerLevel level, List<PathfinderMob> units, OrderKind kind, BlockPos target, boolean queue, Player player) {
        List<int[]> slots = Formation.slots(units.size(), SPACING);
        List<double[]> at = units.stream().map(u -> {
            BlockPos from = queuesOn(u, queue) ? u.getData(CommandRegistries.ORDER).lastGoal() : u.blockPosition();
            return new double[] {from.getX(), from.getZ()};
        }).toList();
        int[] slot = Formation.assign(at, slots);
        for (int i = 0; i < units.size(); i++) {
            PathfinderMob u = units.get(i);
            int[] o = slots.get(slot[i]);
            BlockPos to = standAt(level, target.offset(o[0], 0, o[1]));
            Order next;
            if (queuesOn(u, queue)) next = u.getData(CommandRegistries.ORDER).then(to);
            else if (kind == OrderKind.PATROL) next = Order.patrol(u.blockPosition(), to).withStance(stanceOf(u));
            else next = Order.of(kind, to).withStance(stanceOf(u));
            put(u, next, player);
        }
    }

    private static boolean queuesOn(PathfinderMob u, boolean queue) {
        return queue && u.hasData(CommandRegistries.ORDER) && u.getData(CommandRegistries.ORDER).queues();
    }

    /** A unit keeps its stance from order to order. */
    private static Stance stanceOf(PathfinderMob u) {
        return u.hasData(CommandRegistries.ORDER) ? u.getData(CommandRegistries.ORDER).stance() : Stance.DEFENSIVE;
    }

    private static void put(PathfinderMob u, Order o, Player by) {
        u.setData(CommandRegistries.ORDER, o.by(by.getUUID()));
    }

    /** The nearest cell within three blocks up or down where a mob can stand: two free cells over a solid one. */
    static BlockPos standAt(BlockGetter level, BlockPos p) {
        for (int dy : new int[] {0, 1, -1, 2, -2, 3, -3}) {
            BlockPos c = p.above(dy);
            if (free(level, c) && free(level, c.above()) && !free(level, c.below())) return c;
        }
        return p;
    }

    private static boolean free(BlockGetter level, BlockPos p) {
        return level.getBlockState(p).getCollisionShape(level, p).isEmpty();
    }
}
