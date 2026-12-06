package com.cybersicilian.exile_frontier.town;

import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #11 / #25 acceptance: Frontier's Wayfinder, Peddler and Mender arrive through Commons' dawn step from Frontier's
 * townsfolk JSON alone (no Frontier resident code), and each spawns as a Commons {@link TownspersonEntity}.
 * Wayfinder is {@code always}; Peddler needs a player in town holding a coin; Mender one holding a potion.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ArrivalGameTest {
    private static final List<String> EXPECTED =
            List.of("exile_frontier:wayfinder", "exile_frontier:peddler", "exile_frontier:mender");

    private ArrivalGameTest() {}

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void frontierSpecialistsArriveThroughCommons(GameTestHelper helper) {
        var level = helper.getLevel();
        MinecraftServer server = level.getServer();
        BlockPos center = helper.absolutePos(new BlockPos(1, 1, 1));
        SettlementData data = SettlementData.get(server);
        SettlementData.Town town = data.found(level, center, "Arrival Test");
        town.settlement.freeBedrooms = 8;
        for (Commodity c : DailyTick.goods.all()) {
            if (c.food()) town.settlement.market.addStock(c.id(), 500);
        }
        // A listed player in town: the "holding" rule reads only listed players' level, position and inventory.
        ServerPlayer player = MockPlayers.join(helper, "arrival");
        player.teleportTo(center.getX() + 0.5, center.getY(), center.getZ() + 0.5);
        player.getInventory().clearContent();

        long day = Math.max(0, data.lastDay()) + 1;
        String wayfinder = dawn(server, data, town, day++);
        player.getInventory().add(new ItemStack(BuiltInRegistries.ITEM.get(
                ResourceLocation.parse("exile_commons:garnet_bead"))));
        String peddler = dawn(server, data, town, day++);
        player.getInventory().clearContent();
        player.getInventory().add(new ItemStack(Items.POTION));
        String mender = dawn(server, data, town, day);
        MockPlayers.leave(player);

        check(helper, EXPECTED.get(0), wayfinder);
        check(helper, EXPECTED.get(1), peddler);
        check(helper, EXPECTED.get(2), mender);
        helper.succeedWhen(() -> {
            var near = level.getEntitiesOfClass(TownspersonEntity.class, new AABB(center).inflate(16));
            for (String id : EXPECTED) {
                helper.assertTrue(near.stream().anyMatch(e -> e.residentId().map(Object::toString)
                        .filter(id::equals).isPresent()), id + " has no townsperson entity");
            }
        });
    }

    /** Runs one dawn and names the specialist who arrived (common folk may arrive too; they are ignored). */
    private static String dawn(MinecraftServer server, SettlementData data, SettlementData.Town town, long day) {
        Set<String> before = specialists(town);
        DailyTick.runDay(server, data, day);
        return specialists(town).stream().filter(s -> !before.contains(s)).findFirst().orElse("nobody");
    }

    private static Set<String> specialists(SettlementData.Town town) {
        return town.settlement.people.stream().map((Townsperson p) -> p.specialist).filter(Objects::nonNull)
                .collect(Collectors.toSet());
    }

    private static void check(GameTestHelper helper, String want, String got) {
        if (!want.equals(got)) helper.fail("expected " + want + " to arrive, got " + got);
    }
}
