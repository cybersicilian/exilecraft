package com.cybersicilian.exile_core.body;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile.rules.world.Contamination.Kind;
import com.cybersicilian.exile_core.body.ExposureTable.Source;
import com.cybersicilian.exile_core.contamination.ContaminationData;
import com.cybersicilian.exile_core.contamination.LandContamination;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #1033: a Geiger counter near a radiating block clicks faster behind less shielding: a stone wall halves the rate,
 * concrete cuts it to an eighth. The source is {@link RadiationGameTest#standIn} (Oritech's fuel port is not in the dev
 * run); held with the pack's own data, where nothing here radiates, the counter reads and stays silent, its needle at
 * rest. #2769: on a chunk at 10 units of land contamination the dial reads 10, past the first mark (1).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class GeigerCounterGameTest {
    private static final GameProfile HOLDER =
            new GameProfile(UUID.fromString("f1e7c400-0000-4000-8000-000000001033"), "geiger_counter_test");

    private static final GameProfile DIAL_HOLDER =
            new GameProfile(UUID.fromString("f1e7c400-0000-4000-8000-000000002769"), "geiger_dial_test");

    private GeigerCounterGameTest() {}

    @GameTest(template = "empty")
    public static void itClicksFasterBehindLessShielding(GameTestHelper helper) {
        Source s = RadiationGameTest.standIn(helper);
        ServerPlayer player = RadiationGameTest.stander(helper, HOLDER);
        double open = clicks(helper, player, s, Blocks.AIR);
        double stone = clicks(helper, player, s, Blocks.STONE);
        double concrete = clicks(helper, player, s, Blocks.WHITE_CONCRETE);
        helper.assertTrue(open > stone && stone > concrete && concrete > 0,
                "open " + open + " > stone " + stone + " > concrete " + concrete + " > 0");
        RadiationGameTest.close(helper, stone, open / 2, "a stone wall halves the clicks");
        RadiationGameTest.close(helper, concrete, open / 8, "concrete, an eighth");

        ItemStack counter = new ItemStack(BodyInit.GEIGER_COUNTER.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, counter);
        player.tickCount = 0;
        counter.inventoryTick(helper.getLevel(), player, 0, true);
        helper.assertTrue(GeigerCounterItem.reading(player) == 0, "no fuel port in the dev run: silent");
        helper.assertTrue(GeigerCounterItem.dial(counter) == 0 && !counter.has(GeigerCounterItem.READING.get()),
                "silent, the needle rests: dial " + GeigerCounterItem.dial(counter));
        helper.succeed();
    }

    /** Its own batch: the chunk it contaminates must not reach the silent test above or the contamination batch. */
    @GameTest(template = "empty", batch = "geiger_dial")
    public static void itsNeedleReadsTenUnitsOfLand(GameTestHelper helper) {
        for (int y = 4; y <= 12; y++) helper.setBlock(new BlockPos(1, y, 1), Blocks.AIR);
        ServerPlayer player = RadiationGameTest.stander(helper, DIAL_HOLDER);
        BlockPos at = player.blockPosition();
        long chunk = LandContamination.chunk(at);
        ItemStack counter = new ItemStack(BodyInit.GEIGER_COUNTER.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, counter);
        try {
            LandContamination.add(helper.getLevel(), at, Kind.SPILL, 10);
            player.tickCount = 0;
            counter.inventoryTick(helper.getLevel(), player, 0, true);
            int dial = GeigerCounterItem.dial(counter);
            helper.assertTrue(dial == 10, "ten units of land, the dial reads ten (past the first mark); got " + dial);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            counter.inventoryTick(helper.getLevel(), player, 0, false);
            helper.assertTrue(GeigerCounterItem.dial(counter) == 0, "put away, the needle falls back to rest");
        } finally {
            ContaminationData.get(helper.getLevel()).clear(chunk);
        }
        helper.succeed();
    }

    private static double clicks(GameTestHelper helper, ServerPlayer player, Source s, Block wall) {
        return RadiationGameTest.added(helper, wall, () -> GeigerCounterItem.clicksPerSecond(player, List.of(s)));
    }
}
