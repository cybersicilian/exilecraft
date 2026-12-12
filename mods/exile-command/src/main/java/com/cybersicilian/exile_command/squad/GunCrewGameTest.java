package com.cybersicilian.exile_command.squad;

import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.order.OrderGoal;
import com.cybersicilian.exile_command.order.OrderKind;
import com.cybersicilian.exile_command.order.Orders;
import com.cybersicilian.exile_command.role.RoleKind;
import com.cybersicilian.exile_command.role.Roles;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Crewed gun GameTest (#1913): a unit beside an artillery piece takes a Command Post {@link OrderKind#VOLLEY} order
 * without holding a bow and fires the crewed gun at the ordered target.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class GunCrewGameTest {
    private GunCrewGameTest() {}

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void crewedGunOrderedFromPostFiresAtTarget(GameTestHelper h) {
        for (int x = 0; x <= 10; x++) {
            for (int z = 0; z <= 6; z++) {
                h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
        BlockPos post = h.absolutePos(new BlockPos(2, 2, 3));
        BlockPos aimTarget = h.absolutePos(new BlockPos(9, 2, 3));

        ServerPlayer commander = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "gun-commander"));
        commander.setPos(post.getX() + 0.5, post.getY(), post.getZ() + 0.5);

        IronGolem crew = h.spawn(EntityType.IRON_GOLEM, new BlockPos(4, 2, 3));
        Roles.enlist(crew, RoleKind.GUARD);
        OrderGoal.attach(crew);

        // Stand-in artillery entity registered via GunCrew's test hook (SBW isn't on the dev classpath).
        ArmorStand gun = h.spawn(EntityType.ARMOR_STAND, new BlockPos(5, 2, 3));
        AtomicInteger shots = new AtomicInteger();
        AtomicReference<Vec3> lastAim = new AtomicReference<>();
        GunCrew.registerTestGun(gun.getUUID(), (level, gunner, piece, target) -> {
            shots.incrementAndGet();
            lastAim.set(target);
            return true;
        });

        h.assertTrue(GunCrew.canCrew(h.getLevel(), crew), "soldier beside gun can crew it");
        int ordered = Orders.issue(h.getLevel(), post, 32, commander, List.of(crew.getId()),
                OrderKind.VOLLEY, aimTarget, -1);
        h.assertTrue(ordered == 1, "Command Post VOLLEY order accepted by gun crew without a bow, got " + ordered);

        h.succeedWhen(() -> {
            h.assertTrue(shots.get() >= 1, "crewed gun fired at least once");
            h.assertTrue(lastAim.get() != null && lastAim.get().closerThan(Vec3.atCenterOf(aimTarget), 1.0),
                    "crewed gun fired at the Command Post's ordered target");
            GunCrew.clearTestGun(gun.getUUID());
        });
    }
}
