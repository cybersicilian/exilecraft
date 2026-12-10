package com.cybersicilian.exile_legends.reeve;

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
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Wolf;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Rare-creature bounties (#1177): a wolf by a village is posted on its board at its worth, once; its kill pays the hunter
 * that worth out of the town's treasury, warms the townsfolk to them and takes the bounty down.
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
}
