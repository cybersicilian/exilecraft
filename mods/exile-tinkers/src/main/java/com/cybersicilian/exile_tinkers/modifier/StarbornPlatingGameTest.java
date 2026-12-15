package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile.rules.boss.Tempered.Plating;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Starborn Plate as plating (Ian, 2026-12-14; #3509): Lodestar draws a foe that sees the sneaking wearer toward
 * them across the floor, and leaves alone a foe behind a wall, a foe past its reach, a foe that cannot be shoved and
 * a beast that is no foe. Each case drives {@link LodestarModifier#pull} on a mob with no AI; whether a full suit
 * gathers a fight well is the play check's.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class StarbornPlatingGameTest {
    private StarbornPlatingGameTest() {
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = "starborn_plating")
    public static void lodestarDrawsOnlyFoesThatSeeTheWearer(GameTestHelper helper) {
        BlockPos centre = new BlockPos(1, 2, 1);
        // The runner cages a template in barriers, which would hide a foe as a wall does: open the air round the
        // wearer. Nothing here has a will of its own, so nothing needs a floor.
        int far = (int) Plating.REACH + 3;
        for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-far, 0, -far), centre.offset(far, 3, far))) {
            helper.setBlock(pos, Blocks.AIR);
        }
        // A wall three wide and three high, three blocks south of the wearer.
        for (int dx = -1; dx <= 1; dx++) {
            for (int y = 0; y < 3; y++) helper.setBlock(centre.offset(dx, y, 3), Blocks.STONE_BRICKS);
        }
        Player wearer = helper.makeMockPlayer(GameType.SURVIVAL);
        Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(centre));
        wearer.setPos(at.x, at.y, at.z);

        Zombie open = zombie(helper, centre.offset(6, 0, 0));
        Zombie walled = zombie(helper, centre.offset(0, 0, 6));
        Zombie distant = zombie(helper, centre.offset(-far, 0, 0));
        Zombie near = zombie(helper, centre.offset(0, 0, -1));
        Zombie rooted = zombie(helper, centre.offset(-5, 0, 0));
        rooted.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
        Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, centre.offset(4, 0, -4));

        helper.runAfterDelay(2, () -> {
            double drawn = LodestarModifier.pull(wearer, open);
            helper.assertTrue(Math.abs(drawn - Plating.PULL) < 1.0E-6, "seen in the open, drawn " + drawn);
            Vec3 motion = open.getDeltaMovement();
            helper.assertTrue(motion.x < 0.0 && Math.abs(motion.z) < 1.0E-6, "the draw is not toward the wearer: " + motion);
            helper.assertTrue(Math.abs(-motion.x - Plating.PULL) < 1.0E-6, "a standing foe closes at " + -motion.x);
            // Already charging faster than the draw: its speed is its own.
            open.setDeltaMovement(-0.3, 0.0, 0.0);
            LodestarModifier.pull(wearer, open);
            helper.assertTrue(Math.abs(open.getDeltaMovement().x + 0.3) < 1.0E-6, "the draw slowed a charging foe");

            helper.assertTrue(LodestarModifier.pull(wearer, walled) == 0.0, "a foe behind a wall was drawn");
            helper.assertTrue(walled.getDeltaMovement().horizontalDistanceSqr() < 1.0E-9, "a walled foe was moved");
            helper.assertTrue(LodestarModifier.pull(wearer, distant) == 0.0, "a foe past the reach was drawn");
            helper.assertTrue(LodestarModifier.pull(wearer, near) == 0.0, "a foe at arm's length was drawn nearer");
            helper.assertTrue(LodestarModifier.pull(wearer, rooted) == 0.0, "a foe that cannot be shoved was drawn");

            helper.assertTrue(LodestarModifier.foe(open, wearer), "a zombie is no foe");
            helper.assertFalse(LodestarModifier.foe(cow, wearer), "a cow that has marked nobody is a foe");
            helper.assertFalse(LodestarModifier.calls(wearer), "a wearer who stands upright calls the draw");
            for (int dx = -1; dx <= 1; dx++) {
                for (int y = 0; y < 3; y++) helper.setBlock(centre.offset(dx, y, 3), Blocks.AIR);
            }
            helper.succeed();
        });
    }

    private static Zombie zombie(GameTestHelper helper, BlockPos at) {
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, at);
        zombie.setDeltaMovement(Vec3.ZERO);
        return zombie;
    }
}
