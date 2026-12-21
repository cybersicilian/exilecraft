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

    /**
     * Where the two stockpile tests rope their yard: on a stone floor four blocks above the plot. On the ground it had
     * no room: the runner lays the plots six blocks apart and walls each in barriers, so the yard's second post, five
     * blocks east, stood in the next plot's barrier wall and the roping was refused ("could not rope").
     */
    private static final BlockPos YARD = new BlockPos(1, 6, 1);
    /** The yard's ground is this many blocks across; its posts stand one block outside it each way. */
    private static final int YARD_SIDE = 3;

    /** Lays the yard's floor, clears the air over it and ropes the yard; returns its first post, or null when refused. */
    private static BlockPos ropedYard(GameTestHelper h) {
        int span = YARD_SIDE + 1;
        for (int dx = 0; dx <= span; dx++) {
            for (int dz = 0; dz <= span; dz++) {
                h.setBlock(YARD.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.STONE);
                for (int dy = 0; dy <= 2; dy++) h.setBlock(YARD.offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.AIR);
            }
        }
        BlockPos corner = h.absolutePos(YARD);
        return com.cybersicilian.exile_core.storage.Ropes.ropeYard(h.getLevel(), corner, YARD_SIDE, 2) ? corner : null;
    }

    /** Why a yard was refused, for the failure message: what stands at each post and under it. */
    private static String posts(GameTestHelper h) {
        int span = YARD_SIDE + 1;
        StringBuilder out = new StringBuilder();
        for (BlockPos p : new BlockPos[] {YARD, YARD.offset(span, 0, 0), YARD.offset(span, 0, span), YARD.offset(0, 0, span)}) {
            out.append(' ').append(p.toShortString()).append('=').append(h.getBlockState(p).getBlock())
                    .append(" on ").append(h.getBlockState(p.below()).getBlock())
                    .append(h.getLevel().isLoaded(h.absolutePos(p)) ? "" : " (not loaded)").append(';');
        }
        return out.toString();
    }

    /**
     * Three cobblestone in one cell of the yard: a pile. One {@code put} sets a single block in an empty cell and hands
     * the rest back; put again, the rest tops that block up into a pile, which is what gives one into the hand when
     * broken (a lone cobblestone block broken bare-handed drops nothing). Returns how many the cell holds.
     */
    private static long pileOfThree(ServerLevel level, BlockPos cell) {
        var stockpiles = com.cybersicilian.exile_core.api.ExileServices.stockpiles();
        net.minecraft.world.item.ItemStack left = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COBBLESTONE, 3);
        for (int i = 0; i < 3 && !left.isEmpty(); i++) left = stockpiles.put(level, cell, cell, left, false);
        return stockpiles.contents(level, cell, cell).getOrDefault(
                net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(net.minecraft.world.item.Items.COBBLESTONE), 0L);
    }

    @GameTest(template = "empty")
    public static void takingFromTownStockpileYardWithWitnessReportsTheftAndMarksItem(GameTestHelper h) {
        // The yard, the thief and the witness reach past the template's chunk: wait until all of it ticks entities,
        // or the witness, set down in a chunk still loading, is hidden from the thief's sight query.
        com.cybersicilian.exile_core.gametest.Arena.whenLoaded(h, new BlockPos(0, 0, 0), new BlockPos(6, 8, 6), () -> townYardTheft(h));
    }

    private static void townYardTheft(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        SettlementData.Town town = town(h, "Stockpile Yard Test");
        ServerPlayer thief = MockPlayers.join(h, "stockpile_thief");
        com.cybersicilian.exile_commons.world.TownspersonEntity watcher = null;
        try {
            BlockPos corner = ropedYard(h);
            if (corner == null) {
                h.fail("could not rope a town yard:" + posts(h));
                return;
            }
            BlockPos cell = corner.offset(1, 0, 1);
            long piled = pileOfThree(level, cell);
            if (piled != 3) {
                h.fail("the yard's cell should hold a pile of 3 cobblestone, not " + piled + " (" + level.getBlockState(cell).getBlock() + ")");
                return;
            }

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
            boolean broke = thief.gameMode.destroyBlock(cell);

            var lifted = thief.getInventory().items.stream()
                    .filter(s -> s.is(net.minecraft.world.item.Items.COBBLESTONE))
                    .findFirst()
                    .orElse(net.minecraft.world.item.ItemStack.EMPTY);
            if (lifted.isEmpty() || !Law.stolen(lifted)
                    || !java.util.Optional.of(town.settlement.id).equals(Law.stolenFrom(lifted))) {
                h.fail("taking from town yard must yield block stamped with town's mark: in hand " + lifted
                        + ", marked " + (!lifted.isEmpty() && Law.stolen(lifted)) + " from " + Law.stolenFrom(lifted)
                        + " (town " + town.settlement.id + "), the break " + (broke ? "went through" : "was refused")
                        + ", the cell is " + level.getBlockState(cell).getBlock() + ", its owner " + Ownership.ownerOf(level, cell)
                        + ", an unowned yard " + com.cybersicilian.exile_core.api.ExileServices.stockpiles().isUnownedStockpile(level, cell));
                return;
            }
            var reports = Law.pending(level, witness.id, com.cybersicilian.exile_core.character.Characters.id(thief));
            boolean theft = reports.stream().anyMatch(report ->
                    report.crime().kind() == com.cybersicilian.exile.rules.crime.CrimeKind.THEFT
                            && report.crime().victim().equals(java.util.Optional.of(town.settlement.id)));
            if (town.settlement.safety >= safetyBefore || !theft) {
                h.fail("witnessed take from town yard must report THEFT and reduce safety: safety " + safetyBefore + " to "
                        + town.settlement.safety + ", " + reports.size() + " reports by the witness, who "
                        + (Theft.seen(level, thief, false).contains(witness.id) ? "sees" : "does not see") + " the thief (witness in the level: "
                        + (level.getEntity(witness.id) != null) + ")");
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
        com.cybersicilian.exile_core.gametest.Arena.whenLoaded(h, new BlockPos(0, 0, 0), new BlockPos(6, 8, 6), () -> ownYard(h));
    }

    private static void ownYard(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        SettlementData.Town town = town(h, "Own Stockpile Test");
        ServerPlayer owner = MockPlayers.join(h, "stockpile_owner");
        try {
            BlockPos corner = ropedYard(h);
            if (corner == null) {
                h.fail("could not rope player's stockpile:" + posts(h));
                return;
            }
            BlockPos cell = corner.offset(1, 0, 1);
            long piled = pileOfThree(level, cell);
            if (piled != 3) {
                h.fail("the stockpile's cell should hold a pile of 3 cobblestone, not " + piled + " (" + level.getBlockState(cell).getBlock() + ")");
                return;
            }
            com.cybersicilian.exile_core.api.ExileServices.stockpiles().setStockpileOwner(
                    level, cell, com.cybersicilian.exile_core.character.Characters.id(owner));

            double safetyBefore = town.settlement.safety;
            owner.moveTo(cell.getX() + 0.5, cell.getY(), cell.getZ() + 0.5, 0F, 0F);
            boolean broke = owner.gameMode.destroyBlock(cell);

            var taken = owner.getInventory().items.stream()
                    .filter(s -> s.is(net.minecraft.world.item.Items.COBBLESTONE))
                    .findFirst()
                    .orElse(net.minecraft.world.item.ItemStack.EMPTY);
            if (taken.isEmpty() || Law.stolen(taken) || town.settlement.safety != safetyBefore
                    || !Law.pendingAgainst(level, com.cybersicilian.exile_core.character.Characters.id(owner)).isEmpty()) {
                h.fail("taking from player's own stockpile must never mark item or count as theft: in hand " + taken
                        + ", marked " + (!taken.isEmpty() && Law.stolen(taken)) + ", safety " + safetyBefore + " to "
                        + town.settlement.safety + ", the break " + (broke ? "went through" : "was refused")
                        + ", the cell is " + level.getBlockState(cell).getBlock());
                return;
            }
            h.succeed();
        } finally {
            MockPlayers.leave(owner);
        }
    }
}
