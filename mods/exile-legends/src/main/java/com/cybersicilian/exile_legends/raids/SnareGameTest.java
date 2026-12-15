package com.cybersicilian.exile_legends.raids;

import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_legends.ExileLegends;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #1284: a band member lays its snare at its feet, once; a townsperson who walks into a snare is held and the snare is
 * spent, while a monster steps over it and leaves it set.
 *
 * <p>The runner walls the one-block template in barriers one block out, two high, roofed or not, so (1, 2, 1) is a
 * barrier until the test clears it: a snare is laid only in a cell it can replace (#1995). The one held is a
 * townsperson, not a vanilla villager: Commons turns a villager away as it joins the world and makes a townsperson of
 * it a tick later ({@code VillagerConversion}), so a villager the test spawns never walks into anything.
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SnareGameTest {
    private SnareGameTest() {}

    @GameTest(template = "empty", skyAccess = true)
    public static void aSnareHoldsATownspersonButNotAMonster(GameTestHelper h) {
        BlockPos personAt = new BlockPos(1, 2, 1), zombieAt = new BlockPos(3, 2, 1);
        for (BlockPos p : new BlockPos[] {personAt, zombieAt}) {
            h.setBlock(p.below(), Blocks.STONE);
            h.setBlock(p, RaidsInit.SNARE.get());
        }
        // Past the template: both stand where entities tick only once their chunk does (Arena).
        Arena.whenLoaded(h, new BlockPos(0, 0, 0), new BlockPos(4, 3, 2), () -> {
            // With free will: a mob without AI never moves, so it never steps into the snare (#1995).
            TownspersonEntity person = CommonsRegistries.TOWNSPERSON.get().create(h.getLevel());
            if (person == null) throw new GameTestAssertException("a townsperson should be made");
            person.moveTo(Vec3.atBottomCenterOf(h.absolutePos(personAt)));
            if (!h.getLevel().addFreshEntity(person)) throw new GameTestAssertException("the townsperson should join the world");
            Mob zombie = h.spawn(EntityType.ZOMBIE, zombieAt);
            h.succeedWhen(() -> {
                h.assertBlockNotPresent(RaidsInit.SNARE.get(), personAt);
                h.assertTrue(person.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "the townsperson should be held");
                h.assertBlockPresent(RaidsInit.SNARE.get(), zombieAt);
                person.discard();
                zombie.discard();
            });
        });
    }

    @GameTest(template = "empty", skyAccess = true)
    public static void aMemberLaysASnareAtItsFeet(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 2, 1);
        h.setBlock(at.below(), Blocks.STONE);
        h.setBlock(at, Blocks.AIR); // the template's barrier wall stands here
        Mob kobold = h.spawnWithNoFreeWill(EntityType.ZOMBIE, at);
        h.runAfterDelay(2, () -> {
            h.assertTrue(ForceHabits.lay(h.getLevel(), kobold, RaidsInit.SNARE.get()), "the first snare should be laid");
            h.assertBlockPresent(RaidsInit.SNARE.get(), at);
            h.assertTrue(kobold.getPersistentData().getBoolean(ForceHabits.LAID), "the member should remember it laid one");
            kobold.discard();
            h.succeed();
        });
    }
}
