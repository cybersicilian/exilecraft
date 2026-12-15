package com.cybersicilian.exile_core.loot.find;

import com.cybersicilian.exile_core.ExileCore;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A spread find (#3324): each player's things are their own roll (Ian, 2026-12-13), a click takes the one thing aimed
 * at, what one player takes the next still finds, and a spread taken bare gives nothing more.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SpreadGameTest {
    private static final BlockPos TABLE = new BlockPos(1, 1, 1), AT = TABLE.above();
    private static final GameProfile FIRST =
            new GameProfile(UUID.fromString("f1bd5a00-0000-4000-8000-00000000001a"), "spread_first");
    private static final GameProfile SECOND =
            new GameProfile(UUID.fromString("f1bd5a00-0000-4000-8000-00000000001b"), "spread_second");
    private static final Item[] THINGS = {Items.FLINT, Items.WHEAT, Items.SUGAR};

    private SpreadGameTest() {}

    @GameTest(template = "empty")
    public static void oneThingAClickAndEachPlayerTheirOwn(GameTestHelper helper) {
        helper.setBlock(TABLE, Blocks.OAK_PLANKS);
        helper.setBlock(AT, Finds.block(FindBlock.Look.SPREAD));
        if (!(helper.getBlockEntity(AT) instanceof FindBlockEntity find)) {
            helper.fail("the spread has no block entity");
            return;
        }
        // set apart in the slots, as a loot table's roll lands: the spread packs them to the front
        for (int i = 0; i < THINGS.length; i++) find.setFixed(i * 4 + 2, new ItemStack(THINGS[i], i + 1));
        List<String> faults = new ArrayList<>();
        ServerPlayer first = FakePlayerFactory.get(helper.getLevel(), FIRST);
        ServerPlayer second = FakePlayerFactory.get(helper.getLevel(), SECOND);
        BlockPos world = helper.absolutePos(AT);

        if (!find.spread()) faults.add("the spread does not know it is one");
        for (int i = 0; i < THINGS.length; i++) {
            if (!find.laid(first).get(i).is(THINGS[i])) faults.add("slot " + i + " holds " + find.laid(first).get(i) + ", not " + THINGS[i]);
        }
        if (!find.laid(first).get(THINGS.length).isEmpty()) faults.add("more is laid out than was put there");
        if (find.laid(first) == find.laid(second)) faults.add("two players share one roll of the spread");
        if (find.laid(first) != find.laid(first)) faults.add("a player's roll of the spread is not kept");

        // aimed right at the second thing's spot, the click takes that one and only that
        Spread.Spot aim = Spread.spot(world, 1);
        ItemStack got = find.takeNearest(first, aim.x(), aim.z());
        if (!got.is(THINGS[1]) || got.getCount() != 2) faults.add("aimed at the wheat, the first player took " + got);
        if (find.left(first, 1)) faults.add("the wheat is still there for the player who took it");
        if (!find.left(first, 0) || !find.left(first, 2)) faults.add("taking one thing took another too");
        if (!find.left(second, 1)) faults.add("the second player lost what the first took");

        // the rest come one a click, wherever the player aims, and then there is nothing
        int more = 0;
        while (!find.takeNearest(first, 0.5, 0.5).isEmpty() && more < 10) more++;
        if (more != 2) faults.add("the first player took " + more + " more things, not 2");
        if (!find.takeNearest(first, aim.x(), aim.z()).isEmpty()) faults.add("a bare spread gave something");
        int theirs = 0;
        for (int i = 0; i < FindBlockEntity.SLOTS; i++) if (find.left(second, i)) theirs++;
        if (theirs != THINGS.length) faults.add("the second player has " + theirs + " things left, not " + THINGS.length);

        // a crowded spread shows the lowest slot on each spot
        int[] top = Spread.tops(FindBlockEntity.SLOTS, i -> i == 3 || i == 12 || i == 21 || i == 5);
        if (top[3] != 3 || top[5] != 5 || top[0] != -1) faults.add("the tops of a crowded spread are " + java.util.Arrays.toString(top));

        if (faults.isEmpty()) {
            helper.succeed();
            return;
        }
        ExileCore.LOGGER.error("Spread find faults: {}", faults);
        helper.fail(String.join("; ", faults.subList(0, Math.min(6, faults.size()))));
    }
}
