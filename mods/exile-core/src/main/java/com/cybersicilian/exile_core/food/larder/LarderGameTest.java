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
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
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
}
