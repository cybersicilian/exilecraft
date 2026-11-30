package com.cybersicilian.exile_command.gametest;

import com.cybersicilian.exile_command.CommandConfig;
import com.cybersicilian.exile_command.CommandRegistries;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.order.Order;
import com.cybersicilian.exile_command.order.OrderGoal;
import com.cybersicilian.exile_command.order.OrderKind;
import com.cybersicilian.exile_command.order.Orders;
import com.cybersicilian.exile_command.logic.Territory;
import com.cybersicilian.exile_command.logic.Elevation;
import com.cybersicilian.exile_command.order.Lookout;
import com.cybersicilian.exile_command.post.PostRules;
import com.cybersicilian.exile_command.post.Sessions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.DamageTypeTags;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The post's elevation rule, sight, and the three orders on a tagged iron golem. */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class CommandGameTest {
    private static final int RANGE = 160;

    private CommandGameTest() {
    }

    /** A stone floor at relative y 0 over the whole 12 by 12 field. */
    private static void floor(GameTestHelper h) {
        for (int x = 0; x < 12; x++) for (int z = 0; z < 12; z++) h.setBlock(x, 0, z, Blocks.STONE);
    }

    private static int order(GameTestHelper h, BlockPos postRel, Player p, int unit, OrderKind kind, BlockPos targetRel, int target) {
        return Orders.issue(h.getLevel(), h.absolutePos(postRel), RANGE, p, List.of(unit), kind, h.absolutePos(targetRel), target);
    }

    /** Check the world heightmap wiring against a controlled surface at every ring sample. */
    @GameTest(template = "field")
    public static void postNeedsHeight(GameTestHelper h) {
        var level = h.getLevel();
        int need = CommandConfig.minElevation();
        // Keep the fixture above generated terrain and the other GameTest structures.
        int ground = level.getMaxBuildHeight() - need - 2;
        BlockPos at = h.absolutePos(new BlockPos(5, 1, 5)).atY(ground);
        for (int[] offset : Elevation.ring()) {
            BlockPos sample = at.offset(offset[0], 0, offset[1]);
            level.setBlockAndUpdate(sample.below(), Blocks.STONE.defaultBlockState());
            for (int y = ground; y < level.getMaxBuildHeight(); y++) {
                level.setBlockAndUpdate(sample.atY(y), Blocks.AIR.defaultBlockState());
            }
        }
        BlockPos low = at.atY(ground + need - 1), high = at.atY(ground + need);
        // A tower under the post must not affect the ring samples.
        for (int y = ground; y < high.getY(); y++) level.setBlockAndUpdate(at.atY(y), Blocks.STONE.defaultBlockState());
        int lowAbove = PostRules.elevation(level, low), highAbove = PostRules.elevation(level, high);
        if (highAbove != need) {
            h.fail("A post " + need + " blocks over the ring's median ground measured " + highAbove);
        } else if (PostRules.elevationProblem(level, low).isEmpty()) {
            h.fail("A post " + lowAbove + " blocks over the land was accepted (needs " + need + ")");
        } else if (PostRules.elevationProblem(level, high).isPresent()) {
            h.fail("A post " + highAbove + " blocks over the land was refused (needs " + need + ")");
        } else {
            h.succeed();
        }
    }

    @GameTest(template = "field")
    public static void noOrdersThroughAWall(GameTestHelper h) {
        floor(h);
        for (int x = 0; x < 12; x++) for (int y = 1; y < 7; y++) h.setBlock(x, y, 5, Blocks.STONE);
        IronGolem golem = RtsGameTest.golem(h, new BlockPos(5, 1, 9));
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        int n = order(h, new BlockPos(5, 1, 1), p, golem.getId(), OrderKind.MOVE, new BlockPos(5, 1, 10), -1);
        if (n != 0 || golem.hasData(CommandRegistries.ORDER)) h.fail("A unit behind a wall took an order");
        else h.succeed();
    }

    /**
     * The floor rule on a raised floor: the commander sees the ground past the floor's edge, not through a wall at eye
     * height, never down through the floor beneath them, and only over floor within 6 blocks of the post; and nothing
     * outside the post's territory is reached.
     */
    @GameTest(template = "field")
    public static void floorAndTerritory(GameTestHelper h) {
        floor(h);
        for (int x = 0; x <= 7; x++) for (int z = 3; z <= 7; z++) h.setBlock(x, 6, z, Blocks.OAK_PLANKS);
        for (int z = 0; z < 12; z++) for (int y = 7; y <= 9; y++) h.setBlock(9, y, z, Blocks.STONE);
        BlockPos post = h.absolutePos(new BlockPos(5, 7, 5));
        Lookout look = Lookout.at(h.getLevel(), h.absoluteVec(new Vec3(5.5, 7 + 1.62, 5.5)), h.absoluteVec(new Vec3(0, 7, 0)).y,
                post, RANGE, Territory.EVERYWHERE);
        // From x 1, the floor reaching to x 0 is more than 6 from the post at x 5: it blocks a shallow look past it.
        Lookout far = Lookout.at(h.getLevel(), h.absoluteVec(new Vec3(1.5, 7 + 1.62, 5.5)), h.absoluteVec(new Vec3(0, 7, 0)).y,
                h.absolutePos(new BlockPos(7, 7, 5)), RANGE, Territory.EVERYWHERE);
        BlockPos c = h.absolutePos(new BlockPos(5, 0, 5));
        Lookout fenced = new Lookout(look.eye(), look.floor(), RANGE, new Territory(c.getX(), c.getZ(), 4));
        Vec3 pastEdge = h.absoluteVec(new Vec3(5.5, 1.5, 10.5));
        if (!look.clear(h.getLevel(), pastEdge)) h.fail("The post's own floor hid the ground past its edge");
        else if (look.clear(h.getLevel(), h.absoluteVec(new Vec3(11.5, 8.5, 5.5)))) h.fail("Saw through a wall at eye height");
        else if (look.clear(h.getLevel(), h.absoluteVec(new Vec3(5.5, 1.5, 5.5)))) h.fail("Saw down through the floor");
        else if (far.clear(h.getLevel(), h.absoluteVec(new Vec3(-3.5, 1.5, 5.5)))) h.fail("Floor 7 blocks from the post was looked over");
        else if (fenced.reaches(h.getLevel(), pastEdge)) h.fail("Reached a point outside the territory");
        else if (!fenced.reaches(h.getLevel(), h.absoluteVec(new Vec3(5.5, 1.5, 8.5)))) h.fail("Didn't reach inside the territory");
        else h.succeed();
    }

    @GameTest(template = "field", timeoutTicks = 200)
    public static void moveReachesThePoint(GameTestHelper h) {
        floor(h);
        IronGolem golem = RtsGameTest.golem(h, new BlockPos(2, 1, 6));
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        BlockPos to = new BlockPos(9, 1, 6);
        if (order(h, new BlockPos(1, 1, 1), p, golem.getId(), OrderKind.MOVE, to, -1) != 1) {
            h.fail("The golem in sight refused a move order");
            return;
        }
        h.succeedWhen(() -> {
            double d = golem.position().distanceTo(h.absoluteVec(to.getBottomCenter()));
            h.assertTrue(d < 1.6, "golem is " + d + " from the point");
            h.assertTrue(golem.getData(CommandRegistries.ORDER).kind() == OrderKind.HOLD, "arrived but not holding");
        });
    }

    @GameTest(template = "field", timeoutTicks = 200)
    public static void attackHurtsTheTarget(GameTestHelper h) {
        floor(h);
        IronGolem golem = RtsGameTest.golem(h, new BlockPos(3, 1, 6));
        Husk husk = h.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(7, 1, 6));
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        if (order(h, new BlockPos(1, 1, 1), p, golem.getId(), OrderKind.ATTACK, new BlockPos(7, 1, 6), husk.getId()) != 1) {
            h.fail("The golem refused an attack order");
            return;
        }
        h.succeedWhen(() -> h.assertTrue(husk.getLastHurtByMob() == golem || husk.isDeadOrDying(), "the husk wasn't hit"));
    }

    /**
     * A ranged unit under an attack order shoots (#467): the order goal holds MOVE and LOOK, which blocks the mob's
     * own bow goal, so the order must loose the arrows itself. A skeleton stands in for any ranged commandable mob,
     * given the order goal by hand since the tag lists none; its helmet keeps the sun off.
     */
    @GameTest(template = "field", timeoutTicks = 200)
    public static void rangedUnitsShootUnderOrders(GameTestHelper h) {
        floor(h);
        Skeleton archer = h.spawn(EntityType.SKELETON, new BlockPos(2, 1, 6));
        archer.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        archer.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        archer.goalSelector.addGoal(0, new OrderGoal(archer));
        Husk husk = h.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(9, 1, 6));
        archer.setData(CommandRegistries.ORDER, Order.attack(archer.blockPosition(), husk.getUUID()));
        // Shot, not struck: before #467 a skeleton (it has ATTACK_DAMAGE) walked up and punched.
        h.succeedWhen(() -> {
            var hit = husk.getLastDamageSource();
            h.assertTrue(hit != null && hit.is(DamageTypeTags.IS_PROJECTILE) && hit.getEntity() == archer, "the husk wasn't shot");
        });
    }

    /** Orders live on the unit: they outlast the commander leaving the post, and a save and reload. */
    @GameTest(template = "field", timeoutTicks = 200)
    public static void ordersOutlastTheSession(GameTestHelper h) {
        floor(h);
        IronGolem golem = RtsGameTest.golem(h, new BlockPos(2, 1, 6));
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        BlockPos to = new BlockPos(9, 1, 6);
        order(h, new BlockPos(1, 1, 1), p, golem.getId(), OrderKind.MOVE, to, -1);
        Sessions.forget(p.getUUID());
        IronGolem copy = EntityType.IRON_GOLEM.create(h.getLevel());
        if (copy == null) {
            h.fail("no golem");
            return;
        }
        copy.load(golem.saveWithoutId(new CompoundTag()));
        if (!copy.hasData(CommandRegistries.ORDER) || copy.getData(CommandRegistries.ORDER).kind() != OrderKind.MOVE) {
            h.fail("The order didn't survive a save and reload");
            return;
        }
        h.succeedWhen(() -> h.assertTrue(golem.position().distanceTo(h.absoluteVec(to.getBottomCenter())) < 1.6,
                "the golem stopped when the commander left"));
    }

    /** Two commanders at one post: both sessions stand, both order their own units, and the last order wins. */
    @GameTest(template = "field")
    public static void twoCommandersShareAPost(GameTestHelper h) {
        floor(h);
        IronGolem a = RtsGameTest.golem(h, new BlockPos(3, 1, 6));
        IronGolem b = RtsGameTest.golem(h, new BlockPos(7, 1, 6));
        Player one = h.makeMockPlayer(GameType.SURVIVAL), two = h.makeMockPlayer(GameType.SURVIVAL);
        BlockPos post = h.absolutePos(new BlockPos(1, 1, 1));
        Sessions.track(one.getUUID(), h.getLevel().dimension(), post, RANGE);
        Sessions.track(two.getUUID(), h.getLevel().dimension(), post, RANGE);
        try {
            if (Sessions.get(one.getUUID()) == null || Sessions.get(two.getUUID()) == null) {
                h.fail("A second commander displaced the first");
                return;
            }
            int n1 = order(h, new BlockPos(1, 1, 1), one, a.getId(), OrderKind.HOLD, BlockPos.ZERO, -1);
            int n2 = order(h, new BlockPos(1, 1, 1), two, b.getId(), OrderKind.MOVE, new BlockPos(9, 1, 9), -1);
            if (n1 != 1 || n2 != 1) {
                h.fail("Both commanders should order their own units: " + n1 + ", " + n2);
                return;
            }
            order(h, new BlockPos(1, 1, 1), two, a.getId(), OrderKind.MOVE, new BlockPos(9, 1, 3), -1);
            if (a.getData(CommandRegistries.ORDER).kind() != OrderKind.MOVE) h.fail("The later order didn't win");
            else h.succeed();
        } finally {
            Sessions.forget(one.getUUID());
            Sessions.forget(two.getUUID());
        }
    }

    @GameTest(template = "field")
    public static void releaseClearsTheOrder(GameTestHelper h) {
        floor(h);
        IronGolem golem = RtsGameTest.golem(h, new BlockPos(3, 1, 6));
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        order(h, new BlockPos(1, 1, 1), p, golem.getId(), OrderKind.HOLD, BlockPos.ZERO, -1);
        if (!golem.hasData(CommandRegistries.ORDER)) {
            h.fail("HOLD left no order");
            return;
        }
        order(h, new BlockPos(1, 1, 1), p, golem.getId(), OrderKind.RELEASE, BlockPos.ZERO, -1);
        if (golem.hasData(CommandRegistries.ORDER)) h.fail("RELEASE left the order");
        else h.succeed();
    }
}
