package com.cybersicilian.exile_command.gametest;

import com.cybersicilian.exile_command.CommandRegistries;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.logic.Stance;
import com.cybersicilian.exile_command.order.OrderKind;
import com.cybersicilian.exile_command.order.Orders;
import com.cybersicilian.exile_command.post.Sessions;
import com.cybersicilian.exile_command.role.RoleKind;
import com.cybersicilian.exile_command.role.Roles;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The RTS orders (queued moves, attack-move, stances) and role changes from a post, on a tagged iron golem. */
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
}
