package com.cybersicilian.exile_tinkers.artefact.verb;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.artefact.ArtefactItems;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.monster.CaveSpider;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;

/**
 * The Artefacts' born verbs (#2585, #2586, #2587): every Artefact of Acts 0-10 is built with its verb, and a sample of the verbs
 * do what their lines say (Acts 0-3: the Toll Hammer's third toll, the Gelcutter's unsplit slime, the Verdigris Blade's
 * moss, the Strand-Spinner's line, the Piston Crossbow's shove, the Hedge-Witch's Rod's poison and the Pier-Breaker's
 * pit; Acts 4-7: the Pourer's Cleaver's pour-off, the Quenchblade's wet hits, the Keeper's knives' foothold, the
 * Disarming Staff, the Wroughtnaut's Maul's unplating, the Echo Blade's echo, the Tithe Blade's tithe, the Brand Staff
 * and the Yoke Mace; Acts 8-10: the Rift Axe's banishing, the Chorus Quarterstaff's swap, the Void Lute's lost health,
 * the Shulker Wand's shell, the Selenarch's Horn's ledge, the Overreach Cleaver's hamstring, the Rewinding Blade's
 * memory, the Felling Axe's overhead count and the Count Staff's slow time). Temporary blocks and brought-in mobs keep
 * their time through a save and load (#2593).
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class ArtefactVerbsGameTest {
    private ArtefactVerbsGameTest() {}

    @GameTest(template = "empty")
    public static void everyArtefactIsBornWithItsVerb(GameTestHelper h) {
        List<ModifierId> verbs = ArtefactVerbs.ids();
        // Boss spoils register extra verbs after the Act catalogue. They are not ArtefactItems.
        var catalogue = ArtefactItems.items();
        h.assertTrue(catalogue.size() == 132, "132 artefacts for Acts 0-10, got " + catalogue.size());
        h.assertTrue(verbs.size() >= catalogue.size(), "a born verb for each artefact");
        for (int i = 0; i < catalogue.size(); i++) {
            Item item = catalogue.get(i).get();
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
            // what is there, for the message: the killed slime still alive, its halves, or another test's slimes
            List<String> found = h.getLevel().getEntitiesOfClass(Slime.class, box, Slime::isAlive).stream()
                    .map(s -> EntityType.getKey(s.getType()) + " size " + s.getSize() + (s == slime ? " (the one killed)" : "")
                            + " at " + s.blockPosition() + " lived " + s.tickCount).toList();
            h.assertTrue(found.isEmpty(), "no little slimes, found " + found + "; the killed one: health " + slime.getHealth()
                    + ", removed " + slime.isRemoved() + ", lived " + slime.tickCount + ", death time " + slime.deathTime);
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
        // Pigs, not zombies: the undead ignore poison (#ignores_poison_and_regen), so a zombie never takes it (#2920).
        Pig first = h.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(1, 1, 1));
        Pig second = h.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(3, 1, 1));
        first.addEffect(new MobEffectInstance(MobEffects.POISON, 200, 1));
        h.assertTrue(first.hasEffect(MobEffects.POISON), "the first foe is poisoned");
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

    @GameTest(template = "empty")
    public static void theRiftAxeBanishesOnlyWhatWasSummoned(GameTestHelper h) {
        Pig by = h.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(1, 1, 1));
        Vex vex = h.spawnWithNoFreeWill(EntityType.VEX, new BlockPos(3, 2, 1));
        Zombie z = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 3));
        h.assertTrue(Act8Verbs.banish(vex, by), "a vex is summoned");
        h.assertTrue(vex.isRemoved(), "and it is gone");
        h.assertFalse(Act8Verbs.banish(z, by), "a zombie wasn't summoned");
        h.assertTrue(z.isAlive(), "and it stays");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void theChorusQuarterstaffSwapsPlaces(GameTestHelper h) {
        Zombie a = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 1));
        Zombie b = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(4, 1, 1));
        Vec3 wasA = a.position(), wasB = b.position();
        h.assertTrue(Act8Verbs.swap(a, b), "they swap");
        h.assertTrue(a.position().distanceTo(wasB) < 0.01 && b.position().distanceTo(wasA) < 0.01, "each stands where the other stood");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void theVoidSongTakesAtMostHalfTheMostHealth(GameTestHelper h) {
        Zombie z = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 1));
        float whole = z.getMaxHealth();
        int lost = 0;
        for (int i = 0; i < 30; i++) lost = Act8Verbs.shred(z, h.getLevel().getGameTime());
        h.assertTrue(lost == (int) (whole * Act8Verbs.VOID_MOST), "half of " + whole + " at most, got " + lost);
        h.assertTrue(Math.abs(z.getMaxHealth() - (whole - lost)) < 1.0E-3, "its most health is down by that");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aShelledFoeTakesNoHarm(GameTestHelper h) {
        Zombie z = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 1));
        h.assertTrue(Act8Verbs.shell(z), "it shuts in");
        z.hurt(h.getLevel().damageSources().magic(), 5.0F);
        h.assertTrue(z.getHealth() == z.getMaxHealth(), "nothing gets through");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void theSelenarchsHornFindsOnlyARealDrop(GameTestHelper h) {
        for (int x = 0; x <= 4; x++) {
            for (int z = 0; z <= 4; z++) h.setBlock(new BlockPos(x, 5, z), Blocks.STONE);
        }
        h.setBlock(new BlockPos(7, 5, 2), Blocks.STONE);
        Zombie safe = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(2, 6, 2));
        Zombie edge = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(7, 6, 2));
        h.assertTrue(Act9Verbs.ledge(safe, safe) == null, "the middle of a wide floor has no ledge in reach");
        h.assertTrue(Act9Verbs.ledge(edge, edge) != null, "a lone pillar has one");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aHamstrungFoeCannotJumpOrStepUp(GameTestHelper h) {
        Zombie z = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 1));
        h.assertTrue(Act9Verbs.hamstring(z), "it is hamstrung");
        h.assertTrue(z.getAttributeValue(Attributes.JUMP_STRENGTH) == 0, "no jump");
        h.assertTrue(z.getAttributeValue(Attributes.STEP_HEIGHT) == 0, "no step up");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void theRewindingBladeRemembersTwoSecondsBack(GameTestHelper h) {
        Zombie z = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 1));
        Vec3 a = new Vec3(1, 2, 3), b = new Vec3(4, 5, 6);
        Act10Verbs.remember(z, a, 100);
        Act10Verbs.remember(z, b, 130);
        h.assertTrue(a.equals(Act10Verbs.past(z, 160)), "at 160 ticks, the spot of 100 is the latest 2 seconds back");
        h.assertTrue(b.equals(Act10Verbs.past(z, 170)), "at 170, the spot of 130");
        h.assertTrue(Act10Verbs.past(z, 120) == null, "at 120, nothing is old enough");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void theFellingAxeCountsWhatHangsOverhead(GameTestHelper h) {
        Zombie z = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(2, 1, 2));
        h.assertTrue(Act10Verbs.overhead(z) == 0, "open sky");
        h.setBlock(new BlockPos(2, 3, 2), Blocks.OAK_LOG);
        h.setBlock(new BlockPos(2, 5, 2), Blocks.OAK_LEAVES);
        h.assertTrue(Act10Verbs.overhead(z) == 2, "a log and leaves, got " + Act10Verbs.overhead(z));
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void theCountStaffHalvesAFoesSpeed(GameTestHelper h) {
        Pig by = h.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(1, 1, 1));
        Zombie z = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(3, 1, 1));
        double before = z.getAttributeValue(Attributes.MOVEMENT_SPEED);
        h.assertTrue(Act10Verbs.count(h.getLevel(), z.position(), by) >= 1, "the zombie is caught");
        h.assertTrue(Math.abs(z.getAttributeValue(Attributes.MOVEMENT_SPEED) - before * (1 - Act10Verbs.COUNT_SLOW)) < 1.0E-4, "at half speed");
        h.assertTrue(Act10Verbs.counted(z), "and its shots will be slow");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aTemporaryBlockOutlivesASaveAndGoesWhenDue(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos rel = new BlockPos(2, 2, 2), at = h.absolutePos(rel);
        h.assertTrue(TempBlocks.place(level, at, Blocks.STONE.defaultBlockState(), 20, null), "the block goes in");
        long until = TempBlocks.until(level, at);
        CompoundTag saved = TempBlocks.store(level).save(new CompoundTag(), level.registryAccess());
        level.getDataStorage().set(TempBlocks.NAME, TempBlocks.Store.load(saved, level.registryAccess()));
        h.assertTrue(TempBlocks.until(level, at) == until && TempBlocks.ours(level, at), "after the reload it is still known, with its time");
        h.runAfterDelay(40, () -> {
            h.assertBlockPresent(Blocks.AIR, rel);
            h.assertTrue(TempBlocks.until(level, at) == -1, "and forgotten once gone");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void aBroughtMobComesBackOnlyInItsTimeAndWithItsOwner(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Pig owner = h.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(1, 1, 1));
        Pig gone = h.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(5, 1, 1));
        Zombie live = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 3));
        Zombie spent = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(3, 1, 3));
        Zombie orphan = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(5, 1, 3));
        Brought.add(live, owner, 200);
        Brought.add(spent, owner, 0);
        Brought.add(orphan, gone, 200);
        gone.discard();
        h.assertTrue(Brought.resume(reloaded(EntityType.ZOMBIE, live, level), level), "in its time, with its owner near, it fights on");
        h.assertFalse(Brought.resume(reloaded(EntityType.ZOMBIE, spent, level), level), "its time is up");
        h.assertFalse(Brought.resume(reloaded(EntityType.ZOMBIE, orphan, level), level), "its owner is gone");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aBroodHatchlingPastItsTimeDoesNotComeBack(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Pig owner = h.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(1, 1, 1));
        Zombie foe = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(3, 1, 3));
        CaveSpider live = Act2Verbs.hatch(owner, foe, Act2Verbs.BROOD_TICKS);
        CaveSpider spent = Act2Verbs.hatch(owner, foe, 0);
        h.assertTrue(live != null && spent != null, "the lash hatches spiders");
        h.assertTrue(Brought.owner(live) == owner && Brought.marked(live), "a hatchling is brought, and its time is saved with it");
        h.assertTrue(Brought.resume(reloaded(EntityType.CAVE_SPIDER, live, level), level), "in its time it fights on after a reload");
        h.assertFalse(Brought.resume(reloaded(EntityType.CAVE_SPIDER, spent, level), level), "past its time it never comes back");
        h.succeed();
    }

    /** A copy of {@code m} as it would load again from disk. */
    private static <T extends Mob> T reloaded(EntityType<T> type, T m, ServerLevel level) {
        T back = type.create(level);
        if (back == null) throw new IllegalStateException("no " + type);
        back.load(m.saveWithoutId(new CompoundTag()));
        return back;
    }
}
