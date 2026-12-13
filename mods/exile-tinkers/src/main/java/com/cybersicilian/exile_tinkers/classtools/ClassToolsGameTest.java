package com.cybersicilian.exile_tinkers.classtools;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.CombatEvents;
import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.modifier.FightVerbsGameTest;
import com.cybersicilian.exile_tinkers.modifier.TinkersModifiers;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.helper.ToolAttackUtil;
import slimeknights.tconstruct.library.tools.item.ranged.ModifiableCrossbowItem;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * The class tool types (#542): each builds from its parts and is born with its verb; the whip trains Summoning and the
 * blunt pair Warrior; a mace hit dents an armoured foe; a whip crack turns your wolf on the foe; a horn call rallies and
 * trains Performance; a flail turn strikes every foe round you (#2488); a repeater racks its magazine, then must be drawn.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class ClassToolsGameTest {
    private static final ModifierId THROWING = new ModifierId("tconstruct", "throwing");
    private static final ModifierId LOYAL = new ModifierId("tconstruct", "loyal");
    private static final ModifierId BLOCKING = new ModifierId("tconstruct", "blocking");

    /** A tool's born trait and its parts' materials, in its definition's order. */
    private record Spec(ModifierId trait, List<String> materials) {}

    private static final Map<String, Spec> TOOLS = Map.of(
            "sling", new Spec(TinkersModifiers.SLINGING, List.of("tconstruct:string", "tconstruct:leather")),
            "quarterstaff", new Spec(BLOCKING, List.of("tconstruct:iron", "tconstruct:iron", "tconstruct:wood")),
            "mace", new Spec(TinkersModifiers.DENTING, List.of("tconstruct:iron", "tconstruct:wood")),
            "throwing_knife", new Spec(THROWING, List.of("tconstruct:iron", "tconstruct:leather")),
            "chakram", new Spec(LOYAL, List.of("tconstruct:iron", "tconstruct:iron", "tconstruct:leather")),
            "whip", new Spec(TinkersModifiers.MARKING, List.of("tconstruct:string", "tconstruct:wood", "tconstruct:iron")),
            "brass_horn", new Spec(TinkersModifiers.CALL, List.of("tconstruct:copper", "tconstruct:iron")),
            "lute", new Spec(TinkersModifiers.SONG, List.of("tconstruct:wood", "tconstruct:string")),
            "flail", new Spec(TinkersModifiers.WHIRLING, List.of("tconstruct:iron", "tconstruct:iron", "tconstruct:wood")));

    private ClassToolsGameTest() {
    }

    static ItemStack tool(GameTestHelper helper, String name) {
        return FightVerbsGameTest.build(helper, ExileTinkers.MODID + ":" + name,
                TOOLS.get(name).materials().toArray(String[]::new));
    }

    @GameTest(template = "empty")
    public static void eachClassToolIsBornWithItsVerb(GameTestHelper helper) {
        TOOLS.forEach((name, spec) -> {
            ItemStack built = tool(helper, name);
            helper.assertFalse(built.isEmpty(), name + " builds from its parts");
            helper.assertTrue(ToolStack.from(built).getModifierLevel(spec.trait()) >= 1, name + " is born with " + spec.trait());
        });
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void eachClassToolTrainsItsSkill(GameTestHelper helper) {
        helper.assertTrue(CombatEvents.classOf(tool(helper, "whip")) == Skill.SUMMONING, "a whip trains Summoning");
        helper.assertTrue(CombatEvents.classOf(tool(helper, "mace")) == Skill.WARRIOR, "a mace trains Warrior");
        helper.assertTrue("blunt".equals(CombatEvents.meleeKind(tool(helper, "quarterstaff"))), "a quarterstaff is blunt");
        helper.assertTrue("sharp".equals(CombatEvents.meleeKind(tool(helper, "throwing_knife"))), "a throwing knife is a blade");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void aMaceHitDentsArmour(GameTestHelper helper) {
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 1));
        TestPlayers.TestPlayer player = TestPlayers.spawn(helper, new Vec3(2.5, 1, 1.5), "mace_test");
        ItemStack mace = tool(helper, "mace");
        player.setItemInHand(InteractionHand.MAIN_HAND, mace);
        int before = zombie.getArmorValue();
        ToolAttackUtil.attackEntity(ToolStack.from(mace), player, InteractionHand.MAIN_HAND, zombie, ToolAttackUtil.NO_COOLDOWN, false);
        MobEffectInstance dent = zombie.getEffect(ClassTools.dented());
        helper.assertTrue(before <= 0 || dent != null, "an armoured zombie is dented");
        helper.assertTrue(before <= 0 || zombie.getArmorValue() < before, "and has less armour");
        TestPlayers.remove(player);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void aFlailTurnStrikesEveryFoeRoundYouButNotYourWolf(GameTestHelper helper) {
        TestPlayers.TestPlayer player = TestPlayers.spawn(helper, helper.absoluteVec(new Vec3(3.5, 1, 3.5)), "flail_test");
        Zombie west = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 3));
        Zombie east = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(5, 1, 3));
        Zombie far = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(3, 1, 9));
        Wolf wolf = helper.spawn(EntityType.WOLF, new BlockPos(3, 1, 5));
        wolf.tame(player);
        ItemStack flail = tool(helper, "flail");
        player.setItemInHand(InteractionHand.MAIN_HAND, flail);
        int struck = WhirlingModifier.strike(ToolStack.from(flail), player, InteractionHand.MAIN_HAND, 1.0F);
        helper.assertTrue(struck == 2, "one turn strikes the two zombies in reach, not the far one or the wolf: " + struck);
        helper.assertTrue(west.getHealth() < west.getMaxHealth() && east.getHealth() < east.getMaxHealth(), "both are hurt");
        helper.assertTrue(far.getHealth() == far.getMaxHealth() && wolf.getHealth() == wolf.getMaxHealth(), "the rest are not");
        helper.assertTrue(WhirlingModifier.turn(WhirlingModifier.WIND_UP - 1, 12) == -1, "nothing lands during the wind-up");
        helper.assertTrue(WhirlingModifier.momentum(0) < WhirlingModifier.momentum(2)
                && WhirlingModifier.momentum(10) == 1.0F, "turns gather momentum up to a full blow");
        float first = WhirlingModifier.cooldownFor(WhirlingModifier.momentum(0));
        helper.assertTrue(Math.abs(0.2F + 0.8F * first * first - WhirlingModifier.START) < 0.001F
                && WhirlingModifier.cooldownFor(1.0F) == 1.0F, "the first turn lands the stated share of a blow");
        TestPlayers.remove(player);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void aRepeaterRacksItsMagazineThenNeedsDrawing(GameTestHelper helper) {
        TestPlayers.TestPlayer player = TestPlayers.spawn(helper, helper.absoluteVec(new Vec3(2.5, 1, 2.5)), "repeater_test");
        ItemStack repeater = FightVerbsGameTest.build(helper, ExileTinkers.MODID + ":repeater",
                "tconstruct:wood", "tconstruct:wood", "tconstruct:string");
        helper.assertTrue(repeater.getItem() instanceof RepeaterItem, "the repeater builds");
        RepeaterItem item = (RepeaterItem) repeater.getItem();
        player.setItemInHand(InteractionHand.MAIN_HAND, repeater);
        player.getInventory().add(new ItemStack(Items.ARROW, 8));
        ToolStack tool = ToolStack.from(repeater);
        tool.getPersistentData().putInt(RepeaterItem.KEY_MAGAZINE, 1);
        helper.assertTrue(RepeaterItem.rack(tool, repeater, player, item.getSupportedHeldProjectiles()), "a bolt is racked");
        helper.assertTrue(RepeaterItem.loaded(tool) && player.getInventory().countItem(Items.ARROW) == 7, "from the ammo");
        helper.assertFalse(RepeaterItem.rack(tool, repeater, player, item.getSupportedHeldProjectiles()),
                "nothing is racked over a loaded bolt");
        tool.getPersistentData().remove(ModifiableCrossbowItem.KEY_CROSSBOW_AMMO);   // as a shot would
        helper.assertFalse(RepeaterItem.rack(tool, repeater, player, item.getSupportedHeldProjectiles()),
                "an empty magazine racks nothing: draw again");
        TestPlayers.remove(player);
        helper.succeed();
    }

    /** #2622: a real draw (use, then release at full charge) loads the groove and fills the magazine. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void aFullDrawFillsTheRepeatersMagazine(GameTestHelper helper) {
        TestPlayers.TestPlayer player = TestPlayers.spawn(helper, helper.absoluteVec(new Vec3(2.5, 1, 2.5)), "repeater_draw");
        ItemStack repeater = FightVerbsGameTest.build(helper, ExileTinkers.MODID + ":repeater",
                "tconstruct:wood", "tconstruct:wood", "tconstruct:string");
        RepeaterItem item = (RepeaterItem) repeater.getItem();
        player.setItemInHand(InteractionHand.MAIN_HAND, repeater);
        player.getInventory().add(new ItemStack(Items.ARROW, 8));
        item.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        item.releaseUsing(repeater, helper.getLevel(), player, 0);   // held to the end of the use: fully drawn
        ToolStack tool = ToolStack.from(repeater);
        helper.assertTrue(RepeaterItem.loaded(tool), "a full draw loads a bolt");
        helper.assertTrue(tool.getPersistentData().getInt(RepeaterItem.KEY_MAGAZINE) == RepeaterItem.MAGAZINE,
                "and fills the magazine, got " + tool.getPersistentData().getInt(RepeaterItem.KEY_MAGAZINE));
        helper.assertTrue(player.getInventory().countItem(Items.ARROW) == 7, "one bolt left the ammo");
        TestPlayers.remove(player);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void aWhipCrackSetsYourWolfOnTheFoe(GameTestHelper helper) {
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 1));
        Wolf wolf = helper.spawn(EntityType.WOLF, new BlockPos(3, 1, 3));
        // TestPlayers.spawn takes an absolute position: beside the wolf in the test's own space (#2458).
        TestPlayers.TestPlayer player = TestPlayers.spawn(helper, helper.absoluteVec(new Vec3(2.5, 1, 1.5)), "whip_test");
        wolf.tame(player);
        int turned = MarkingModifier.mark(player, zombie);
        helper.assertTrue(turned == 1 && wolf.getTarget() == zombie, "the wolf turns on the marked zombie");
        TestPlayers.remove(player);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void aHornCallRalliesAndTrainsPerformance(GameTestHelper helper) {
        // Joined players, not FakePlayers: a FakePlayer trains nothing (ExileXp.award, machines), #2458.
        ServerPlayer bard = MockPlayers.join(helper, "horn_test");
        ServerPlayer friend = MockPlayers.join(helper, "horn_friend");
        Vec3 at = helper.absoluteVec(new Vec3(1.5, 1, 1.5)), near = helper.absoluteVec(new Vec3(4.5, 1, 4.5));
        bard.teleportTo(at.x, at.y, at.z);
        friend.teleportTo(near.x, near.y, near.z);
        double before = ExileXp.of(bard).xp(Skill.PERFORMANCE);
        int heard = Earshot.play(bard, CallModifier.RANGE, MobEffects.DAMAGE_BOOST, CallModifier.RALLY_TICKS, false, 3.0);
        helper.assertTrue(heard == 2, "the bard and the friend hear the call");
        helper.assertTrue(friend.hasEffect(MobEffects.DAMAGE_BOOST), "the friend is rallied");
        helper.assertTrue(ExileXp.of(bard).xp(Skill.PERFORMANCE) > before, "the call trains Performance");
        MockPlayers.leave(friend);
        MockPlayers.leave(bard);
        helper.succeed();
    }
}
