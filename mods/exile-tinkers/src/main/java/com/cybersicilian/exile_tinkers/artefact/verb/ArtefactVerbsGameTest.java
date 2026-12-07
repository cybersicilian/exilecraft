package com.cybersicilian.exile_tinkers.artefact.verb;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.artefact.ArtefactItems;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;

/**
 * The Artefacts' born verbs (#2585): every Artefact of Acts 0-3 is built with its verb, and a sample of the verbs do
 * what their lines say (the Toll Hammer's third toll, the Gelcutter's unsplit slime, the Verdigris Blade's moss, the
 * Strand-Spinner's line, the Piston Crossbow's shove, the Hedge-Witch's Rod's poison and the Pier-Breaker's pit).
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class ArtefactVerbsGameTest {
    private ArtefactVerbsGameTest() {}

    @GameTest(template = "empty")
    public static void everyEarlyArtefactIsBornWithItsVerb(GameTestHelper h) {
        List<ModifierId> verbs = ArtefactVerbs.ids();
        h.assertTrue(verbs.size() == 48, "48 born verbs for Acts 0-3, got " + verbs.size());
        for (int i = 0; i < verbs.size(); i++) {
            Item item = ArtefactItems.items().get(i).get();
            h.assertTrue(item instanceof IModifiable, item + " is a Tinkers tool");
            ItemStack built = ToolBuildHandler.buildItemRandomMaterials((IModifiable) item, h.getLevel().getRandom());
            h.assertTrue(ModifierUtil.getModifierLevel(built, verbs.get(i)) == 1, item + " is born with " + verbs.get(i));
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void theTollHammerRingsEveryThirdHit(GameTestHelper h) {
        Zombie z = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 1));
        h.assertFalse(Act1Verbs.toll(z), "the first hit doesn't ring");
        h.assertFalse(Act1Verbs.toll(z), "nor the second");
        h.assertTrue(Act1Verbs.toll(z), "the third rings");
        h.assertFalse(Act1Verbs.toll(z), "and the count starts over");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void aGelcutSlimeDoesNotSplit(GameTestHelper h) {
        Slime slime = h.spawnWithNoFreeWill(EntityType.SLIME, new BlockPos(2, 2, 2));
        slime.setSize(2, true);
        slime.getPersistentData().putBoolean(Act1Verbs.GELCUT_TAG, true);
        slime.kill();
        h.runAfterDelay(40, () -> {
            AABB box = new AABB(h.absolutePos(BlockPos.ZERO)).inflate(8);
            h.assertTrue(h.getLevel().getEntitiesOfClass(Slime.class, box, Slime::isAlive).isEmpty(), "no little slimes");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void aMossedFoeCannotHeal(GameTestHelper h) {
        Zombie z = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 1));
        z.setHealth(10);
        Act3Verbs.moss(z);
        z.heal(5);
        h.assertTrue(z.getHealth() == 10, "moss stops the heal");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aTiedFoeCountsAsWebbed(GameTestHelper h) {
        Zombie z = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 1));
        h.assertFalse(Act2Verbs.webbed(z), "a free foe isn't webbed");
        Act2Verbs.tie(z);
        h.assertTrue(Act2Verbs.webbed(z), "a Strand-Spinner's line webs it, for Strandcutter and Brood Lash");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void thePistonShovesByDistance(GameTestHelper h) {
        Pig near = h.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(1, 1, 1));
        Pig far = h.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(1, 1, 13));
        Zombie shooter = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 4));
        h.assertTrue(Math.abs(Act3Verbs.shove(near, shooter) - 1.0) < 1.0E-3, "3 blocks off: one block of shove");
        h.assertTrue(Math.abs(Act3Verbs.shove(far, shooter) - 3.0) < 1.0E-3, "9 blocks off: three");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void theRodDrawsPoisonAndGivesItOn(GameTestHelper h) {
        Zombie first = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 1));
        Zombie second = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(3, 1, 1));
        first.addEffect(new MobEffectInstance(MobEffects.POISON, 200, 1));
        ItemStack rod = new ItemStack(Items.STICK);
        Act0Verbs.drawOrGive(rod, first, null);
        h.assertFalse(first.hasEffect(MobEffects.POISON), "the poison is drawn out");
        Act0Verbs.drawOrGive(rod, second, null);
        MobEffectInstance given = second.getEffect(MobEffects.POISON);
        h.assertTrue(given != null && given.getAmplifier() == 1, "the next foe takes it, at its level");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void thePierBreakerOpensTwoStone(GameTestHelper h) {
        BlockPos top = new BlockPos(2, 3, 2);
        h.setBlock(top, Blocks.STONE);
        h.setBlock(top.below(), Blocks.STONE);
        h.setBlock(top.below(2), Blocks.STONE);
        int opened = Act3Verbs.pit(h.getLevel(), h.absolutePos(top), null);
        h.assertTrue(opened == Act3Verbs.PIT_DEPTH, "two blocks open, got " + opened);
        h.assertBlockPresent(Blocks.AIR, top);
        h.assertBlockPresent(Blocks.AIR, top.below());
        h.assertBlockPresent(Blocks.STONE, top.below(2));
        h.succeed();
    }
}
