package com.cybersicilian.exile_commons.law;

import com.cybersicilian.exile.rules.crime.Charter;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.town.TownGround;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownVehicles;
import com.cybersicilian.exile_core.api.MockPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Yard vehicles are the town's (#1860): drawn about town nothing happens, drawn off its ground or broken after a
 * player's blow it is a theft (the town's safety dips, as for any counted theft), and a player's own cart is never
 * counted. A minecart marked as a yard's stands in for a cart, so no vehicle mod is needed.
 */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class YardTheftGameTest {
    private static final BlockPos AT = new BlockPos(1, 2, 1);

    private YardTheftGameTest() {}

    private static SettlementData.Town town(GameTestHelper h, String name) {
        ServerLevel level = h.getLevel();
        SettlementData.Town town = SettlementData.get(level.getServer()).found(level, h.absolutePos(AT), name);
        LawData.get(level.getServer()).temper(town.settlement.id, Charter.Temper.FAIR);
        // A town nobody lives in keeps no law, whatever its temper (Law.charter): one resident, so a theft counts.
        town.settlement.people.add(new com.cybersicilian.exile_commons.town.Townsperson(java.util.UUID.randomUUID(), null));
        return town;
    }

    private static Entity cart(GameTestHelper h, SettlementData.Town town) {
        Entity cart = h.spawn(EntityType.MINECART, AT.east(2));
        if (town != null) TownVehicles.markYard(cart, town.settlement.id, cart.blockPosition());
        return cart;
    }

    @GameTest(template = "empty")
    public static void drawingAYardCartOffTheTownsGroundIsTheft(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        SettlementData.Town town = town(h, "Yard Test");
        ServerPlayer p = MockPlayers.join(h, "yard_thief");
        try {
            Entity yard = cart(h, town), own = cart(h, null);
            double safety = town.settlement.safety;
            if (YardTheft.carriedOff(level, yard, p) || town.settlement.safety != safety) {
                h.fail("drawing a yard cart about town is helping, not theft");
                return;
            }
            BlockPos away = town.center.east(TownGround.RADIUS + 16);
            own.setPos(away.getX() + 0.5, away.getY(), away.getZ() + 0.5);
            if (YardTheft.carriedOff(level, own, p)) {
                h.fail("a player's own cart is never stolen");
                return;
            }
            yard.setPos(away.getX() + 0.5, away.getY(), away.getZ() + 0.5);
            if (!YardTheft.carriedOff(level, yard, p) || town.settlement.safety >= safety) {
                h.fail("a yard cart drawn off the town's ground is a theft the town feels: safety " + town.settlement.safety);
                return;
            }
            if (TownVehicles.townOf(yard).isPresent() || YardTheft.carriedOff(level, yard, p)) {
                h.fail("a stolen cart is off the yard's books and stolen only once");
                return;
            }
            yard.discard();
            own.discard();
            h.succeed();
        } finally {
            MockPlayers.leave(p);
        }
    }

    @GameTest(template = "empty")
    public static void breakingAYardCartIsTheft(GameTestHelper h) {
        SettlementData.Town town = town(h, "Broken Yard Test");
        ServerPlayer p = MockPlayers.join(h, "yard_breaker");
        try {
            Entity yard = cart(h, town);
            double safety = town.settlement.safety;
            YardTheft.struck(yard, p);
            yard.discard(); // broken: it leaves the level destroyed, just after the blow
            if (town.settlement.safety >= safety) {
                h.fail("a yard cart broken after a player's blow is a theft the town feels: safety " + town.settlement.safety);
                return;
            }
            h.succeed();
        } finally {
            MockPlayers.leave(p);
        }
    }

    @GameTest(template = "empty")
    public static void takingFromTownStockpileYardWithWitnessReportsTheftAndMarksItem(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        SettlementData.Town town = town(h, "Stockpile Yard Test");
        ServerPlayer thief = MockPlayers.join(h, "stockpile_thief");
        com.cybersicilian.exile_commons.world.TownspersonEntity watcher = null;
        BlockPos corner = h.absolutePos(new BlockPos(1, 2, 1));
        for (int dx = 0; dx < 5; dx++) {
            for (int dz = 0; dz < 5; dz++) {
                h.setBlock(new BlockPos(1 + dx, 1, 1 + dz), net.minecraft.world.level.block.Blocks.STONE);
            }
        }
        // The yard's first post stands in the corner of the template's barrier wall: a post needs a free cell.
        h.setBlock(new BlockPos(1, 2, 1), net.minecraft.world.level.block.Blocks.AIR);
        try {
            if (!com.cybersicilian.exile_core.storage.Ropes.ropeYard(level, corner, 3, 2)) {
                h.fail("could not rope a town yard");
                return;
            }
            BlockPos cell = corner.offset(1, 0, 1);
            com.cybersicilian.exile_core.api.ExileServices.stockpiles().put(
                    level, cell, cell, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COBBLESTONE, 3), false);

            var witness = new com.cybersicilian.exile_commons.town.Townsperson(java.util.UUID.randomUUID(), null);
            town.settlement.people.add(witness);
            watcher = com.cybersicilian.exile_commons.registry.CommonsRegistries.TOWNSPERSON.get().create(level);
            watcher.setUUID(witness.id);
            watcher.setHome(town.center);
            watcher.moveTo(cell.getX() + 0.5, cell.getY(), cell.getZ() + 2.5, 180F, 0F);
            level.addFreshEntity(watcher);
            thief.moveTo(cell.getX() + 0.5, cell.getY(), cell.getZ() + 0.5, 0F, 0F);
            watcher.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, thief.position());

            double safetyBefore = town.settlement.safety;
            thief.gameMode.destroyBlock(cell);

            var lifted = thief.getInventory().items.stream()
                    .filter(s -> s.is(net.minecraft.world.item.Items.COBBLESTONE))
                    .findFirst()
                    .orElse(net.minecraft.world.item.ItemStack.EMPTY);
            if (lifted.isEmpty() || !Law.stolen(lifted)
                    || !java.util.Optional.of(town.settlement.id).equals(Law.stolenFrom(lifted))) {
                h.fail("taking from town yard must yield block stamped with town's mark");
                return;
            }
            if (town.settlement.safety >= safetyBefore
                    || Law.pending(level, witness.id, com.cybersicilian.exile_core.character.Characters.id(thief)).isEmpty()) {
                h.fail("witnessed take from town yard must report THEFT and reduce safety");
                return;
            }
            h.succeed();
        } finally {
            if (watcher != null) watcher.discard();
            MockPlayers.leave(thief);
        }
    }

    @GameTest(template = "empty")
    public static void takingFromOwnStockpileIsNothing(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        SettlementData.Town town = town(h, "Own Stockpile Test");
        ServerPlayer owner = MockPlayers.join(h, "stockpile_owner");
        BlockPos corner = h.absolutePos(new BlockPos(1, 2, 1));
        for (int dx = 0; dx < 5; dx++) {
            for (int dz = 0; dz < 5; dz++) {
                h.setBlock(new BlockPos(1 + dx, 1, 1 + dz), net.minecraft.world.level.block.Blocks.STONE);
            }
        }
        // The yard's first post stands in the corner of the template's barrier wall: a post needs a free cell.
        h.setBlock(new BlockPos(1, 2, 1), net.minecraft.world.level.block.Blocks.AIR);
        try {
            if (!com.cybersicilian.exile_core.storage.Ropes.ropeYard(level, corner, 3, 2)) {
                h.fail("could not rope player's stockpile");
                return;
            }
            BlockPos cell = corner.offset(1, 0, 1);
            com.cybersicilian.exile_core.api.ExileServices.stockpiles().put(
                    level, cell, cell, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COBBLESTONE, 3), false);
            com.cybersicilian.exile_core.api.ExileServices.stockpiles().setStockpileOwner(
                    level, cell, com.cybersicilian.exile_core.character.Characters.id(owner));

            double safetyBefore = town.settlement.safety;
            owner.moveTo(cell.getX() + 0.5, cell.getY(), cell.getZ() + 0.5, 0F, 0F);
            owner.gameMode.destroyBlock(cell);

            var taken = owner.getInventory().items.stream()
                    .filter(s -> s.is(net.minecraft.world.item.Items.COBBLESTONE))
                    .findFirst()
                    .orElse(net.minecraft.world.item.ItemStack.EMPTY);
            if (taken.isEmpty() || Law.stolen(taken) || town.settlement.safety != safetyBefore) {
                h.fail("taking from player's own stockpile must never mark item or count as theft");
                return;
            }
            h.succeed();
        } finally {
            MockPlayers.leave(owner);
        }
    }
}
