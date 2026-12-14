package com.cybersicilian.exile_legends.raids.roles;

import com.cybersicilian.exile.rules.defence.Assault;
import com.cybersicilian.exile.rules.defence.RaidRole;
import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_legends.ExileLegends;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Bombard role GameTest (#1913): a bombard positioned 40-64 blocks from the wall stays outside arrow turret range,
 * calls a nearby shield bearer to stand ahead of it, and lobs a fused shell toward the wall.
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BombardGameTest {
    private BombardGameTest() {}

    /**
     * In a batch of its own, on ticking ground: its floor covers the next test's plot, its shell lands 52 blocks east
     * (on other tests' ground in a shared batch), and a husk two blocks off can stand in a chunk that doesn't tick. The
     * two husks are stand-ins for raiders, so they lose their own target goals: a bombard with a target fights instead
     * of shelling ({@link BombardGoal#canUse}), and other tests' players stand within a husk's sight.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "exile_legends_bombard")
    public static void bombardStandsOffCallsGuardAndFiresShell(GameTestHelper h) {
        Arena.whenLoaded(h, new BlockPos(-16, 0, -16), new BlockPos(3 + 52 + 16, 6, 22), () -> stoodOff(h));
    }

    private static void stoodOff(GameTestHelper h) {
        Arena.clear(h, new BlockPos(3, 2, 3), 16);
        for (int x = 0; x <= 6; x++) {
            for (int z = 0; z <= 6; z++) {
                h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
                h.setBlock(new BlockPos(x, 2, z), Blocks.AIR);
                h.setBlock(new BlockPos(x, 3, z), Blocks.AIR);
            }
        }
        BlockPos origin = h.absolutePos(new BlockPos(3, 2, 3));
        // Wall target 52 blocks east — right in the middle of Assault.BOMBARD_NEAR (40) .. BOMBARD_FAR (64).
        BlockPos wallMark = origin.offset(52, 0, 0);

        Mob bombard = h.spawn(EntityType.HUSK, new BlockPos(3, 2, 3));
        Mob shield = h.spawn(EntityType.HUSK, new BlockPos(5, 2, 3));
        for (Mob m : List.of(bombard, shield)) {
            m.targetSelector.removeAllGoals(g -> true);
            m.setTarget(null);
        }
        RaiderRoles.give(bombard, RaidRole.BOMBARD, null, wallMark);
        RaiderRoles.give(shield, RaidRole.SHIELD, null, wallMark);

        h.succeedWhen(() -> {
            double dist = Math.hypot(bombard.getX() - (wallMark.getX() + 0.5), bombard.getZ() - (wallMark.getZ() + 0.5));
            h.assertTrue(dist >= Assault.BOMBARD_NEAR - 2 && dist <= Assault.BOMBARD_FAR + 2,
                    "bombard keeps 40-64 block stand-off, got " + dist);
            h.assertTrue(shield.getPersistentData().getBoolean(BombardGoal.GUARDING),
                    "bombard called the nearby shield bearer to guard it");
            List<PrimedTnt> shells = h.getLevel().getEntitiesOfClass(
                    PrimedTnt.class, new AABB(origin).inflate(60.0));
            h.assertFalse(shells.isEmpty(), "bombard fired a fused shell toward the wall");
            shells.forEach(PrimedTnt::discard);
            bombard.discard();
            shield.discard();
        });
    }
}
