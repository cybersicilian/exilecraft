package com.cybersicilian.exile_command.gametest;

import com.cybersicilian.exile.rules.command.DrawnFormation;
import com.cybersicilian.exile_command.CommandRegistries;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.logic.Footprint;
import com.cybersicilian.exile_command.logic.Stance;
import com.cybersicilian.exile_command.logic.Territory;
import com.cybersicilian.exile_command.order.Lookout;
import com.cybersicilian.exile_command.order.Order;
import com.cybersicilian.exile_command.order.OrderKind;
import com.cybersicilian.exile_command.order.Orders;
import com.cybersicilian.exile_command.order.Sight;
import com.cybersicilian.exile_command.post.PostRules;
import com.cybersicilian.exile_command.post.Sessions;
import com.cybersicilian.exile_command.role.RoleKind;
import com.cybersicilian.exile_command.role.Roles;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The RTS orders (queued moves, attack-move, stances, volley, shield wall) and role changes from a post, on a tagged
 * iron golem or an enlisted skeleton or husk.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class RtsGameTest {
    private static final int RANGE = 160;
    private static final BlockPos POST = new BlockPos(1, 1, 1);

    private RtsGameTest() {
    }

    private static void floor(GameTestHelper h) {
        for (int x = 0; x < 12; x++) for (int z = 0; z < 12; z++) h.setBlock(x, 0, z, Blocks.STONE);
    }

    /**
     * A player-built iron golem: with Exile Commons loaded a village's own golem is turned into a town guard as it
     * joins, so a plain {@code spawn} leaves no golem in the world.
     */
    static IronGolem golem(GameTestHelper h, BlockPos rel) {
        IronGolem g = EntityType.IRON_GOLEM.create(h.getLevel());
        if (g == null) throw new IllegalStateException("no iron golem");
        g.setPlayerCreated(true);
        Vec3 at = h.absoluteVec(rel.getBottomCenter());
        g.moveTo(at.x, at.y, at.z, 0, 0);
        h.getLevel().addFreshEntity(g);
        return g;
    }

    private static int order(GameTestHelper h, Player p, int unit, OrderKind kind, BlockPos targetRel, boolean queue, @Nullable Stance stance) {
        return Orders.issue(h.getLevel(), h.absolutePos(POST), RANGE, p, List.of(unit), kind, h.absolutePos(targetRel), -1, queue, stance);
    }

    /** A move with two more queued (shift) walks A, then B, then C, and holds at C. */
    @GameTest(template = "field", timeoutTicks = 400)
    public static void queuedMoveVisitsWaypointsInOrder(GameTestHelper h) {
        floor(h);
        IronGolem golem = golem(h, new BlockPos(1, 1, 6));
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        List<BlockPos> points = List.of(new BlockPos(5, 1, 3), new BlockPos(9, 1, 4), new BlockPos(9, 1, 9));
        int n = order(h, p, golem.getId(), OrderKind.MOVE, points.get(0), false, null)
                + order(h, p, golem.getId(), OrderKind.MOVE, points.get(1), true, null)
                + order(h, p, golem.getId(), OrderKind.MOVE, points.get(2), true, null);
        if (n != 3 || golem.getData(CommandRegistries.ORDER).queue().size() != 2) {
            h.fail("Queued moves weren't kept: " + n + " accepted, queue " + golem.getData(CommandRegistries.ORDER).queue());
            return;
        }
        List<Integer> visited = new ArrayList<>();
        h.onEachTick(() -> {
            for (int i = 0; i < points.size(); i++) {
                if (!visited.contains(i) && golem.position().distanceTo(h.absoluteVec(points.get(i).getBottomCenter())) < 1.8) visited.add(i);
            }
        });
        h.succeedWhen(() -> {
            h.assertTrue(visited.size() == 3, "visited " + visited);
            h.assertTrue(visited.equals(List.of(0, 1, 2)), "waypoints out of order: " + visited);
            h.assertTrue(golem.getData(CommandRegistries.ORDER).kind() == OrderKind.HOLD, "arrived at the last but not holding");
        });
    }

    /** Attack-move fights a hostile met on the way, then carries on to the point. */
    @GameTest(template = "field", timeoutTicks = 400)
    public static void attackMoveFightsOnTheWay(GameTestHelper h) {
        floor(h);
        IronGolem golem = golem(h, new BlockPos(1, 1, 6));
        Husk husk = h.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(6, 1, 7));
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        BlockPos to = new BlockPos(10, 1, 6);
        if (order(h, p, golem.getId(), OrderKind.ATTACK_MOVE, to, false, null) != 1) {
            h.fail("The golem refused an attack-move");
            return;
        }
        boolean[] hit = {false};
        h.onEachTick(() -> {
            if (husk.getLastHurtByMob() == golem || husk.isDeadOrDying()) hit[0] = true;
        });
        h.succeedWhen(() -> {
            h.assertTrue(hit[0], "the husk on the way wasn't fought");
            double d = golem.position().distanceTo(h.absoluteVec(to.getBottomCenter()));
            h.assertTrue(d < 1.8, "golem is " + d + " from the point");
        });
    }

    /** A passive unit holds beside a hostile and never strikes it. */
    @GameTest(template = "field", timeoutTicks = 120)
    public static void passiveNeverAttacks(GameTestHelper h) {
        floor(h);
        IronGolem golem = golem(h, new BlockPos(5, 1, 6));
        Husk husk = h.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(6, 1, 6));
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        if (order(h, p, golem.getId(), OrderKind.STANCE, BlockPos.ZERO, false, Stance.PASSIVE) != 1
                || golem.getData(CommandRegistries.ORDER).stance() != Stance.PASSIVE) {
            h.fail("STANCE didn't make the golem passive");
            return;
        }
        h.runAfterDelay(80, () -> {
            if (husk.getLastHurtByMob() == golem || husk.getHealth() < husk.getMaxHealth()) h.fail("A passive golem struck the husk");
            else h.succeed();
        });
    }

    /** A role change needs a session at a post; with one it takes. */
    @GameTest(template = "field")
    public static void setRoleNeedsASession(GameTestHelper h) {
        floor(h);
        IronGolem golem = golem(h, new BlockPos(5, 1, 6));
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        RoleKind before = Roles.role(golem);
        RoleKind want = before == RoleKind.MEDIC ? RoleKind.HAULER : RoleKind.MEDIC;
        if (Orders.setRole(h.getLevel(), p, List.of(golem.getId()), want) != 0 || Roles.role(golem) != before) {
            h.fail("A role changed without a session");
            return;
        }
        Sessions.track(p.getUUID(), h.getLevel().dimension(), h.absolutePos(POST), RANGE);
        try {
            int n = Orders.setRole(h.getLevel(), p, List.of(golem.getId()), want);
            if (n != 1 || Roles.role(golem) != want) h.fail("SetRole from a session didn't take: " + n + ", " + Roles.role(golem));
            else h.succeed();
        } finally {
            Sessions.forget(p.getUUID());
        }
    }

    // --- drill (#1048) ---

    /** A mob enlisted as a unit, holding {@code main} and {@code off}, with a helmet against the sun. */
    private static <T extends PathfinderMob> T enlisted(GameTestHelper h, EntityType<T> type, BlockPos rel, ItemStack main, ItemStack off) {
        T m = h.spawn(type, rel);
        m.setItemSlot(EquipmentSlot.MAINHAND, main);
        m.setItemSlot(EquipmentSlot.OFFHAND, off);
        m.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        Roles.enlist(m, RoleKind.CIVILIAN);
        return m;
    }

    private static int drill(GameTestHelper h, Lookout look, Player p, int unit, OrderKind kind, BlockPos targetRel, Direction facing) {
        return Orders.issue(h.getLevel(), look, p, List.of(unit), kind, h.absolutePos(targetRel), -1, false, null, facing);
    }

    /** A volley at bare ground: the archer's arrows come down within 3 blocks of the spot, with no mob there. */
    @GameTest(template = "field", timeoutTicks = 200, skyAccess = true)
    public static void volleyRainsOnAnEmptySpot(GameTestHelper h) {
        floor(h);
        Skeleton archer = enlisted(h, EntityType.SKELETON, new BlockPos(1, 1, 2), new ItemStack(Items.BOW), ItemStack.EMPTY);
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        BlockPos spot = new BlockPos(9, 1, 9);
        if (order(h, p, archer.getId(), OrderKind.VOLLEY, spot, false, null) != 1) {
            h.fail("The archer refused a volley");
            return;
        }
        Vec3 at = h.absoluteVec(spot.getBottomCenter());
        h.succeedWhen(() -> h.assertTrue(!h.getLevel().getEntitiesOfClass(AbstractArrow.class, new AABB(at, at).inflate(3, 1.5, 3),
                a -> a.getOwner() == archer).isEmpty(), "no arrow came down within 3 blocks of the spot"));
    }

    /** A shielded unit in a wall facing a skeleton blocks its arrows: shots land and its health stays full. */
    @GameTest(template = "field", timeoutTicks = 300)
    public static void shieldWallBlocksAnArrow(GameTestHelper h) {
        floor(h);
        Husk bearer = enlisted(h, EntityType.HUSK, new BlockPos(3, 1, 3), ItemStack.EMPTY, new ItemStack(Items.SHIELD));
        Skeleton shooter = h.spawnWithNoFreeWill(EntityType.SKELETON, new BlockPos(6, 1, 10));
        shooter.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        shooter.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        Lookout look = PostRules.lookout(h.getLevel(), p, h.absolutePos(POST), RANGE);
        if (drill(h, look, p, bearer.getId(), OrderKind.SHIELD_WALL, new BlockPos(6, 1, 5), Direction.SOUTH) != 1) {
            h.fail("The shield bearer refused a shield wall");
            return;
        }
        long[] lastShot = {-1};
        int[] shots = {0};
        h.onEachTick(() -> {
            if (shots[0] < 3 && bearer.isBlocking() && h.getTick() - lastShot[0] >= 20) {
                shooter.performRangedAttack(bearer, 1.0F);
                shots[0]++;
                lastShot[0] = h.getTick();
            }
        });
        h.succeedWhen(() -> {
            h.assertTrue(shots[0] >= 3 && h.getTick() - lastShot[0] > 30, "waiting on the wall: blocking " + bearer.isBlocking());
            h.assertTrue(bearer.getHealth() >= bearer.getMaxHealth(), "an arrow got past the shield: " + bearer.getHealth());
            h.assertTrue(bearer.getData(CommandRegistries.ORDER).kind() == OrderKind.SHIELD_WALL, "the wall broke");
        });
    }

    /** A volley at a spot off the town's land orders nobody; on the land it takes. */
    @GameTest(template = "field")
    public static void volleyRefusedOffTheTownsLand(GameTestHelper h) {
        floor(h);
        Skeleton archer = enlisted(h, EntityType.SKELETON, new BlockPos(2, 1, 2), new ItemStack(Items.BOW), ItemStack.EMPTY);
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        BlockPos c = h.absolutePos(new BlockPos(2, 0, 2));
        Lookout fenced = new Lookout(Sight.eye(h.absolutePos(POST)), Footprint.NONE, RANGE, new Territory(c.getX(), c.getZ(), 4));
        int off = drill(h, fenced, p, archer.getId(), OrderKind.VOLLEY, new BlockPos(10, 1, 10), Direction.NORTH);
        if (off != 0 || archer.hasData(CommandRegistries.ORDER)) {
            h.fail("A volley off the town's land was taken");
            return;
        }
        int on = drill(h, fenced, p, archer.getId(), OrderKind.VOLLEY, new BlockPos(4, 1, 4), Direction.NORTH);
        if (on != 1 || archer.getData(CommandRegistries.ORDER).kind() != OrderKind.VOLLEY) h.fail("A volley on the land was refused: " + on);
        else h.succeed();
    }

    /**
     * A squad drawn into a ring (#2366) ends facing outward (#2619): each golem holds its slot with its body turned away
     * from the ring's centre.
     */
    @GameTest(template = "field", timeoutTicks = 400)
    public static void drawnRingEndsFacingOutward(GameTestHelper h) {
        floor(h);
        List<IronGolem> squad = List.of(golem(h, new BlockPos(2, 1, 10)), golem(h, new BlockPos(5, 1, 10)), golem(h, new BlockPos(8, 1, 10)));
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        Vec3 c = h.absoluteVec(new Vec3(6, 1, 5.5));
        List<DrawnFormation.P> stroke = new ArrayList<>();
        for (int k = 0; k <= 40; k++) {
            double a = 2 * Math.PI * k / 40;
            stroke.add(new DrawnFormation.P(c.x + 3 * Math.cos(a), c.z + 3 * Math.sin(a)));
        }
        DrawnFormation.Shape shape = DrawnFormation.reconcile(List.of(stroke));
        if (shape.kind() != DrawnFormation.Kind.RING) {
            h.fail("A drawn circle snapped to " + shape.kind());
            return;
        }
        List<DrawnFormation.Slot> slots = DrawnFormation.slots(shape, squad.size(), Orders.SPACING);
        Lookout look = PostRules.lookout(h.getLevel(), p, h.absolutePos(POST), RANGE);
        int n = Orders.issue(h.getLevel(), look, p, squad.stream().map(IronGolem::getId).toList(), OrderKind.MOVE,
                BlockPos.containing(c), -1, false, Stance.PASSIVE, Direction.NORTH, Orders.spots(slots, c.y), Orders.faces(slots, c.y));
        if (n != squad.size()) {
            h.fail("The squad refused the drawn ring: " + n);
            return;
        }
        h.succeedWhen(() -> {
            for (IronGolem g : squad) {
                Order o = g.getData(CommandRegistries.ORDER);
                h.assertTrue(o.kind() == OrderKind.HOLD && o.aim().isPresent(), "not yet holding a faced slot: " + o.kind());
                h.assertTrue(g.position().distanceTo(o.post().getBottomCenter()) < 1.8, "off its slot");
                Vec3 out = new Vec3(g.getX() - c.x, 0, g.getZ() - c.z).normalize();
                double dot = Vec3.directionFromRotation(0, g.getYRot()).dot(out);
                h.assertTrue(dot > 0.7, "a golem faces " + g.getYRot() + " degrees, not outward (dot " + dot + ")");
            }
        });
    }
}
