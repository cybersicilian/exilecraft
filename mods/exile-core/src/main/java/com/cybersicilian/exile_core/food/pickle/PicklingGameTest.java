package com.cybersicilian.exile_core.food.pickle;

import com.cybersicilian.exile.rules.Pickling;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.food.FoodStacks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The pickling crock's steps (process registry: pickling, #2571): vinegar makes brine for four pieces, eggs go in as
 * far as it covers, the lid shuts itself when the brine is used, and after three days the batch comes out pickled.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class PicklingGameTest {
    private PicklingGameTest() {}

    @GameTest(template = "empty", batch = "exile_pickling")   // alone in its batch: it moves the world's clock
    public static void aSealedCrockPicklesInThreeDays(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        helper.setBlock(at.below(), Blocks.STONE);
        helper.setBlock(at, PickleRegistry.PICKLING_CROCK.get());
        if (!(helper.getBlockEntity(at) instanceof PicklingCrockBlockEntity crock)) {
            helper.fail("no pickling crock block entity");
            return;
        }
        // 1: a bottle of vinegar makes brine for four pieces
        if (!crock.pour() || crock.crock().brine() != Pickling.COVER) {
            helper.fail("a bottle of vinegar should cover " + Pickling.COVER + " pieces, brine " + crock.crock().brine());
            return;
        }
        // 2: one kind of produce, as far as the brine covers; another kind is refused
        ItemStack eggs = new ItemStack(Items.EGG, 6);
        int in = crock.add(eggs);
        if (in != Pickling.COVER || eggs.getCount() != 6 - Pickling.COVER) {
            helper.fail("the brine should take " + Pickling.COVER + " eggs, took " + in);
            return;
        }
        // 3: the brine is used up, so the lid has shut itself
        if (!crock.crock().sealed() || !helper.getBlockState(at).getValue(PicklingCrockBlock.SEALED)) {
            helper.fail("the lid should shut when the brine is used up");
            return;
        }
        ServerLevel clock = helper.getLevel().getServer().overworld();
        long was = clock.getDayTime();
        ServerPlayer cook = MockPlayers.join(helper, "pickler");
        try {
            if (!crock.takeOut(cook).isEmpty()) {
                helper.fail("a batch came out before its days were done");
                return;
            }
            // 4: three days on, the batch comes out pickled
            clock.setDayTime(was + Pickling.DAYS * FoodStacks.TICKS_PER_DAY);
            ItemStack out = crock.takeOut(cook);
            if (out.getCount() != Pickling.COVER || !out.has(PickleRegistry.PICKLED.get())) {
                helper.fail("after " + Pickling.DAYS + " days four pickled pieces should come out, got " + out);
                return;
            }
            if (!crock.food().isEmpty() || crock.crock().sealed()) {
                helper.fail("the emptied crock should stand open and empty");
                return;
            }
            helper.succeed();
        } finally {
            clock.setDayTime(was);
            MockPlayers.leave(cook);
        }
    }
}
