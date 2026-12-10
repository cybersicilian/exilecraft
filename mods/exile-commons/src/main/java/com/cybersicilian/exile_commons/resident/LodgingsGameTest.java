package com.cybersicilian.exile_commons.resident;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.town.Needs;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
    private static final ResourceLocation STAND_IN = ExileCommons.id("test_lodger");

    private LodgingsGameTest() {}

    @GameTest(template = "empty", batch = "lodgings", timeoutTicks = 100)
    public static void aFreedResidentLodgesThenSettlesInTheTownPicked(GameTestHelper helper) {
        Map.Entry<ResourceLocation, ResidentDefinition> found = ResidentDefinitions.inArrivalOrder().stream()
                .filter(e -> Lodgings.rescued(e.getValue()) && e.getValue().arrival().flag().isPresent()).findFirst().orElse(null);
        // The bound residents are Exile Frontier's data; a run of Commons alone stands one in for the test (#2917).
        Runnable unstand = found == null ? ResidentDefinitions.standIn(STAND_IN, standIn()) : () -> {};
        Map.Entry<ResourceLocation, ResidentDefinition> rescued = found != null ? found : Map.entry(STAND_IN, ResidentDefinitions.get(STAND_IN));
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
            unstand.run();
        }
    }

    /** A bound resident freed by a flag, as Exile Frontier's Delver is: the test's own when no such resident is loaded. */
    private static ResidentDefinition standIn() {
        return new ResidentDefinition("Lodger", 100, Optional.empty(), Optional.empty(), Optional.empty(), "bedroom",
                Optional.empty(), new ResidentDefinition.Arrival("flag", List.of(), Optional.of("rescued/test_lodger"), List.of()),
                List.of(), List.of(), List.of(), new ResidentDefinition.Dialogue(List.of(), List.of(), List.of()),
                Optional.of(new ResidentDefinition.Bound(ResourceLocation.withDefaultNamespace("ancient_city"),
                        ExileCommons.id("test_lodger"))),
                new ResidentDefinition.Traits(List.of(), List.of(), Optional.empty(), Needs.Weights.EVEN));
    }
}
