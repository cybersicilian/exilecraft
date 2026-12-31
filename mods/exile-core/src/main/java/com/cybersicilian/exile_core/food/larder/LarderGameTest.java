package com.cybersicilian.exile_core.food.larder;

import com.cybersicilian.exile.rules.Food;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.hunt.pelt.Pelts;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The larder's own done criteria (#706, the in-world check of #2363): a salted cut hung on a real larder for three
 * cellar days comes down Cured, pays its cook Cooking and is safe raw (no poison chance); the same cut three days in a
 * warm room comes down uncured. The days are given to the hooks directly ({@link CuringRack#advance}), as the room
 * read is {@code RoomClimates}' and has its own tests; taking down runs the larder's own path.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class LarderGameTest {
    private static final BlockPos AT = new BlockPos(1, 2, 1);

    private LarderGameTest() {}

    private static ItemStack salted() {
        ItemStack cut = new ItemStack(Items.BEEF);
        cut.set(Pelts.SALTED.get(), Unit.INSTANCE);
        return cut;
    }

    private static LarderBlockEntity larder(GameTestHelper h) {
        h.setBlock(AT.below(), Blocks.STONE);
        h.setBlock(AT, ExileFood.LARDER.get());
        if (!(h.getLevel().getBlockEntity(h.absolutePos(AT)) instanceof LarderBlockEntity be)) throw new AssertionError("no larder block entity");
        return be;
    }

    @GameTest(template = "room7")
    public static void emptyHandTakesDownOneCut(GameTestHelper h) {
        var rack = larder(h);
        var player = MockPlayers.join(h, "RackCook");
        try {
            var at = h.absolutePos(AT);
            player.moveTo(at.north(2).getBottomCenter());
            player.getInventory().clearContent();
            var hit = new BlockHitResult(at.getCenter().relative(Direction.NORTH, 0.499), Direction.NORTH, at, false);
            var hand = InteractionHand.MAIN_HAND;
            var held = salted();
            player.setItemInHand(hand, held);
            player.gameMode.useItemOn(player, h.getLevel(), held, hand, hit);
            h.assertTrue(held.isEmpty() && rack.rack().marks(false).size() == 1, "a salted cut leaves the hand for the hook");
            player.setItemInHand(hand, ItemStack.EMPTY);
            player.gameMode.useItemOn(player, h.getLevel(), ItemStack.EMPTY, hand, hit);
            h.assertTrue(player.getInventory().countItem(Items.BEEF) == 1 && rack.rack().marks(false).isEmpty(),
                    "an empty hand takes one cut off the hook");
        } finally {
            MockPlayers.leave(player);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aCellarCuresACutAndAWarmRoomDoesNot(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        LarderBlockEntity be = larder(h);
        ServerPlayer cook = MockPlayers.join(h, "larder_cook");
        try {
            long today = FoodStacks.today(level);
            h.assertTrue(be.hang(salted()), "a salted cut hangs");
            h.assertFalse(be.hang(new ItemStack(Items.BEEF)), "an unsalted cut doesn't hang");
            be.rack().advance(today + 3, () -> Spoilage.Storage.CELLAR);
            long before = ExileXp.of(cook).xp(Skill.COOKING);
            ItemStack cured = be.takeDown(cook);
            h.assertTrue(cured.is(Items.BEEF) && cured.has(ExileFood.CURED.get()), "three cellar days cure the cut");
            h.assertTrue(ExileXp.of(cook).xp(Skill.COOKING) > before, "taking down a cured cut pays Cooking");
            Food food = FoodStacks.food(cured);
            h.assertTrue(food != null && food.poisonChance() == 0, "a cured cut is safe raw");

            h.assertTrue(be.hang(salted()), "a second cut hangs");
            be.rack().advance(today + 3, () -> Spoilage.Storage.WARM);
            ItemStack warm = be.takeDown(cook);
            h.assertTrue(warm.is(Items.BEEF) && !warm.has(ExileFood.CURED.get()), "three warm days cure nothing");
        } finally {
            MockPlayers.leave(cook);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void onePreserverStocksFourHooks(GameTestHelper h) {
        long day = FoodStacks.today(h.getLevel());
        var owner = java.util.UUID.randomUUID();
        var rack = larder(h);
        for (int i=0;i<4;i++) rack.rack().hang(salted(),day,owner);
        h.assertFalse(rack.issueRations(),"No uncured rations");
        rack.rack().advance(day+3,() -> Spoilage.Storage.CELLAR);
        var saved = rack.rack().save(h.getLevel().registryAccess());
        rack.rack().load(saved,h.getLevel().registryAccess());
        h.assertTrue(rack.issueRations(),"A full cured larder survives a reload");
        h.assertFalse(rack.issueRations(),"No second draw");
        for (int i=0;i<4;i++) rack.rack().hang(salted(),day,i==3 ? java.util.UUID.randomUUID() : owner);
        rack.rack().advance(day+3,() -> Spoilage.Storage.CELLAR);
        h.assertFalse(rack.issueRations(),"One player cannot give away a neighbour's cut");
        h.assertTrue(rack.release().size()==4,"Refused draw keeps the whole rack");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void waxStopsOnlyHungAge(GameTestHelper h) {
        var level = h.getLevel();
        var cheese = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                net.minecraft.resources.ResourceLocation.parse("expandeddelight:cheese_wheel"));
        ItemStack wheel = new ItemStack(cheese);
        h.assertTrue(CuringRack.waxable(wheel),"The pack cheese wheel takes wax");
        wheel.set(ExileFood.STAMP.get(),new com.cybersicilian.exile_core.food.FoodStamp(10,0,0,4,8,true));
        com.cybersicilian.exile_core.skills.OddJobsWaveNinePerks.markPreserved(wheel,
                com.cybersicilian.exile_core.skills.OddJobsWaveNinePerks.WAXED_RIND_KEY);
        var rack = new CuringRack(4);
        rack.hang(wheel,12);
        rack.advance(32,() -> Spoilage.Storage.HOT);
        rack.load(rack.save(level.registryAccess()),level.registryAccess());
        var returned = rack.takeDown(level,null);
        h.assertTrue(returned.get(ExileFood.STAMP.get()).batchDay()==30,"Keeps the two days already spent");
        h.assertTrue(FoodStacks.stage(returned,45)==Spoilage.Stage.ROTTEN,"Ages again after removal");
        h.succeed();
    }
}
