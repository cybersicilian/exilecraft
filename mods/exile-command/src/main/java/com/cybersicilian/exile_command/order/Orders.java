package com.cybersicilian.exile_command.order;

import com.cybersicilian.exile.rules.command.DrawnFormation;
import com.cybersicilian.exile.rules.command.ShieldWall;
import com.cybersicilian.exile_command.CommandRegistries;
import com.cybersicilian.exile_command.compat.CommonsRoles;
import com.cybersicilian.exile_command.compat.CoreWork;
import com.cybersicilian.exile_command.logic.Formation;
import com.cybersicilian.exile_command.logic.Stance;
import com.cybersicilian.exile_command.post.PostRules;
import com.cybersicilian.exile_command.post.Sessions;
import com.cybersicilian.exile_command.role.RoleKind;
import com.cybersicilian.exile_command.role.Roles;
import com.cybersicilian.exile_command.skill.Commanding;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
    /** Formation spacing in blocks: an iron golem is 1.4 wide. A drawn formation (#2366) keeps its slots this far apart. */
    public static final int SPACING = 2;
    /** A drawn slot further than this from the order's point is refused, as a stroke never runs so far. */
    static final int DRAWN_REACH = 64;
    /** How far out a drawn slot's facing point lies: far enough that rounding to a block keeps it within ~7 degrees. */
    private static final double FACE_OUT = 8;

    private Orders() {
    }

    /** A drawn formation's slots as ground spots at height {@code y}: the {@code drawn} list of a move (#2366). */
    public static List<BlockPos> spots(List<DrawnFormation.Slot> slots, double y) {
        return slots.stream().map(s -> BlockPos.containing(s.x(), y, s.z())).toList();
    }

    /** Each slot's facing as a point {@link #FACE_OUT} blocks along it: the {@code faces} list of a move (#2619). */
    public static List<BlockPos> faces(List<DrawnFormation.Slot> slots, double y) {
        return slots.stream().map(s -> BlockPos.containing(s.x() + s.faceX() * FACE_OUT, y, s.z() + s.faceZ() * FACE_OUT)).toList();
    }

    public static int issue(ServerLevel level, BlockPos post, int range, Player player, List<Integer> ids,
                            OrderKind kind, BlockPos target, int targetEntity) {
        return issue(level, post, range, player, ids, kind, target, targetEntity, false, null);
    }

    /**
     * Orders the units with these entity ids. Units that can't be ordered (not commandable, not this player's,
     * out of range or out of sight, unless Commanding's Runners carries the order to them) are skipped; an order whose target is out of sight orders nobody. With
     * {@code queue}, a MOVE or ATTACK_MOVE is added after a unit's current waypoints instead of replacing them.
     * STANCE sets {@code stance} on each unit's order (a unit with none holds where it stands). Returns how many
     * units took the order.
     */
    public static int issue(ServerLevel level, BlockPos post, int range, Player player, List<Integer> ids,
                            OrderKind kind, BlockPos target, int targetEntity, boolean queue, @Nullable Stance stance) {
        return issue(level, PostRules.lookout(level, player, post, range), player, ids, kind, target, targetEntity, queue,
                stance, Direction.NORTH);
    }

    /**
     * {@link #issue} as seen by {@code look} (what the commander reaches from the post). {@code facing} is the way the
     * commander's camera looks, which a SHIELD_WALL lines up square to; a VOLLEY is taken by the units holding a bow
     * or crossbow, the rest holding where they stand, and is refused when none does; a SHIELD_WALL needs at least one
     * unit with a shield in its off hand. Returns how many units took the order (for a volley, the archers).
     */
    public static int issue(ServerLevel level, Lookout look, Player player, List<Integer> ids, OrderKind kind,
                            BlockPos target, int targetEntity, boolean queue, @Nullable Stance stance, Direction facing) {
        return issue(level, look, player, ids, kind, target, targetEntity, queue, stance, facing, List.of(), List.of());
    }

    /**
     * As above, with a drawn formation's ground spots for a move-like order (#2366): each unit takes one by least
     * total travel ({@link DrawnFormation#assign}). With fewer spots the commander can reach than units, the move
     * spreads into its square as before. {@code faces}, when it pairs with {@code drawn}, is the point each spot's
     * unit turns toward once it arrives (#2619); otherwise units hold facing the way they came.
     */
    public static int issue(ServerLevel level, Lookout look, Player player, List<Integer> ids, OrderKind kind,
                            BlockPos target, int targetEntity, boolean queue, @Nullable Stance stance, Direction facing,
                            List<BlockPos> drawn, List<BlockPos> faces) {
        List<PathfinderMob> units = units(level, look, player, ids);
        if (units.isEmpty()) return 0;
        switch (kind) {
            case RELEASE -> units.forEach(Orders::release);
            case WORK -> {
                if (!look.reachesBlock(level, target)) return 0;
                if (CoreWork.loaded() && CoreWork.isStation(level, target)) return workStation(level, player, units, target);
                List<PathfinderMob> hands = units.stream().distinct().filter(Orders::canWork).toList();
                if (hands.isEmpty()) return 0;
                UUID employer = CoreWork.loaded() ? CoreWork.employer(player) : player.getUUID();
                // District ground (#2465): hired as its hands on the daily wage, paid from the district's in crate.
                Optional<BlockPos> pay = com.cybersicilian.exile_command.role.work.DistrictHand.hiring(level, target);
                if (pay.isEmpty()) return 0;
                int accepted = 0;
                for (var u : hands) if (Roles.tryHireForDistrict(u, target, pay.get(), employer)) accepted++;
                return accepted;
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
                List<BlockPos> spots = new ArrayList<>();
                List<BlockPos> toward = new ArrayList<>();
                for (int k = 0; k < drawn.size(); k++) {
                    BlockPos p = drawn.get(k);
                    if (!p.closerThan(target, DRAWN_REACH) || !look.reaches(level, Vec3.atCenterOf(p))) continue;
                    spots.add(p);
                    toward.add(faces.size() == drawn.size() ? faces.get(k) : null);
                }
                if (spots.size() >= units.size()) {
                    place(level, units, kind, spots.subList(0, units.size()), toward.subList(0, units.size()), queue, player);
                }
                else spread(level, units, kind, target, queue, player);
            }
            case VOLLEY -> {
                if (!look.reaches(level, Vec3.atCenterOf(target))) return 0;
                List<PathfinderMob> shooters = units.stream()
                        .filter(u -> !Combat.rangedWeapon(u).isEmpty() || com.cybersicilian.exile_command.squad.GunCrew.canCrew(level, u))
                        .toList();
                if (shooters.isEmpty()) return 0;
                units.forEach(u -> put(u, (shooters.contains(u) ? Order.volley(u.blockPosition(), target)
                        : Order.hold(u.blockPosition())).withStance(stanceOf(u)), player));
                return shooters.size();
            }
            case SHIELD_WALL -> {
                if (!look.reaches(level, Vec3.atCenterOf(target))) return 0;
                return wall(level, units, target, facing.getAxis().isHorizontal() ? facing : Direction.NORTH, player);
            }
        }
        return units.size();
    }

    /**
     * Puts the townsfolk among {@code units} to work at a station, hired for the player's character: the WORK order's
     * way and a machine panel's Crew band's (#2583), so both hire alike. Returns how many took it.
     */
    public static int workStation(ServerLevel level, Player player, List<PathfinderMob> units, BlockPos station) {
        List<PathfinderMob> hands = units.stream().distinct().filter(Orders::canWork).toList();
        if (hands.isEmpty() || !CoreWork.loaded() || !CoreWork.isStation(level, station)) return 0;
        UUID employer = CoreWork.employer(player);
        int accepted = 0;
        for (var u : hands) if (Roles.tryAssign(u, station, employer)) accepted++;
        return accepted;
    }

    /** A RELEASE: the order ends and a worker leaves its station for its own work (the roster's and the Crew band's). */
    public static void release(PathfinderMob u) {
        u.removeData(CommandRegistries.ORDER);
        Roles.unassign(u);
    }

    /** Townspeople work stations; golems and servants keep their own duties. */
    public static boolean canWork(PathfinderMob u) {
        return ModList.get().isLoaded("exile_commons") && u.level() instanceof ServerLevel level
                && CommonsRoles.canWork(level, u);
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
            if (e != null && Sight.commandable(e, player) && (look.sees(level, e) || Commanding.runners(player, look, e))) {
                units.add((PathfinderMob) e);
            }
        }
        return units;
    }

    /** Spreads a move-like order over the units in a formation round the point, each queued or fresh. */
    private static void spread(ServerLevel level, List<PathfinderMob> units, OrderKind kind, BlockPos target, boolean queue, Player player) {
        List<int[]> slots = Formation.slots(units.size(), SPACING);
        int[] slot = Formation.assign(units.stream().map(u -> {
            BlockPos from = from(u, queue);
            return new double[] {from.getX(), from.getZ()};
        }).toList(), slots);
        for (int i = 0; i < units.size(); i++) {
            int[] o = slots.get(slot[i]);
            go(units.get(i), kind, standAt(level, target.offset(o[0], 0, o[1])), null, queue, player);
        }
    }

    /**
     * A drawn formation (#2366): each unit to one of the spots, matched by least total travel, turning on arrival
     * toward its spot's entry in {@code toward} (null: no facing).
     */
    private static void place(ServerLevel level, List<PathfinderMob> units, OrderKind kind, List<BlockPos> spots,
                              List<BlockPos> toward, boolean queue, Player player) {
        List<DrawnFormation.Slot> slots = spots.stream().map(p -> new DrawnFormation.Slot(p.getX(), p.getZ(), 0, -1)).toList();
        int[] slot = DrawnFormation.assign(units.stream().map(u -> {
            BlockPos from = from(u, queue);
            return new DrawnFormation.P(from.getX(), from.getZ());
        }).toList(), slots);
        for (int i = 0; i < units.size(); i++) {
            go(units.get(i), kind, standAt(level, spots.get(slot[i])), toward.get(slot[i]), queue, player);
        }
    }

    /** Where a unit sets out from: its last waypoint when the order queues on, else where it stands. */
    private static BlockPos from(PathfinderMob u, boolean queue) {
        return queuesOn(u, queue) ? u.getData(CommandRegistries.ORDER).lastGoal() : u.blockPosition();
    }

    /**
     * One unit's move-like order to {@code to}, queued on or fresh, facing {@code faces} once it holds there (null: as
     * it came). A queued move replaces the facing, since the facing is for the last waypoint.
     */
    private static void go(PathfinderMob u, OrderKind kind, BlockPos to, @Nullable BlockPos faces, boolean queue, Player player) {
        Order next;
        if (queuesOn(u, queue)) next = u.getData(CommandRegistries.ORDER).then(to);
        else if (kind == OrderKind.PATROL) next = Order.patrol(u.blockPosition(), to).withStance(stanceOf(u));
        else next = Order.of(kind, to).withStance(stanceOf(u));
        put(u, kind == OrderKind.PATROL ? next : next.facing(faces), player);
    }

    /**
     * Shield bearers into a line through {@code at} square to {@code facing}, shields toward it; the rest hold in
     * ranks behind ({@link ShieldWall#layout}). Each group takes its slots matched in reading order, as a move does.
     */
    private static int wall(ServerLevel level, List<PathfinderMob> units, BlockPos at, Direction facing, Player player) {
        List<PathfinderMob> front = units.stream().filter(Combat::shielded).toList();
        if (front.isEmpty()) return 0;
        List<PathfinderMob> back = units.stream().filter(u -> !front.contains(u)).toList();
        List<int[]> slots = ShieldWall.layout(front.size(), back.size(), facing.getStepX(), facing.getStepZ());
        rank(level, front, slots.subList(0, front.size()), at, facing, player);
        rank(level, back, slots.subList(front.size(), slots.size()), at, null, player);
        return units.size();
    }

    /** One rank of a wall: bearers (a {@code facing}) take wall orders, the others hold their slots. */
    private static void rank(ServerLevel level, List<PathfinderMob> group, List<int[]> slots, BlockPos at,
                             @Nullable Direction facing, Player player) {
        if (group.isEmpty()) return;
        int[] slot = Formation.assign(group.stream().map(u -> new double[] {u.getX(), u.getZ()}).toList(), slots);
        for (int i = 0; i < group.size(); i++) {
            PathfinderMob u = group.get(i);
            int[] o = slots.get(slot[i]);
            BlockPos to = standAt(level, at.offset(o[0], 0, o[1]));
            Order next = facing == null ? Order.hold(to) : Order.wall(to, to.relative(facing, ShieldWall.FACE_AHEAD));
            put(u, next.withStance(stanceOf(u)), player);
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
