package com.cybersicilian.exile_commons.resident;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A rescued resident lodges, is placed and settles (#2483): once their arrival flag is set the sweep lodges them at
 * the lodge's bed (here a spot in the test plot), and picking a town with a free bedroom on their board moves them
 * in: the town gains them as its specialist, the bedroom is taken, and the lodger leaves the lodge for good.
 */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LodgingsGameTest {
    private static final BlockPos BED = new BlockPos(1, 2, 1), TOWN = new BlockPos(3, 2, 3);

    private LodgingsGameTest() {}

    @GameTest(template = "empty", batch = "lodgings", timeoutTicks = 100)
    public static void aFreedResidentLodgesThenSettlesInTheTownPicked(GameTestHelper helper) {
        Map.Entry<ResourceLocation, ResidentDefinition> rescued = ResidentDefinitions.inArrivalOrder().stream()
                .filter(e -> Lodgings.rescued(e.getValue()) && e.getValue().arrival().flag().isPresent()).findFirst().orElse(null);
        if (rescued == null) {
            helper.fail("no rescued resident (a bound one with an arrival flag) is defined");
            return;
        }
        String id = rescued.getKey().toString();
        String flag = rescued.getValue().arrival().flag().get();
        ServerLevel level = helper.getLevel();
        BlockPos bed = helper.absolutePos(BED);
        Lodgings lodge = Lodgings.get(level.getServer());
        lodge.forget(id);
        BiPredicate<ServerLevel, String> flags = SpecialistArrivals.setFlagPredicate((l, f) -> f.equals(flag));
        Function<ServerLevel, List<BlockPos>> beds = Lodgings.setBeds(l -> List.of(bed));
        try {
            SettlementData data = SettlementData.get(level.getServer());
            SettlementData.Town town = data.found(level, helper.absolutePos(TOWN), "Lodging Test");
            town.settlement.freeBedrooms = 1;
            RoomType room = RoomType.byId(rescued.getValue().room());
            if (room != null) town.settlement.rooms.merge(room, 1, Integer::sum);

            Lodgings.sweep(level.getServer());
            UUID lodgerId = lodge.lodger(id).orElse(null);
            helper.assertTrue(lodgerId != null, id + " was freed but the sweep didn't lodge them");
            helper.assertTrue(level.getEntity(lodgerId) instanceof TownspersonEntity t && t.blockPosition().closerThan(bed, 2),
                    "the lodger should stand at the lodge's bed " + bed);
            helper.assertTrue(Lodgings.lacks(town, rescued.getValue(), id).isEmpty(), "the town should be open to them");

            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            player.setGameMode(GameType.SURVIVAL);
            player.moveTo(bed.getX() + 1.5, bed.getY(), bed.getZ() + 0.5);
            Lodgings.place(player, lodgerId, town.settlement.id);

            helper.assertTrue(town.settlement.people.stream().anyMatch(p -> id.equals(p.specialist)), id + " should live in the town now");
            helper.assertTrue(town.settlement.freeBedrooms == 0, "they should have taken the free bedroom");
            helper.assertFalse(lodge.lodging(id), id + " should have left the lodge");
            helper.assertTrue(level.getEntity(lodgerId) == null, "the lodger should be gone from the lodge");
            Lodgings.sweep(level.getServer());
            helper.assertFalse(lodge.lodging(id), "a placed resident should never lodge again");
            helper.succeed();
        } finally {
            SpecialistArrivals.setFlagPredicate(flags);
            Lodgings.setBeds(beds);
            lodge.forget(id);
        }
    }
}
