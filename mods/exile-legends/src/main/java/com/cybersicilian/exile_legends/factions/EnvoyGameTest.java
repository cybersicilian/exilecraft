package com.cybersicilian.exile_legends.factions;

import com.cybersicilian.exile.rules.FactionStanding;
import com.cybersicilian.exile_commons.resident.SpecialistArrivals;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.ResidentBodies;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownShop;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #1281: a town friendly with a faction takes in its envoy (a member, as a Commons resident with a shop of the
 * faction's goods); a sale there is trade with the faction; at hostile the envoy stays housed and its shop closes.
 * Runs on the first faction with an envoy whose mod is loaded (the Deep Ones with Alex's Caves).
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class EnvoyGameTest {
    private EnvoyGameTest() {}

    @GameTest(template = "empty")
    public static void aFriendlyTownTakesInAnEnvoyWhoseShopClosesAtHostile(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        MinecraftServer server = level.getServer();
        Optional<Faction> sending = Factions.INSTANCE.all().stream().filter(f -> f.envoy().isPresent()).findFirst();
        if (sending.isEmpty()) { h.fail("no faction with an envoy is loaded"); return; }
        Faction f = sending.get();
        Faction.Envoy envoy = f.envoy().get();
        SettlementData.Town town = SettlementData.get(server).found(level, h.absolutePos(new BlockPos(1, 2, 1)), "Envoyhithe");
        FactionStandings standings = FactionStandings.get(server);
        UUID id = town.settlement.id;
        BooleanSupplier ready = () -> SpecialistArrivals.waiting(level, town).stream()
                .filter(w -> w.id().toString().equals(envoy.resident())).anyMatch(SpecialistArrivals.Waiting::ready);

        while (standings.tier(id, f) == FactionStanding.Tier.HOSTILE) standings.lift(id, f, 0);
        if (ready.getAsBoolean()) { h.fail("the envoy should wait for friendly standing"); return; }
        long day = ChronicleData.day(server) + 1;
        while (!standings.tier(id, f).spares()) standings.apply(id, f, FactionStanding.Event.GIFT, day++);
        if (!ready.getAsBoolean()) { h.fail("a friendly town should be ready for " + envoy.resident()); return; }

        // It moves in as the dawn step does it: on the town's books, then spawned from the pending list.
        Townsperson person = new Townsperson(UUID.randomUUID(), envoy.resident());
        person.spawnPending = true;
        town.settlement.people.add(person);
        if (!ResidentBodies.spawn(level, town, person).orElse(false)) { h.fail("no body was made for the envoy"); return; }
        Entity body = level.getEntity(person.id);
        if (body == null || !BuiltInRegistries.ENTITY_TYPE.getKey(body.getType()).toString().equals(envoy.entity())) {
            h.fail("the envoy should be a " + envoy.entity() + ", is " + body);
            return;
        }
        if (!"resident".equals(body.getPersistentData().getString(FactionHooks.ROLE))) { h.fail("the envoy isn't marked a resident"); return; }

        // Its shop: using it opens the trade window, and a sale is trade with the faction.
        ServerPlayer player = MockPlayers.join(h, "envoy_buyer");
        player.moveTo(body.position());
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.interactOn(body, InteractionHand.MAIN_HAND);
        if (!(player.containerMenu instanceof MerchantMenu)) { h.fail("using the envoy should open its shop"); return; }
        player.closeContainer();
        TownShop.Stall stall = TownShop.open(level, person.id, player);
        if (stall.offers().isEmpty()) { h.fail("the envoy should sell the faction's goods"); return; }
        int before = standings.standing(id, f);
        TownShop.settle(level, person.id, stall, stall.offers().get(0), player);
        if (standings.standing(id, f) != before + FactionStandings.TUNING.trade()) { h.fail("a sale should raise standing"); return; }

        // Hostile: the shop shuts, the envoy stays housed.
        while (standings.tier(id, f) != FactionStanding.Tier.HOSTILE) standings.apply(id, f, FactionStanding.Event.MEMBER_KILLED, day++);
        if (!TownShop.open(level, person.id, player).offers().isEmpty()) { h.fail("the shop should close at hostile"); return; }
        if (town.settlement.person(person.id).isEmpty() || !body.isAlive()) { h.fail("a housed envoy should stay"); return; }
        while (!standings.tier(id, f).spares()) standings.apply(id, f, FactionStanding.Event.GIFT, day++);
        if (TownShop.open(level, person.id, player).offers().isEmpty()) { h.fail("the shop should reopen as standing climbs back"); return; }
        MockPlayers.leave(player);
        h.succeed();
    }
}
