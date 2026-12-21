package com.cybersicilian.exile_core.variant;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.event.MobLevels;
import com.cybersicilian.exile_core.gametest.Arena;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The variant rules on a real level (#2182): both rules load from data, every trait of each takes hold on a mob with
 * its rule's band and glow, and the verbs run: a splitter dies into two, a shard flies at its target, a bolt sours the
 * block it strikes, a frenzied mob quickens. The shardling lives in Frontier, so the split test splits into silverfish.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class VariantGameTest {
    private static final BlockPos LO = new BlockPos(-3, 0, -3), HI = new BlockPos(9, 6, 5);
    private static final int LEVEL = 10;

    private VariantGameTest() {}

    private static VariantRules.Rule rule(String variant) {
        Optional<VariantRules.Rule> r = VariantRules.INSTANCE.named(variant);
        if (r.isEmpty()) throw new GameTestAssertException("the " + variant + " rule should load from data");
        return r.get();
    }

    /** A rule like {@code base} with {@code splitInto} and {@code soursTo} given, for verbs whose targets live elsewhere. */
    private static VariantRules.Rule with(VariantRules.Rule base, String splitInto, String soursTo) {
        return new VariantRules.Rule(base.variant(), base.traits(), base.rolls(), base.blocks(), base.biomes(), base.flag(),
                base.night(), base.afterFlag(), base.afterRolls(), base.bandUp(), base.glow(), splitInto, soursTo, base.drop(),
                base.apothic());
    }

    private static Zombie still(GameTestHelper helper, BlockPos at) {
        Zombie z = helper.spawn(EntityType.ZOMBIE, at);
        z.setNoAi(true);
        z.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 600));
        z.getPersistentData().putInt(MobLevels.TAG, LEVEL);
        return z;
    }

    /** One Dissonant and one Starborn mob of each trait in its rule's table: variant, trait, band and glow written. */
    @GameTest(template = "empty")
    public static void everyTraitOfBothVariantsTakesHold(GameTestHelper helper) {
        Arena.whenLoaded(helper, LO, HI, () -> {
            VariantRules.Rule dissonant = rule("dissonant"), starborn = rule("starborn");
            if (!dissonant.traits().contains(Variants.Trait.SPLIT)) helper.fail("Dissonant mobs can split (into shardlings)");
            if (!starborn.traits().contains(Variants.Trait.FRENZY) || !starborn.glow() || starborn.bandUp() != 1) {
                helper.fail("Starborn mobs glow, come a band up and can frenzy");
            }
            for (VariantRules.Rule r : List.of(dissonant, starborn)) {
                for (Variants.Trait t : r.traits()) {
                    Zombie z = still(helper, new BlockPos(1, 2, 1));
                    MobTraits.apply(z, r, List.of(t));
                    if (!MobTraits.variant(z).equals(Optional.of(r.variant()))) helper.fail(r.variant() + " not written on the mob");
                    if (!MobTraits.traits(z).equals(List.of(t))) helper.fail(r.variant() + " should carry " + t.id());
                    int lv = z.getPersistentData().getInt(MobLevels.TAG);
                    if (lv != Variants.bandUp(LEVEL, r.bandUp())) helper.fail(r.variant() + " level " + lv + " is not its band");
                    if (z.getPersistentData().getCompound(MobTraits.TAG).getBoolean("glow") != r.glow()) helper.fail(r.variant() + " glow");
                    z.discard();
                }
            }
            helper.succeed();
        });
    }

    /**
     * An Apotheosis elite or invader takes a verb (ApothicVerbs): the {@code apothic} row loads, never holds by place, and
     * an elite-marked mob joining the level carries one of its traits; a Dissonant elite keeps its variant and gains one.
     */
    @GameTest(template = "empty")
    public static void apothicElitesTakeAVerb(GameTestHelper helper) {
        Arena.whenLoaded(helper, LO, HI, () -> {
            Optional<VariantRules.Rule> row = VariantRules.INSTANCE.apothic();
            if (row.isEmpty()) throw new GameTestAssertException("the apothic row should load from data");
            VariantRules.Rule r = row.get();
            if (r.traits().isEmpty() || r.holds(helper.getLevel(), helper.absolutePos(new BlockPos(1, 2, 1)))) {
                helper.fail("the apothic row has verbs and never holds by place");
            }
            // Marked as Apotheosis marks an elite at spawn, then added, so it joins the level as one does.
            Zombie elite = EntityType.ZOMBIE.create(helper.getLevel());
            if (elite == null) throw new GameTestAssertException("no zombie");
            elite.moveTo(helper.absolutePos(new BlockPos(1, 2, 1)), 0F, 0F);
            elite.setNoAi(true);
            elite.getPersistentData().putString(ApothicVerbs.ELITE, "apotheosis:overworld/undead_knight");
            helper.getLevel().addFreshEntity(elite);
            if (!MobTraits.variant(elite).equals(Optional.of(r.variant())) || MobTraits.traits(elite).isEmpty()
                    || !r.traits().containsAll(MobTraits.traits(elite)) || !elite.getPersistentData().getBoolean(ApothicVerbs.DONE)) {
                helper.fail("an elite joining the level should carry a verb of the apothic row, got " + MobTraits.traits(elite));
            }
            Zombie dissonant = still(helper, new BlockPos(3, 2, 1));
            MobTraits.apply(dissonant, rule("dissonant"), List.of(Variants.Trait.SHARD_SHOT));
            ApothicVerbs.grant(dissonant, r, helper.getLevel());
            List<Variants.Trait> got = MobTraits.traits(dissonant);
            if (!MobTraits.variant(dissonant).equals(Optional.of("dissonant")) || got.size() != 2 || !got.contains(Variants.Trait.SHARD_SHOT)) {
                helper.fail("a Dissonant elite keeps its variant and gains one verb, got " + got);
            }
            elite.discard();
            dissonant.discard();
            helper.succeed();
        });
    }

    /**
     * A Dissonant splitter dies into two of its rule's kind. The two are counted in the tick of the death: they are
     * ordinary monsters, not held as {@code helper.spawn}'s are, so a mock player another test left more than 128
     * blocks off (never logged out, and {@code Mob.checkDespawn} asks for the nearest player in the whole level) has
     * them despawn on their first tick, which is what the old count two ticks later read as "got 0".
     */
    @GameTest(template = "empty")
    public static void aSplitterDiesIntoTwo(GameTestHelper helper) {
        Arena.whenLoaded(helper, LO, HI, () -> {
            BlockPos at = new BlockPos(1, 2, 1);
            AABB box = new AABB(helper.absolutePos(at)).inflate(3);
            int before = helper.getLevel().getEntitiesOfClass(Silverfish.class, box).size();
            Zombie z = still(helper, at);
            MobTraits.apply(z, with(rule("dissonant"), "minecraft:silverfish", ""), List.of(Variants.Trait.SPLIT));
            z.kill();
            List<Silverfish> born = helper.getLevel().getEntitiesOfClass(Silverfish.class, box);
            int split = born.size() - before;
            if (split != 2) {
                net.minecraft.world.entity.player.Player near = helper.getLevel().getNearestPlayer(z, -1.0);
                helper.fail("a splitter should die into two, got " + split + " in the tick of its death (" + before
                        + " silverfish there before; the splitter dead " + z.isDeadOrDying() + ", health " + z.getHealth()
                        + ", removed " + z.isRemoved() + ", its traits " + MobTraits.traits(z) + ", its tag "
                        + z.getPersistentData().getCompound(MobTraits.TAG) + ", difficulty " + helper.getLevel().getDifficulty()
                        + ", nearest player " + (near == null ? "none" : (int) near.distanceTo(z) + " blocks off") + ")");
                return;
            }
            for (Silverfish s : born) {
                if (!s.isAlive()) helper.fail("a split child should be born alive: " + s);
            }
            helper.succeed();
        });
    }

    /** A shard-shooter in range and in sight of its target fires its own shard, not an arrow. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aShardShooterFiresAShard(GameTestHelper helper) {
        Arena.whenLoaded(helper, LO, HI, () -> {
            Arena.open(helper, new BlockPos(-1, 1, -1), new BlockPos(8, 5, 2));
            for (int x = -1; x <= 8; x++) helper.setBlock(new BlockPos(x, 1, 0), Blocks.STONE);
            Zombie z = still(helper, new BlockPos(0, 2, 0));
            ArmorStand stand = helper.spawn(EntityType.ARMOR_STAND, new BlockPos(7, 2, 0));
            MobTraits.apply(z, rule("dissonant"), List.of(Variants.Trait.SHARD_SHOT));
            z.setTarget(stand);
            AABB box = AABB.encapsulatingFullBlocks(helper.absolutePos(new BlockPos(-2, 0, -2)), helper.absolutePos(new BlockPos(9, 6, 3)));
            helper.succeedWhen(() -> {
                if (helper.getLevel().getEntitiesOfClass(VariantShot.class, box, s -> !s.bolt()).isEmpty()) {
                    throw new GameTestAssertException("no shard fired yet");
                }
            });
        });
    }

    /** A souring bolt that strikes a block turns it to its rule's ground. */
    @GameTest(template = "empty")
    public static void aSouringBoltSoursTheBlockItStrikes(GameTestHelper helper) {
        Arena.whenLoaded(helper, LO, HI, () -> {
            BlockPos ground = new BlockPos(2, 1, 2);
            Arena.open(helper, new BlockPos(1, 1, 1), new BlockPos(3, 5, 3));
            helper.setBlock(ground, Blocks.STONE);
            BlockPos from = helper.absolutePos(new BlockPos(2, 4, 2));
            VariantShot bolt = new VariantShot(helper.getLevel(), from.getX() + 0.5, from.getY() + 0.5, from.getZ() + 0.5, "minecraft:end_stone");
            bolt.shoot(0, -1, 0, 1.0F, 0F);
            helper.getLevel().addFreshEntity(bolt);
            helper.succeedWhenBlockPresent(Blocks.END_STONE, ground);
        });
    }

    /** A frenzied mob below half health quickens and hits harder, once. */
    @GameTest(template = "empty")
    public static void aFrenzyTurnsBelowHalfHealth(GameTestHelper helper) {
        Arena.whenLoaded(helper, LO, HI, () -> {
            Zombie z = still(helper, new BlockPos(1, 2, 1));
            MobTraits.apply(z, rule("starborn"), List.of(Variants.Trait.FRENZY));
            z.setHealth(z.getMaxHealth() / 2 - 1);
            helper.succeedWhen(() -> {
                if (!z.hasEffect(MobEffects.MOVEMENT_SPEED) || !z.hasEffect(MobEffects.DAMAGE_BOOST)) {
                    throw new GameTestAssertException("no frenzy yet");
                }
                z.discard();
            });
        });
    }

    /** Act-keyed affix table gates tricks by act, syncs the overhead icon, and drives shielding/hushed/burning/rallying (#3373, #3425). */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void actKeyedAffixTableOpensAndIconsWork(GameTestHelper helper) {
        Arena.whenLoaded(helper, LO, HI, () -> {
            VariantRules.Rule apothic = rule("apothic");
            helper.assertTrue(Variants.forAct(List.of(Variants.Trait.CHARGED), 1).isEmpty(),
                    "a row with only later traits stays closed");
            helper.assertTrue(apothic.traitsForAct(1).contains(Variants.Trait.BURNING), "Act 1 opens burning");
            helper.assertTrue(apothic.traitsForAct(1).contains(Variants.Trait.VENOMOUS), "Act 1 opens venomous");
            helper.assertFalse(apothic.traitsForAct(1).contains(Variants.Trait.CHARGED), "Act 1 excludes charged");
            helper.assertFalse(apothic.traitsForAct(1).contains(Variants.Trait.BULWARK), "Act 1 excludes bulwark");
            helper.assertTrue(apothic.traitsForAct(3).contains(Variants.Trait.CHARGED), "Act 3 opens charged");
            helper.assertTrue(apothic.traitsForAct(4).contains(Variants.Trait.BULWARK), "Act 4 opens bulwark");
            helper.assertTrue(apothic.traitsForAct(5).contains(Variants.Trait.SHIELDING), "Act 5 opens shielding");
            helper.assertTrue(apothic.traitsForAct(5).contains(Variants.Trait.RALLYING), "Act 5 opens rallying");
            helper.assertTrue(apothic.traitsForAct(6).contains(Variants.Trait.HUSHED), "Act 6 opens hushed");
            helper.assertFalse(apothic.traitsForAct(6).contains(Variants.Trait.SIPHONING), "Act 6 excludes siphoning");
            helper.assertTrue(apothic.traitsForAct(7).contains(Variants.Trait.SIPHONING), "Act 7 opens siphoning");
            helper.assertFalse(apothic.traitsForAct(7).contains(Variants.Trait.DISPLACING), "Act 7 excludes displacing");
            helper.assertTrue(apothic.traitsForAct(8).contains(Variants.Trait.FRENZY), "Act 8 opens frenzy");
            helper.assertTrue(apothic.traitsForAct(8).contains(Variants.Trait.DISPLACING), "Act 8 opens displacing");

            Zombie shielder = still(helper, new BlockPos(1, 2, 1));
            Zombie packmate = still(helper, new BlockPos(3, 2, 1));
            MobTraits.apply(shielder, apothic, List.of(Variants.Trait.SHIELDING, Variants.Trait.RALLYING));
            MobTraits.apply(packmate, apothic, List.of(Variants.Trait.HUSHED));
            helper.assertTrue(MobTraits.iconTrait(shielder).equals(Optional.of(Variants.Trait.SHIELDING)),
                    "synced overhead icon reflects primary affix");
            helper.assertTrue(packmate.isSilent(), "hushed mobs are silent");
            helper.succeedWhen(() -> {
                if (!packmate.hasEffect(MobEffects.DAMAGE_RESISTANCE) || !packmate.hasEffect(MobEffects.DAMAGE_BOOST)) {
                    throw new GameTestAssertException("shielding/rallying has not buffed its packmate yet");
                }
                shielder.discard();
                packmate.discard();
            });
        });
    }
}
