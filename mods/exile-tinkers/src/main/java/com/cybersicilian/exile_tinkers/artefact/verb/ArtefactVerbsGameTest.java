package com.cybersicilian.exile_tinkers.artefact.verb;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.artefact.ArtefactItems;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;

/**
 * The Artefacts' born verbs (#2585, #2586): every Artefact of Acts 0-7 is built with its verb, and a sample of the verbs
 * do what their lines say (Acts 0-3: the Toll Hammer's third toll, the Gelcutter's unsplit slime, the Verdigris Blade's
 * moss, the Strand-Spinner's line, the Piston Crossbow's shove, the Hedge-Witch's Rod's poison and the Pier-Breaker's
 * pit; Acts 4-7: the Pourer's Cleaver's pour-off, the Quenchblade's wet hits, the Keeper's knives' foothold, the
 * Disarming Staff, the Wroughtnaut's Maul's unplating, the Echo Blade's echo, the Tithe Blade's tithe, the Brand Staff
 * and the Yoke Mace).
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class ArtefactVerbsGameTest {
    private ArtefactVerbsGameTest() {}

    @GameTest(template = "empty")
    public static void everyArtefactOfActs0To7IsBornWithItsVerb(GameTestHelper h) {
        List<ModifierId> verbs = ArtefactVerbs.ids();
        h.assertTrue(verbs.size() == 96, "96 born verbs for Acts 0-7, got " + verbs.size());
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

    @GameTest(template = "empty")
    public static void thePourOffDealsTheBurnAtOnce(GameTestHelper h) {
        Zombie z = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 1));
        z.setRemainingFireTicks(100);
        float dealt = Act4Verbs.pourOff(z);
        h.assertTrue(dealt == 5.0F, "five seconds of fire left, five dealt; got " + dealt);
        h.assertFalse(z.isOnFire(), "the fire is out");
        h.assertTrue(z.getHealth() == z.getMaxHealth() - 5.0F, "and the foe took it");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aWettedQuenchbladeHoldsThreeHits(GameTestHelper h) {
        ItemStack blade = new ItemStack(Items.STICK);
        CustomData.update(DataComponents.CUSTOM_DATA, blade, tag -> tag.putInt(Act4Verbs.WET, Act4Verbs.WET_HITS));
        for (int i = 0; i < Act4Verbs.WET_HITS; i++) h.assertTrue(Act4Verbs.douse(blade), "wet hit " + (i + 1));
        h.assertFalse(Act4Verbs.douse(blade), "then it is dry");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void theKeepersKnifeSetsAFoothold(GameTestHelper h) {
        BlockPos at = new BlockPos(2, 2, 2);
        h.assertTrue(Act4Verbs.foothold(h.getLevel(), h.absolutePos(at), Direction.NORTH, null), "the ledge goes in");
        h.assertBlockPresent(Blocks.IRON_TRAPDOOR, at);
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void theDisarmingStaffBreaksWhatAMobHolds(GameTestHelper h) {
        Zombie z = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 1));
        z.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.STICK));
        h.assertTrue(Act4Verbs.disarm(z), "it held something");
        h.assertTrue(z.getMainHandItem().isEmpty(), "now its hand is empty");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void theMaulUnplatesTheHelmetFirst(GameTestHelper h) {
        Zombie z = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 1));
        z.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        z.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.LEATHER_BOOTS));
        h.assertTrue(Act5Verbs.unplate(z), "a piece comes off");
        h.assertTrue(z.getItemBySlot(EquipmentSlot.HEAD).isEmpty(), "the helmet");
        h.assertFalse(z.getItemBySlot(EquipmentSlot.FEET).isEmpty(), "the boots stay");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void anEchoLandsOnlyOnAStillFoe(GameTestHelper h) {
        Zombie z = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 1));
        h.assertTrue(Act6Verbs.echoLands(z, z.position()), "it stood still");
        h.assertFalse(Act6Verbs.echoLands(z, z.position().add(3, 0, 0)), "it moved off");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void theTitheIsATenthOfWhatIsLeft(GameTestHelper h) {
        Zombie z = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 1));
        z.setHealth(20.0F);
        h.assertTrue(Math.abs(Act7Verbs.tithe(z) - 2.0F) < 1.0E-4, "a tenth of 20 is 2");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void theBrandMovesOneHarm(GameTestHelper h) {
        Zombie from = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 1));
        Zombie to = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(3, 1, 1));
        from.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200, 0));
        from.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200, 0));
        h.assertTrue(Act7Verbs.brand(from, to), "there was a harm to move");
        h.assertFalse(from.hasEffect(MobEffects.WEAKNESS), "the weakness left");
        h.assertTrue(to.hasEffect(MobEffects.WEAKNESS), "and went to the target");
        h.assertTrue(from.hasEffect(MobEffects.MOVEMENT_SPEED), "a good effect stays");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void yokedFoesShareHarm(GameTestHelper h) {
        Zombie a = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 1));
        Zombie b = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(3, 1, 1));
        h.assertTrue(Act7Verbs.yoke(a, b), "the two are yoked");
        a.hurt(h.getLevel().damageSources().magic(), 4.0F);
        h.assertTrue(b.getHealth() < b.getMaxHealth(), "harm to one reaches the other");
        h.succeed();
    }
}
