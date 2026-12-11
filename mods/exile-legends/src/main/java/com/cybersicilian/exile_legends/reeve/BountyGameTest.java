package com.cybersicilian.exile_legends.reeve;

import com.cybersicilian.exile_commons.commission.PhotoSubjects;
import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.folk.Towns;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Rare-creature bounties (#1177): a wolf by a village is posted on its board at its worth, once; its kill pays the hunter
 * that worth out of the town's treasury, warms the townsfolk to them and takes the bounty down. A print of the beast
 * handed in at the board pays half and takes it down (#3137).
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BountyGameTest {
    private static final GameProfile HUNTER =
            new GameProfile(UUID.fromString("b0a7e000-0000-4000-8000-0000000b0a7e"), "bounty_test");
    private static final String WOLF = "minecraft:wolf";

    private BountyGameTest() {}

    @GameTest(template = "empty")
    public static void aBeastNearTownIsPostedAndPaidOnTheKill(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        MinecraftServer server = level.getServer();
        SettlementData.Town town = SettlementData.get(server).found(level, h.absolutePos(new BlockPos(1, 2, 1)), "Wolfsgate");
        Settlement s = town.settlement;
        s.tier = Tier.VILLAGE;
        Townsperson ada = new Townsperson(UUID.randomUUID(), null);
        s.people.add(ada);
        s.market.addTreasury(1000 - s.market.treasury());
        Wolf wolf = h.spawnWithNoFreeWill(EntityType.WOLF, new BlockPos(2, 2, 2));
        ReeveData data = ReeveData.get(server);
        try {
            long day = Towns.day(server);
            List<Bounty> made = Bounties.post(server, town, day);
            Bounty b = made.stream().filter(x -> x.species.equals(WOLF)).findFirst().orElse(null);
            if (b == null) { h.fail("no bounty posted on the wolf by the village (posted " + made.size() + ")"); return; }
            if (b.copper != Bounties.copper(wolf.getMaxHealth())) { h.fail("the bounty should be worth " + Bounties.copper(wolf.getMaxHealth()) + ", is " + b.copper); return; }
            if (Bounties.post(server, town, day).stream().anyMatch(x -> x.species.equals(WOLF))) { h.fail("the wolf was posted twice"); return; }

            ServerPlayer hunter = FakePlayerFactory.get(level, HUNTER);
            long purse = Purse.balance(hunter), treasury = s.market.treasury();
            int regard = ada.relationship(Characters.id(hunter));
            if (!Bounties.killed(level, wolf, hunter)) { h.fail("the kill paid no bounty"); return; }
            if (data.bounties(s.id).contains(b)) { h.fail("the paid bounty is still on the board"); return; }
            if (s.market.treasury() != treasury - b.copper) { h.fail("the treasury should pay " + b.copper + ": " + treasury + " is now " + s.market.treasury()); return; }
            if (Purse.balance(hunter) != purse + b.copper) { h.fail("the hunter should get " + b.copper + " copper"); return; }
            if (ada.relationship(Characters.id(hunter)) <= regard) { h.fail("the townsfolk should think better of the hunter"); return; }
            h.succeed();
        } finally {
            data.bounties().removeIf(x -> x.town.equals(s.id));
            wolf.discard();
        }
    }

    @GameTest(template = "empty")
    public static void aPrintOfTheBeastPaysHalf(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        MinecraftServer server = level.getServer();
        BlockPos board = h.absolutePos(new BlockPos(1, 2, 1));
        SettlementData.Town town = SettlementData.get(server).found(level, board, "Printwick");
        Settlement s = town.settlement;
        s.tier = Tier.VILLAGE;
        s.market.addTreasury(1000 - s.market.treasury());
        Wolf wolf = h.spawnWithNoFreeWill(EntityType.WOLF, new BlockPos(2, 2, 2));
        ReeveData data = ReeveData.get(server);
        Function<ItemStack, Set<String>> was = PhotoSubjects.reader();
        // A stand-in print: paper "shows" a wolf, as Exposure's reader does for a photograph with one in its frame.
        PhotoSubjects.setReader(st -> st.is(Items.PAPER) ? Set.of(WOLF) : Set.of());
        try {
            Bounty b = Bounties.post(server, town, Towns.day(server)).stream().filter(x -> x.species.equals(WOLF)).findFirst().orElse(null);
            if (b == null) { h.fail("no bounty posted on the wolf by the village"); return; }
            ServerPlayer hunter = FakePlayerFactory.get(level, HUNTER);
            hunter.getInventory().clearContent();
            if (Bounties.handIn(level, board, hunter, town, b)) { h.fail("handed in with no proof at all"); return; }
            hunter.getInventory().add(new ItemStack(Items.PAPER));
            if (!Bounties.carries(hunter, b)) { h.fail("the board should recognize the print as proof"); return; }
            long purse = Purse.balance(hunter), treasury = s.market.treasury(), half = Bounties.printPay(b.copper);
            if (!Bounties.handIn(level, board, hunter, town, b)) { h.fail("a print of the wolf was not taken as proof"); return; }
            if (half != b.copper / 2 || half <= 0) { h.fail("a print should pay half of " + b.copper + ", pays " + half); return; }
            if (Purse.balance(hunter) != purse + half) { h.fail("the hunter should get " + half + " copper for the print"); return; }
            if (s.market.treasury() != treasury - half) { h.fail("the treasury should pay " + half); return; }
            if (hunter.getInventory().contains(new ItemStack(Items.PAPER))) { h.fail("the board should keep the print"); return; }
            if (data.bounties(s.id).contains(b)) { h.fail("the bounty paid by print is still on the board"); return; }
            h.succeed();
        } finally {
            PhotoSubjects.setReader(was);
            data.bounties().removeIf(x -> x.town.equals(s.id));
            wolf.discard();
        }
    }
}
